# Debezium 따라 하기: 원본 DB의 변경이 Kafka까지 가는 길

> 2026-12-03. Debezium을 처음 쓰면서 한 단계씩 직접 해 본 기록이다. 코드 없이 설정만으로 한다.
> 구조는 [ADR 0001](../adr/0001-modular-monolith-debezium.md), 용어는 [용어집](../domain/glossary.md)을 따른다.
>
> **지금은 (2026-12-11):** 커넥터를 손으로 만들지 않는다. 동기화를 시작하면 앱이 동기화마다 커넥터를 만들고, 지우면 슬롯과 publication까지 치운다. 이름은 셋 다 `tablelink_sync_{id}` 다([시작·멈춤·지우기](sync-lifecycle.md)). 이 문서의 `tablelink-product` 커넥터와 `source-connector.json` 은 따라 하기용이다. 앱과 함께 쓰면 같은 테이블의 변경이 두 번 오니, 앱을 쓰기 전에 지운다.

```mermaid
flowchart LR
    SRC["원본 DB<br/>1-1 ~ 1-3"] --> DBZ["Debezium<br/>1-4, 1-5"]
    DBZ --> K["Kafka 토픽<br/>1-6"]
    K --> APP["앱의 반영<br/>apply 모듈"]
    APP --> TGT["대상 DB"]
```

이 문서는 왼쪽 셋(원본 DB, Debezium, Kafka)을 다룬다. 반영은 [반영](apply.md)에 있다.

### 원본 DB 안에서 Kafka 까지

```mermaid
flowchart LR
    TX["트랜잭션<br/>INSERT, UPDATE, DELETE"] --> WAL["WAL<br/>pg_wal 폴더의 파일"]
    WAL --> DEC["논리 디코딩<br/>pgoutput 플러그인"]
    SLOT["복제 슬롯<br/>어디까지 읽었나"] -. "여기부터 읽는다" .-> DEC
    DEC --> PUB{"publication<br/>목록에 있는 테이블인가"}
    PUB -- "예" --> TASK["커넥터 task<br/>Kafka Connect 안"]
    PUB -- "아니오" --> DROP["건너뛴다"]
    TASK --> TOPIC["토픽<br/>tablelink.public.product"]
    TASK -. "보낸 뒤 위치를 알린다" .-> SLOT
```

WAL 은 DB 전체의 변경을 담는다. 슬롯이 어디서부터 읽을지, publication 이 어느 테이블만 내보낼지 정한다. 1-1부터 1-3에서 이 셋을 하나씩 손으로 해 본다.

Debezium을 바로 띄우지 않고, Debezium이 원본 DB 안에서 하는 일을 먼저 손으로 해 봤다. 그래야 나중에 앱이 커넥터를 만들고 지울 때 무엇을 치워야 하는지 안다.

## 준비

```bash
cd infrastructure/docker-compose
cp .env.example .env              # 비밀번호를 정한다. 커밋하지 않는다
docker compose up -d source-postgres target-postgres
```

원본 DB 접속:
- 터미널: `docker exec -it tablelink-source-postgres psql -U tablelink -d source -p 15432` (원본은 2026-12-20 부터 컨테이너 안에서도 15432 로 듣는다)
- IntelliJ Database 창: `localhost:15432`, DB `source`, 사용자 `tablelink`, 비밀번호는 `.env`의 `SOURCE_DB_PASSWORD`

포트가 5432가 아니라 15432인 것은 transfersystem의 Postgres와 겹치지 않게 하려는 것이다.

## 1-1. WAL과 `wal_level`

Postgres는 데이터를 바꾸기 전에 "무엇을 바꿨다"를 **WAL**(Write-Ahead Log)에 먼저 적는다. WAL은 원본 DB 안 `pg_wal` 폴더의 실제 파일이다(하나에 16MB). 원래는 장애 복구와 복제에 쓰고, 다 쓴 오래된 파일은 Postgres가 알아서 지운다.

Debezium은 이 WAL을 복제 서버처럼 받아 읽는다. 그래서 테이블을 주기마다 다시 읽지 않아도 추가, 수정, 삭제를 모두 안다.

WAL에 얼마나 자세히 적을지는 `wal_level`이 정한다.

| `wal_level` | 적히는 것 | Debezium |
|---|---|---|
| `replica` (기본값) | 디스크의 어느 블록이 어떻게 바뀌었나 | 못 읽는다 |
| `logical` | 어느 테이블의 어떤 행이 어떤 값으로 바뀌었나까지 풀어 낼 수 있는 정보 | 읽는다 |

```sql
SHOW wal_level;
SELECT name, size FROM pg_ls_waldir() ORDER BY name;   -- WAL 파일 목록
```

해 본 결과: 원본은 `logical`(compose에서 `-c wal_level=logical`로 띄움), 대상은 `replica`.

**tablelink에서는:** 원본 DB가 `logical`이 아니면 동기화를 만들 수 없다. DB를 등록할 때 연결 시험에서 검사한다([등록된 DB 화면](../ui/database-screens.md)). 아직 서버는 없다.

## 1-2. 복제 슬롯: 어디까지 읽었나를 적은 메모

CCTV로 생각하면 쉽다.
- **WAL은 녹화본이다.** 오래되면 DB가 지운다.
- **Debezium은 녹화본을 보며 받아 적는 사람이다.**
- 받아 적는 사람이 자리를 비운 사이 녹화본이 지워지면 그 사이 일은 영영 모른다.
- **슬롯은 관리실 벽에 붙인 메모다.** "Debezium: 여기까지 봤음. 그 뒤 녹화본은 지우지 마세요."

슬롯은 저장소가 아니다. 들어 있는 것은 **이름**, **풀이 방법(플러그인)**, **어디까지 읽었나(위치, lsn)** 셋뿐이다. 변경 내용은 WAL에 있다.

```sql
SELECT * FROM pg_create_logical_replication_slot('practice', 'test_decoding');
SELECT slot_name, plugin, confirmed_flush_lsn FROM pg_replication_slots;   -- 한 줄뿐이다

INSERT INTO product VALUES (3, '지우개', 300);
SELECT lsn, data FROM pg_logical_slot_peek_changes('practice', NULL, NULL);
```

해 본 결과:

```
    lsn    |                                    data
-----------+--------------------------------------------------------------------------------
 0/198AEE0 | BEGIN 745
 0/198AEE0 | table public.product: UPDATE: id[bigint]:2 name[character varying]:'공책' price[integer]:1800
 0/198B020 | COMMIT 745
 0/198B058 | BEGIN 746
 0/198B058 | table public.product: DELETE: id[bigint]:1
 0/198B188 | COMMIT 746
 0/198B270 | BEGIN 747
 0/198B270 | table public.product: INSERT: id[bigint]:3 name[character varying]:'지우개' price[integer]:300
 0/198B390 | COMMIT 747
```

읽는 법:
- `BEGIN 747` … `COMMIT 747`이 트랜잭션 하나다. 커밋된 것만 나온다.
- `lsn`은 WAL 안의 주소다. 아래로 갈수록 커진다.
- **UPDATE는 바뀐 뒤 행 전체만 온다.** 바뀌기 전 값은 없다.
- **DELETE는 기본 키만 온다.**
- **슬롯을 만들기 전에 있던 행(처음 넣은 1, 2번)은 나오지 않는다.** 슬롯은 만든 뒤의 변경만 본다.

### `peek`과 `get`

```sql
SELECT lsn, data FROM pg_logical_slot_get_changes('practice', NULL, NULL);   -- 읽고 위치를 옮긴다
SELECT lsn, data FROM pg_logical_slot_peek_changes('practice', NULL, NULL);  -- 비어 있다
```

`peek`은 보기만 하고, `get`은 읽은 곳까지 위치를 옮긴다. 옮긴 뒤 다시 읽으면 그다음 것부터 나온다. 테이블의 행도 WAL 파일도 그대로이고, 바뀌는 것은 **슬롯의 위치 하나**다. 위치가 앞으로 가면 Postgres가 그 앞의 WAL을 정리할 때 지운다.

### 슬롯 이름과 플러그인

둘 다 Postgres에 원래 있는 기능이다. 이름은 우리가 짓는다. 플러그인은 이진 형식인 WAL을 어떤 모양으로 풀어 줄지 정하는 부품이다.

| 플러그인 | 어디서 | 모양 | 쓰임 |
|---|---|---|---|
| `test_decoding` | Postgres에 함께 들어 있음 | 사람이 읽는 글자 | 연습용 |
| `pgoutput` | Postgres 10부터 들어 있음 | 이진 | **Debezium 기본값.** 설치할 게 없어서 남의 원본 DB에 붙는 제품에 맞다 |
| `wal2json`, `decoderbufs` | 따로 설치 | JSON, Protobuf | 쓰지 않는다 |

### 정리

```sql
SELECT pg_drop_replication_slot('practice');
```

**아무도 읽지 않는 슬롯을 남기면 WAL이 계속 쌓여 원본 DB 디스크가 찬다.** 연습이 끝나면 꼭 지운다.

```mermaid
flowchart LR
    W1["WAL 1<br/>다 읽음"] --> W2["WAL 2<br/>다 읽음"] --> W3["WAL 3<br/>아직 안 읽음"] --> W4["WAL 4<br/>아직 안 읽음"]
    SLOT["슬롯 위치<br/>confirmed_flush_lsn"] -. "여기까지 읽었다" .-> W2
    PG["Postgres 정리"] -- "지워도 된다" --> W1
    PG -- "지울 수 없다" --> W3
```

슬롯 위치 앞의 WAL 은 지워도 되고, 뒤의 WAL 은 읽을 때까지 남는다. 읽는 쪽이 오래 없으면 뒤쪽이 계속 늘어난다.

**tablelink에서는:** 동기화 하나에 슬롯 하나(`tablelink_sync_{id}`). 동기화를 지울 때 앱이 슬롯도 지운다.

## 1-3. publication: 어느 테이블만 내보낼지 정한 목록

WAL에는 DB 전체의 변경이 섞여 있다. 슬롯은 "누가, 어디까지"만 정하고, **어느 테이블을 볼지는 정하지 않는다.** 그걸 정하는 것이 publication이다.

| | 정하는 것 |
|---|---|
| 슬롯 | 누가, 어디까지 읽었나 |
| publication | 어느 테이블(와 컬럼, 행)를 내보내나 |

```mermaid
flowchart LR
    WAL["WAL<br/>product 와 memo 의 변경이 섞여 있음"] --> READ["슬롯으로 읽기<br/>publication_names 를 넘김"]
    READ --> F{"practice_pub 에<br/>있는 테이블인가"}
    F -- "product" --> OUT["내보낸다"]
    F -- "memo" --> SKIP["건너뛴다"]
```

```sql
CREATE TABLE memo (id BIGINT PRIMARY KEY, body TEXT);
CREATE PUBLICATION practice_pub FOR TABLE product;
SELECT * FROM pg_publication_tables;
```

```
   pubname    | schemaname | tablename |    attnames     | rowfilter
--------------+------------+-----------+-----------------+-----------
 practice_pub | public     | product   | {id,name,price} |
```

- `attnames`: 내보낼 컬럼. Postgres 15부터 `FOR TABLE product (id, name)`처럼 컬럼도 고를 수 있다.
- `rowfilter`: 내보낼 행. `WHERE (price > 1000)`처럼 적는다.

`pgoutput` 슬롯으로 두 테이블을 다 바꾸고 읽어 봤다.

```sql
SELECT * FROM pg_create_logical_replication_slot('practice', 'pgoutput');
INSERT INTO product VALUES (10, '풀', 900);
INSERT INTO memo VALUES (1, 'hello');

SELECT lsn, chr(get_byte(data, 0)) AS 종류,
       position('product'::bytea IN data) > 0 AS product_있음,
       position('memo'::bytea IN data) > 0    AS memo_있음
FROM pg_logical_slot_peek_binary_changes('practice', NULL, NULL,
       'proto_version', '1', 'publication_names', 'practice_pub');
```

| 종류 | 뜻 | product 이름 |
|---|---|---|
| `B` | 트랜잭션 시작 | 없음 |
| `R` | 테이블 정보. "몇 번 테이블은 public.product, 컬럼은 id, name, price" | 있음 |
| `I` | 추가. 테이블은 **번호로만** 부른다 | 없음 |
| `C` | 트랜잭션 끝 | 없음 |

- `memo`의 변경은 하나도 나오지 않았다. 목록에 없는 테이블만 바꾼 트랜잭션은 `B`, `C`도 없이 통째로 건너뛴다.
- `pgoutput`은 테이블 이름과 컬럼 정보를 처음에 `R`로 한 번만 보내고, 그 뒤로는 번호로 부른다. Debezium이 `R`을 기억했다가 풀어 낸다.

### 헷갈렸던 것: publication은 모든 슬롯에 걸리나?

아니다. publication은 슬롯에 붙지 않는다. **읽는 쪽이 읽을 때마다 고른다.** 위 쿼리 마지막의 `'publication_names', 'practice_pub'`가 그것이다.
- 같은 슬롯도 다른 목록을 넘기면 다른 테이블이 나온다.
- 슬롯 여럿이 목록 하나를 같이 쓸 수 있다.
- `test_decoding`은 목록을 아예 보지 않는다. 그래서 1-2에서는 모든 테이블이 나왔다.
- `pgoutput`은 목록 없이 읽으면 오류가 난다.

### 정리

```sql
SELECT pg_drop_replication_slot('practice');
DROP PUBLICATION practice_pub;
DROP TABLE memo;
DELETE FROM product WHERE id = 10;
```

슬롯은 함수(`pg_drop_replication_slot('이름')`)로, publication은 SQL 명령(`DROP PUBLICATION 이름`)으로 지운다.

## 1-4. Kafka Connect

Kafka Connect는 Kafka 옆에서 도는 별도 서버다. "어디서 읽어 Kafka에 넣기"(소스) 또는 "Kafka에서 읽어 어디에 넣기"(싱크)를 **코드 없이 설정만으로** 돌린다. REST API(8083)로 다룬다.

**Debezium은 Kafka Connect에 끼우는 소스 커넥터 플러그인 묶음이다.** Debezium을 "설치"한다는 것은 Debezium 플러그인이 든 Kafka Connect(`quay.io/debezium/connect`)를 띄운다는 뜻이다.

```bash
docker compose up -d kafka connect
curl.exe localhost:8083/                     # 버전
curl.exe localhost:8083/connector-plugins    # 끼워진 플러그인
curl.exe localhost:8083/connectors           # 돌고 있는 커넥터: []
```

PowerShell에서는 `curl`이 다른 명령이라 `curl.exe`를 쓴다.

해 본 결과(Debezium 3.0.8):

| 종류 | 플러그인 |
|---|---|
| 소스 | `PostgresConnector`, `MySqlConnector`, `MariaDbConnector`, `OracleConnector`, `SqlServerConnector`, `Db2Connector`, `MongoDbConnector` 등 |
| 싱크 | `JdbcSinkConnector`, `MongoDbSinkConnector` (ADR 0001에서 쓰지 않기로 한 것) |
| Kafka → Kafka | `Mirror...` (Kafka 자체에 딸린 것) |

원본 DB 종류마다 플러그인이 따로 있다. WAL, 슬롯, publication은 **Postgres만의 방식**이다. MySQL은 binlog를 읽고 슬롯도 publication도 없다. 원본 DB 종류를 늘리면 원본에서 미리 할 일과 치울 것이 DB마다 다르다. 그래서 처음에는 Postgres만 한다.

Kafka Connect는 자기 상태를 Kafka 토픽 셋에 저장한다. 컨테이너를 다시 띄워도 등록한 커넥터가 살아난다.

```bash
docker exec tablelink-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --list
# tablelink_connect_configs, tablelink_connect_offsets, tablelink_connect_statuses
```

## 1-5. 커넥터 등록

커넥터 등록은 Kafka Connect에 "이 플러그인으로, 이 DB의, 이 테이블을 따라가라"는 JSON을 보내는 것이다. [`source-connector.json`](../../infrastructure/docker-compose/source-connector.json):

| 설정 | 뜻 | 손으로 한 것 |
|---|---|---|
| `connector.class` | 쓸 플러그인 | 1-4 |
| `database.hostname`, `port`, `user`, `dbname` | 붙을 원본 DB. 컨테이너끼리라 `source-postgres:5432` (2026-12-20 부터 `15432`, [DB 등록](database.md) 1장) | |
| `database.password` | `${env:SOURCE_DB_PASSWORD}`. Connect 컨테이너의 환경 변수에서 읽어서, 설정 파일에 비밀번호가 없다 | |
| `plugin.name` | `pgoutput` | 1-2 |
| `slot.name` | 슬롯 이름 | 1-2 |
| `publication.name` | 목록 이름 | 1-3 |
| `table.include.list` | 목록에 넣을 테이블 | 1-3 |
| `publication.autocreate.mode` | `filtered`: 목록이 없으면 include.list의 테이블만 넣어 만든다. `all_tables`: 모든 테이블. `disabled`: 만들지 않는다(DBA가 미리 만드는 곳) | 1-3 |
| `topic.prefix` | 토픽 이름 앞부분 | |

커넥터를 등록하면 이 순서로 일이 일어난다.

```mermaid
sequenceDiagram
    participant OP as 운영자 또는 앱
    participant C as Kafka Connect
    participant DB as 원본 DB
    participant K as Kafka
    OP->>C: POST /connectors 설정 JSON
    C->>DB: 슬롯이 없으면 만든다
    C->>DB: publication 이 없으면 만든다
    C->>DB: 테이블 전체를 한 번 읽는다
    C->>K: 행마다 op r 초기 복사
    loop 그 뒤로 계속
        DB-->>C: 슬롯으로 새 변경
        C->>K: op c, u, d
        C->>DB: 여기까지 보냈다 슬롯 위치를 옮긴다
    end
```

```powershell
curl.exe -X POST -H "Content-Type: application/json" --data "@source-connector.json" localhost:8083/connectors
curl.exe localhost:8083/connectors/tablelink-product/status    # "state":"RUNNING" 두 군데
```

```sql
SELECT slot_name, plugin, active FROM pg_replication_slots;   -- tablelink_product, pgoutput, t
SELECT * FROM pg_publication_tables;                          -- tablelink_product, product
```

- **Debezium이 슬롯과 publication을 직접 만든다.**
- 슬롯의 `active`가 `t`다. Debezium이 붙어서 계속 읽고 있다. 손으로 할 때는 `f`였다.
- **커넥터를 지워도 Debezium은 슬롯과 publication을 지우지 않는다.** 다시 등록하면 이어 읽게 하려는 것이다. 대신 그대로 두면 아무도 안 읽는 슬롯이 WAL을 붙잡아 디스크가 찬다.

**tablelink에서는:** 동기화를 지울 때 앱이 커넥터를 지우고, 원본 DB의 슬롯과 publication도 직접 지운다. 커넥터를 지운 바로 뒤에는 슬롯이 아직 쓰이고 있어, 놓일 때까지 기다린 뒤 지운다([시작·멈춤·지우기](sync-lifecycle.md) 3장).

## 1-6. Kafka에 온 것

토픽은 테이블 하나에 하나, 이름은 `topic.prefix.스키마.테이블` = `tablelink.public.product`.

```powershell
docker exec tablelink-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:9092 --topic tablelink.public.product --from-beginning --property print.key=true
```

읽는 창을 띄워 둔 채 psql에서 원본을 바꾸면 메시지가 **바로** 나온다.

```sql
INSERT INTO product VALUES (20, '가위', 2000);
UPDATE product SET price = 2500 WHERE id = 20;
DELETE FROM product WHERE id = 20;
```

메시지 값의 `payload`에서 볼 것:

| 컬럼 | 뜻 |
|---|---|
| `op` | `r` 초기 복사, `c` 추가, `u` 수정, `d` 삭제 |
| `before` | 바뀌기 전 행 |
| `after` | 바뀐 뒤 행 |
| `source.snapshot` | 초기 복사 중이었나. 첫 행 `first`, 마지막 행 `last` |

```mermaid
flowchart TB
    subgraph R["r 초기 복사"]
        R1["before: null<br/>after: 행 전체"]
    end
    subgraph C["c 추가"]
        C1["before: null<br/>after: 행 전체"]
    end
    subgraph U["u 수정"]
        U1["before: null<br/>REPLICA IDENTITY DEFAULT 라서<br/>after: 행 전체"]
    end
    subgraph D["d 삭제"]
        D1["before: 기본 키만 진짜 값<br/>after: null"] --> T["tombstone<br/>키만 있고 값이 null"]
    end
```

넣기와 고치기는 `after` 만 보면 된다. 지우기는 기본 키만 온다. 그 뒤의 tombstone 은 변경이 아니다.

- **처음 나온 메시지는 모두 `r`이다.** 커넥터를 등록할 때 이미 있던 행이다. 슬롯은 만든 뒤의 변경만 보므로, Debezium은 처음에 테이블 전체를 한 번 읽어 보낸다(초기 복사). 동기화 생애의 `SNAPSHOTTING`이 이것이다.
- **`d`는 `after`가 `null`이고 `before`에 기본 키만 진짜 값이다.** `"name":""`, `"price":0`은 값이 안 와서 빈 값으로 채운 것이다.
- **`d` 바로 뒤에 키만 있고 값이 `null`인 메시지(tombstone)가 하나 더 온다.** 변경이 아니라 Kafka 토픽 압축(compaction)용 신호다.

PowerShell에서 한글이 깨져 보여도 Kafka 안의 데이터는 바른 UTF-8이다.

## 그래서 반영은 이렇게 한다

```mermaid
flowchart LR
    M["받은 메시지"] --> N{"값이 null 인가"}
    N -- "예, tombstone" --> SKIP["건너뛴다"]
    N -- "아니오" --> OP{"op"}
    OP -- "r, c, u" --> UP["after 를 컬럼 매핑대로 바꿔<br/>대상에 upsert"]
    OP -- "d" --> DEL["키로 대상 행을 지운다<br/>없어도 성공"]
```

| 받은 메시지 | 반영이 할 일 |
|---|---|
| `r`, `c`, `u` | `after`를 대상 테이블에 upsert(있으면 고치고 없으면 넣는다) |
| `d` | 메시지 키(기본 키)로 대상 행을 지운다. 없어도 성공 |
| 값이 `null` | 건너뛴다 |
| 같은 메시지가 두 번 | 결과가 같아야 한다 |

같은 메시지가 두 번 오는 이유: Debezium은 Kafka에 넣은 **다음에** 원본 DB에 "여기까지 처리했다"고 알려 슬롯 위치를 옮긴다. 그 사이에 죽으면 다시 떠서 같은 변경을 한 번 더 보낸다. 놓치는 것보다 두 번 받는 쪽을 고른 것이다. 동기화 도메인의 불변식 5(같은 변경이 두 번 와도 결과가 같다)와 6(메시지 키가 원본 기본 키라 한 행의 변경은 순서대로 온다)이 여기서 나온다. DELETE에 기본 키만 오기 때문에 불변식 1(원본 테이블에 기본 키가 있어야 한다)도 필요하다.

## 해 보고 알게 된 것

코드 없이 설정 JSON 하나로 "슬롯과 목록 만들기, 초기 복사, 변경을 실시간으로 토픽에 넣기"가 됐다. 동기화 도메인에서 변경 잡기와 나르기를 **일반 하위 도메인(사 온다)** 으로 둔 이유다.

tablelink가 직접 만들 것은 이 앞과 뒤다.

```mermaid
flowchart LR
    DEF["앞: 동기화 정의<br/>테이블·컬럼 매핑 검사<br/>커넥터 만들기·지우기"] --> BUY["사 온 것: Debezium, Kafka<br/>변경 잡기와 나르기"]
    BUY --> APPLY["뒤: 반영<br/>컬럼 매핑대로 대상에 쓰기"]
    APPLY --> OPS["뒤: 동기화 운영<br/>지연, 거절된 변경"]
```

- **앞, 동기화 정의:** 이 문서에서는 JSON을 손으로 쓰고 curl로 보냈다. 지금은 앱이 동기화를 시작할 때 커넥터를 만들고, 지울 때 슬롯과 목록까지 치운다(2026-12-11, [시작·멈춤·지우기](sync-lifecycle.md)).
- **뒤, 반영:** 토픽의 메시지를 컬럼 매핑대로 대상 테이블에 넣는다(`product.name` → `item.title`). 만들었다(2026-12-10, [반영](apply.md)).
- **뒤, 동기화 운영:** 이 문서에서는 터미널을 보고 "흐르네" 했다. 얼마나 늦었는지, 거절된 변경이 몇 개인지를 화면에 보인다. 화면은 미리 보기만 있다([운영 화면](../ui/operation-screens.md)).
