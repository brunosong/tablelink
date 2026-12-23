# 반영

> 시스템 설계. [모듈 지도](module-map.md)의 `apply` 모듈이 하는 일을 처음 흐름(원본 `product` → 대상 `item`)으로 만들고 정한 것을 적는다.
> 상태: 처음 흐름 끝 (2026-12-05), 거절·대상 꺼짐 실험, 거절 기준 적용, 거절된 변경 남기기 (2026-12-06), 저장된 컬럼 매핑으로 반영 (2026-12-10, 8장), 문서 정리와 흐름 그림 (2026-12-12). 용어는 [용어집](../domain/glossary.md)을 따른다.

## 한 줄로

**Kafka에서 변경 하나를 받아, 컬럼 매핑대로 대상 테이블에 쓰는 SQL 한 문장으로 바꾼다. 같은 변경을 두 번 받아도 결과가 같게 쓴다.**

```mermaid
flowchart LR
    SRC[("원본 Postgres<br/>product")] -->|"WAL"| CONNECT["Kafka Connect<br/>Debezium"]
    CONNECT -->|"변경을 메시지로"| TOPIC[("Kafka 토픽<br/>tablelink_sync_{id}.public.product")]
    TOPIC -->|"컨슈머 그룹<br/>tablelink-apply"| APPLY["앱 apply"]
    APPLY -->|"컬럼 매핑대로<br/>upsert, delete"| TGT[("대상 Postgres<br/>item")]
```

Connect와 앱은 Kafka를 사이에 두고 서로를 모른다. 앱이 꺼져 있어도 Debezium은 토픽에 쌓고, 앱은 다시 켜지면 컨슈머 그룹 `tablelink-apply`가 기억하는 오프셋부터 읽는다. 대상에 쓰는 일을 Connect(JDBC 싱크)에 맡기지 않은 이유는 [ADR 0001](../adr/0001-modular-monolith-debezium.md)에 있다.

## 1. 메시지마다 할 일

```mermaid
flowchart TD
    MSG["Kafka 메시지 하나"] --> TOMB{"값이 null 인가<br/>tombstone"}
    TOMB -->|"예"| SKIP["건너뛴다"]
    TOMB -->|"아니오"| PARSE["ChangeListener<br/>payload 에서 op, key, after, source 꺼내기"]
    PARSE --> OP{"op"}
    OP -->|"r, c, u"| UP["Change.upsert"]
    OP -->|"d"| DEL["Change.delete"]
    OP -->|"그 밖 t 등"| LOG["로그만 남긴다"]
    UP --> USE["ApplyChange<br/>원본 테이블 이름으로 반영"]
    DEL --> USE
    USE --> FIND{"SyncMappings 에<br/>동기화가 있나"}
    FIND -->|"없음"| NOSYNC["NoSyncException<br/>거절로"]
    FIND -->|"있음"| MAP["Change.mappedBy<br/>원본 컬럼 이름을 대상 컬럼 이름으로"]
    MAP --> KIND{"UPSERT 인가 DELETE 인가"}
    KIND -->|"UPSERT"| SQLU["TargetTable.upsert<br/>INSERT ... ON CONFLICT"]
    KIND -->|"DELETE"| SQLD["TargetTable.delete<br/>DELETE ... WHERE 키"]
```

리스너는 Debezium 말을 `Change` 로 바꾸기만 하고, 동기화를 찾고 컬럼 이름을 바꾸는 일은 유스케이스와 도메인이 한다. 실패하면 어떻게 되는지는 2장의 거절 기준을 따른다.

| 받은 메시지 | 대상 `item` 에 | 왜 |
|---|---|---|
| `r`, `c`, `u` | `after` 를 upsert | 셋을 나누지 않는다. 초기 복사(`r`)가 이미 있는 행을 줄 수도, `u`가 아직 없는 행에 올 수도 있다 |
| `d` | 메시지 키의 기본 키로 지운다. 없어도 성공 | `d` 에는 `after` 가 없다. 키는 늘 원본 기본 키다 |
| 값이 `null` (tombstone) | 건너뛴다 | Kafka에게 하는 말이라 반영할 것이 없다 (아래 3장) |
| 그 밖의 `op` (`t` 등) | 로그만 남긴다 | 지금 원본 설정에서는 오지 않는다 |

컬럼 매핑은 앱 DB에 저장된 동기화에서 읽는다(8장). 지금 동기화의 매핑 `id → item_id`, `name → title`, `price → price_won` 으로 만들어지는 SQL은 이렇다.

```sql
INSERT INTO "item" ("item_id", "title", "price_won") VALUES (?, ?, ?)
ON CONFLICT ("item_id") DO UPDATE SET "title" = EXCLUDED."title", "price_won" = EXCLUDED."price_won";

DELETE FROM "item" WHERE "item_id" = ?;
```

`EXCLUDED` 는 "넣으려다 충돌해서 못 넣은 행"이다. 없으면 넣고, 있으면 그 행의 새 값으로 고친다. 한 문장이라 사이에 다른 쓰기가 끼지 않는다.

메시지는 키와 값 모두 `{"schema": ..., "payload": ...}` 로 감싸여 온다(Connect의 JSON 변환기 기본값). 쓰는 것은 `payload` 뿐이다. 메시지마다 `schema` 가 붙어 무겁지만, 끄려면 커넥터 설정을 바꿔야 해서 지금은 그대로 둔다.

## 2. 정한 것

### 우리 테이블은 JPA, 남의 테이블은 JdbcTemplate

처음에는 대상 `item` 을 JPA 엔티티로 쓰려 했다. 바꾼 이유는 tablelink가 무엇을 만드는지에 있다.

| | JPA 엔티티 | JdbcTemplate |
|---|---|---|
| 테이블을 언제 아나 | 컴파일할 때. `Item` 클래스를 써 둬야 한다 | 실행 중. SQL을 만들어 보낸다 |
| 운영자가 화면에서 고른 테이블 | 클래스를 만들 수 없다 | 컬럼 매핑으로 SQL을 만들면 된다 |
| 대상 DB 연결 | 앱이 뜰 때 정해진다 | 실행 중에 만들 수 있다 |

반영이 하는 일은 결국 "컬럼 매핑으로 SQL 만들기"다. 그래서 대상 테이블은 JdbcTemplate으로 쓴다. 앱 DB의 테이블(동기화, 컬럼 매핑, 거절된 변경)는 우리가 설계하는 고정된 테이블이라서 JPA로 쓴다.

메시지를 `Product` 같은 클래스로 바꾸지 않고 `JsonNode` 로 다루는 것도 같은 이유다. `after` 안의 컬럼은 테이블마다 다르다.

### 대상 DB 연결은 스프링 빈으로 만들지 않는다

대상 접속 정보는 `spring.datasource` 가 아니라 `tablelink.target` 아래에 두고, 반영 코드 안에서 `DataSource` 와 `JdbcTemplate` 을 직접 만든다. → 2026-12-23 부터는 설정이 아니라 동기화가 고른 대상 DB 의 연결을 database 모듈에서 빌린다([고른 DB 에 붙기](picked-db.md)).

스프링은 `DataSource` 빈이 하나라도 있으면 "직접 만들었네" 하고 자동 설정을 끈다. 대상 DB를 빈으로 만들면 앱 DB의 DataSource, JPA, Flyway까지 직접 설정해야 한다. 나중에는 운영자가 등록한 DB에 실행 중에 연결해야 하니, 지금 모양이 그때와도 같다.

### 층으로 나눈다 (ADR 0002)

처음에는 받기 → 꺼내기 → 쓰기를 `ChangeListener` 하나에 두었다. [ADR 0002](../adr/0002-hexagonal-inside-modules.md)에 따라 2026-12-08 넷으로 나눴다. 2026-12-10에 `application` 안을 `port/in`, `port/out`, `service` 로 다시 나눴다.

```
kafka/                 @PrimaryAdapter    ChangeListener: Debezium 메시지 → Change. 에러 처리기(ErrorHandlerConfig)
application/port/in/   @PrimaryPort       ApplyChange(유스케이스)
application/port/out/  @SecondaryPort     TargetTable(나가는 포트: 대상 테이블)
application/service/                      ApplyChangeService
domain/                @Application       Change(UPSERT/DELETE, 컬럼 매핑대로 바꾸기), RejectedByTargetException·NoSyncException(거절)
jdbc/                  @SecondaryAdapter  JdbcTargetTable: 대상 연결과 SQL. 제약 위반 → RejectedByTargetException
```

- Debezium 말(`payload`, `op` r/c/u/d, tombstone)은 kafka 어댑터에서 끝난다. 도메인은 "있게 하라(UPSERT)", "없게 하라(DELETE)"만 안다.
- 값은 컬럼 이름 → 값(`Map`)으로 넘기고 타입은 JDBC 에 맡긴다. 원본 테이블을 실행 중에 고르니 컬럼을 필드로 만들 수 없다.
- 리스너와 구현 클래스는 공개하지 않는다. 다른 모듈이 부를 일이 없다.
- 컬럼 매핑은 옮길 때 `JdbcTargetTable` 의 SQL 에 박아 둔 채로 두었다가, B-2에서 저장된 동기화에서 읽게 했다(8장).

옮긴 뒤 같은 실험을 다시 했다.

| 실험 | 옮기기 전 | 옮긴 뒤 |
|---|---|---|
| 넣기, 고치기, 지우기 | 대상에 그대로 | 같다 (305번 넣고 고침, 302번 지움) |
| 가격 -1 (대상 `CHECK (price_won > 0)`) | 바로 거절, 뒤 행은 들어감, `rejected_change` 한 줄 | 같다 (303번 거절, 304번 들어감, `reason` 문구 같음) |
| `verify()` | 층 검사 없음 | 통과 |

### 거절 기준: 행의 값 문제만 거절하고, 나머지는 버리지 않고 다시 한다

5장과 6장 실험에서 "10번 하고 버린다"가 두 경우 모두에 맞지 않았다. 대상에 쓰다 난 에러를 셋으로 나눈다.

| | 예 | 다시 하면 되나 | 모든 행이 실패하나 | 처리 |
|---|---|---|---|---|
| ① 행의 값 | 제약 위반(5장), 값이 너무 김 | 안 됨 | 아니오, 그 행만 | **거절된 변경으로 남기고 다음 행으로** |
| ② 대상 접속 | DB 꺼짐, 타임아웃(6장) | 기다리면 됨 | 예 | 버리지 않고 다시 한다 |
| ③ 대상 테이블 모양 | 운영자가 대상 테이블에서 컬럼을 지움, 매핑의 컬럼 이름이 대상에 없음 | 안 됨 | 예 | 지금은 ②처럼 다시 한다 |
| ④ 동기화 없음 | 동기화를 지웠는데 그 원본 테이블의 변경이 옴 (8장) | 안 됨 | 그 원본 테이블 전부 | **거절된 변경으로 남기고 다음 행으로** |
| 그 밖의 모르는 에러 | | 모름 | 모름 | ②처럼 다시 한다 |

```mermaid
flowchart TD
    FAIL["반영하다 예외"] --> Q1{"RejectedByTargetException<br/>행의 값 문제 ①"}
    Q1 -->|"예"| REJ["다시 하지 않는다<br/>ChangeRejected 이벤트"]
    Q1 -->|"아니오"| Q2{"NoSyncException<br/>동기화 없음 ④"}
    Q2 -->|"예"| REJ
    Q2 -->|"아니오"| RETRY["5초 쉬고 같은 메시지를 다시<br/>대상 접속 ②, 테이블 모양 ③, 모르는 에러"]
    RETRY -->|"성공할 때까지"| FAIL
    REJ --> OPS["operation 이 rejected_change 에 남김"]
    OPS --> NEXT["오프셋을 옮기고 다음 메시지로"]
```

다시 하지 않을 것을 고르는 곳은 `apply/kafka/ErrorHandlerConfig` 의 `addNotRetryableExceptions` 한 줄이다. 나머지는 모두 버리지 않고 다시 한다.

가르는 것은 DB 에러 코드(SQLState)가 아니라 Spring 예외 종류다. Spring이 Postgres와 MySQL의 에러 코드를 같은 예외로 바꿔 주니, MySQL 대상이 와도 기준이 그대로다.

- ① `DataIntegrityViolationException`. jdbc 어댑터가 도메인 예외 `RejectedByTargetException` 으로 바꿔 던지고, 에러 처리기는 그것만 본다
- ② `DataAccessResourceFailureException`, `TransientDataAccessException`
- ③ `BadSqlGrammarException`
- ④ 유스케이스가 던지는 도메인 예외 `NoSyncException`

고른 이유:
- **확실히 행의 문제인 것만 거절한다.** ②를 거절로 남기면 DB가 1분 꺼진 동안의 변경 수천 개가 거절된 변경으로 쌓인다. 모르는 에러는 잃지 않는 쪽으로 둔다.
- **③은 행이 아니라 동기화 전체의 일이다.** 거절로 남기면 뒤의 모든 행이 거절로 쌓이고, 다시 하면 영원히 기다린다. 동기화를 `FAILED` 로 멈추는 것이 맞지만, 동기화 상태가 아직 코드에 없어서 동기화 정의와 운영을 만들 때 다룬다.

감수한 것: 모르는 종류의 행 문제가 생기면 그 행에서 반영이 멈춘다. 대신 사라지지 않는다. 조용히 사라지는 것보다 멈춘 것이 낫다. 멈춘 것이 화면에 보이게 하는 일(지연)은 동기화 운영에서 한다.

## 3. tombstone

DELETE 한 번에 Debezium은 메시지를 **두 개** 보낸다. 둘은 키가 같아 같은 파티션에 순서대로 들어간다.

```
DELETE FROM product WHERE id = 101;

→ 키 id=101, 값 {op=d, before={id:101}, after=null}   우리에게: "이 행 지워졌어, 너도 지워"
→ 키 id=101, 값 null                                  Kafka에게: "이 키 메시지는 다 치워도 돼"
```

Kafka에는 같은 키의 옛 메시지를 지우고 마지막 것만 남기는 압축(compaction)이 있다. 마지막 메시지가 `d` 면 그것이 영원히 남는다. 값이 `null` 인 메시지(묘비, tombstone)가 있어야 압축이 그 키를 통째로 치운다.

토픽에 들어간 메시지는 읽는 쪽 모두에게 가니까 반영도 tombstone을 받는다. 할 일은 바로 앞의 `d` 에서 이미 했으니 건너뛴다. 건너뛰지 않으면 `null` 을 JSON으로 읽다가 에러가 난다.

커넥터 설정 `tombstones.on.delete=false` 로 끌 수도 있지만 켜 둔다. 토픽을 압축으로 쓰게 되면 필요하고, 반영은 어떤 커넥터의 메시지든 받을 수 있어야 한다.

## 4. 해 본 것: 같은 메시지를 두 번 받기

같은 메시지가 다시 오는 때는 둘이다.

1. **앱이 죽을 때:** 대상에 쓰고 나서, Kafka에 오프셋을 옮기기 전에 죽으면 다시 켰을 때 같은 메시지를 또 받는다.
2. **Debezium이 죽을 때:** Kafka에 넣고 나서, 원본 DB에 슬롯 위치를 옮기기 전에 죽으면 같은 변경을 한 번 더 넣는다([Debezium 따라 하기](debezium-walkthrough.md)).

그 순간에 맞춰 죽이기는 어려우니, 컨슈머 그룹의 오프셋을 맨 앞으로 되돌려 이미 반영한 메시지를 전부 다시 읽혔다.

| | 한 것 | 결과 |
|---|---|---|
| 1 | 앱을 켠 채로 오프셋 되돌리기 | Kafka가 거절했다. `Assignments can only be reset if the group 'tablelink-apply' is inactive` |
| 2 | 앱을 끄고 되돌린 뒤 다시 켜기 | 메시지 15개를 다시 읽고, `item` 이 원본 `product` 와 같아졌다(4행). 처음에 놓친 초기 복사분도 채워졌다 |
| 3 | 2를 한 번 더 | `item` 이 그대로였다 |

넣었다 지운 행(100, 101)은 다시 읽을 때 `c` 로 들어갔다가 뒤따르는 `d` 로 다시 지워져 남지 않았다. 같은 메시지를 다시 받아도 **순서대로 끝까지 읽으면** 원본과 같아진다. 동기화 도메인의 불변식 5(두 번 와도 결과가 같다)와 6(한 행의 변경은 순서대로)이 함께 있어야 되는 일이다([동기화 도메인](../domain/sync-model.md)).

되돌리는 명령은 [README](../../README.md)에 있다.

## 5. 해 본 것: 대상이 거절하면

원본과 대상의 제약이 다르면 원본은 받아 준 변경을 대상이 거절한다. 대상 `item` 에만 `CHECK (price_won > 0)` 을 더하고, 원본에 가격이 `-1` 인 200번과 정상인 201번을 이어서 넣었다.

| | 한 것 | 결과 |
|---|---|---|
| 1 | 200번(가격 -1), 201번을 원본에 넣기 | 원본에는 둘 다 있다 |
| 2 | 앱 로그 보기 | ERROR는 마지막에 한 번만 찍혔다. `Backoff FixedBackOff{interval=0, currentAttempts=10, maxAttempts=9} exhausted` |
| 3 | 대상 보기 | 201번만 있고 200번은 없다. 오프셋은 넘어갔고 LAG 0 |
| 4 | 대상의 규칙을 지우기 | 200번은 들어오지 않았다 |

알게 된 것:
- **다시 시도하는 것은 Kafka가 아니다.** Kafka는 달라는 오프셋의 메시지를 줄 뿐이다. 앱 안의 Spring Kafka 에러 처리기가 "다시 할까, 넘어갈까"를 정하고, 컨슈머가 같은 오프셋부터 다시 가져온다. 기본값은 기다림 없이 모두 10번이다.
- **중간 실패는 ERROR로 찍히지 않는다.** 순식간에 10번을 하고 마지막에 한 번만 찍으니, 다시 시도하지 않은 것처럼 보인다.
- **포기한 메시지는 "처리한 것"이 된다.** 에러 처리기는 Kafka에 에러를 알리지 않고 오프셋을 옮긴다. DLT(실패한 메시지를 모으는 토픽)를 설정하지 않았으면 그 변경은 로그 한 줄만 남기고 사라진다.
- **원본과 대상이 어긋났는데 아무도 모른다.** 원인을 고쳐도 200번은 저절로 오지 않는다. 원본에서 그 행이 다시 바뀌거나, 오프셋을 되돌려야 들어온다. 그래서 거절된 변경을 남기고 운영 화면에 보여야 한다.

## 6. 해 본 것: 대상 DB가 꺼지면

5장은 행 하나의 문제였다. 대상 DB 전체가 꺼지면 어떻게 되는지, 꺼 두는 시간을 바꿔 가며 원본에 한 행씩 넣었다.

| | 꺼 둔 시간 | 결과 |
|---|---|---|
| A | 약 1분 | 다시 켜자 들어왔다 |
| B | 약 2분 40초 | 들어왔다. 3번째 시도에서 접속에 성공했다 |
| C | 약 9분 | **사라졌다.** 오프셋은 넘어갔고 LAG 0 |

B의 로그:

```
19:57:21  op=c id=203                                  1번째 시도
19:57:51  Seeking to offset 18                         에러 처리기가 같은 메시지로 되감음
          Record in retry and not yet recovered
          op=c id=203                                  2번째 시도
19:58:21  Seeking to offset 18
          op=c id=203                                  3번째 시도
19:58:40  (대상 DB 다시 켜짐)                           3번째 시도가 성공
```

알게 된 것:
- **간격 30초는 정해 둔 기다림이 아니다.** 에러 처리기는 기다림 없이 바로 다시 한다. 시도마다 커넥션 풀(Hikari)이 접속을 30초 기다리다 포기해서 30초 간격이 됐다.
- **그래서 대상 DB가 약 5분(30초 × 10번) 넘게 꺼지면, 그동안의 변경이 모두 사라진다.** 행에는 아무 잘못이 없는데도 그렇다.
- **5장과 6장은 같은 처리를 받으면 안 된다.** 5장(행 하나의 값이 문제)은 다시 해도 안 되니 거절된 변경으로 남기고 다음 행으로 가야 한다. 6장(대상 전체가 문제)은 남기지 말고 돌아올 때까지 기다려야 한다. 지금은 둘 다 "10번 하고 버린다"이다.

## 7. 거절 기준을 넣은 뒤

에러 처리기를 바꿨다(지금은 `apply/kafka/ErrorHandlerConfig`). Spring Boot는 `CommonErrorHandler` 빈을 찾아 리스너에 끼워 주니 리스너 코드는 그대로다.

- `DataIntegrityViolationException`(①)은 다시 하지 않고 바로 그만둔다. 그만둘 때 부르는 곳(recoverer)에서 지금은 `거절` 로그만 남긴다.
- 그 밖의 에러는 5초 쉬고 끝없이 다시 한다. 실제 간격은 접속 대기 30초를 더해 35초쯤이다.

5장, 6장 실험을 다시 했다.

| | 한 것 | 바꾸기 전 | 바꾼 뒤 |
|---|---|---|---|
| 1 | 대상에 `CHECK (price_won > 0)`, 원본에 205번(가격 -1)과 206번 | 10번 다시 하고 버림 | 바로 `거절` 로그, 206번은 들어감 |
| 2 | 대상 DB를 끄고 207번을 넣은 뒤 약 34분 뒤 켬 | 5분 넘으면 사라짐 | 켜자 들어옴 |

이제 ②는 사라지지 않는다. ①은 여전히 로그 한 줄만 남기고 넘어가니, 다음은 이것을 거절된 변경으로 남기는 일이다.

### 거절된 변경 남기기

```mermaid
sequenceDiagram
    participant EH as 에러 처리기 apply
    participant REG as 이벤트 기록 event_publication
    participant REC as ChangeRejectedListener operation
    participant DB as 앱 DB rejected_change
    EH->>REG: 트랜잭션 안에서 ChangeRejected 내보내기와 함께 송장 적기
    EH->>EH: 커밋, 오프셋 옮기기
    REG->>REC: 커밋된 뒤 이벤트 전달
    REC->>DB: 거절된 변경 저장
    alt 저장 성공
        REC->>REG: 송장 완료, 지움
    else 저장 실패
        REC-->>REG: 송장 FAILED 로 남음
        REG->>REC: 앱을 다시 켤 때 다시 보냄
    end
```

recoverer가 `ChangeRejected` 이벤트(`apply` 맨 위 패키지, 공개)를 내보내고, `operation` 의 `RejectedChangeRecorder`(지금은 `operation/event/ChangeRejectedListener`)가 `@ApplicationModuleListener` 로 받아 앱 DB `rejected_change` 에 남긴다. `apply` 는 누가 받는지 모른다.

**사람이 읽을 컬럼을 함께 남긴다 (2026-12-13, O-1).** 처음에는 받은 메시지(`message_key`, `message_value`)만 남겼다. 키가 `{"schema":{…긴 스키마…},"payload":{"id":306}}` 모양이라 화면에 그대로 보일 수 없었다. 그래서 에러 처리기가 반영할 때와 같은 `DebeziumMessage` 로 메시지를 한 번 더 풀어 원본 테이블·종류·키를 이벤트에 싣고, `operation` 이 V5 로 더한 컬럼 셋에 남긴다.

| 컬럼 | 예 | 비고 |
|---|---|---|
| `source_table` | `public.product` | |
| `op` | `u` | Debezium 글자 그대로. 넣기·고치기는 화면이 바꿔 보인다 |
| `row_key` | `{id=306}` | 다시 넣을 때는 받은 메시지를 그대로 쓴다 |

- 고른 것: 남길 때 함께 적는다. Debezium 모양을 아는 곳이 `apply/kafka` 하나로 남는다.
- 고르지 않은 것: 읽을 때 `operation` 이 JSON 을 푸는 것(메시지 모양을 아는 곳이 둘이 된다), 예외에 실어 던지는 것(도메인 예외가 Kafka 사정을 알게 된다).
- 감수한 것: 거절은 드물어서 메시지를 두 번 푸는 비용은 문제가 안 된다. V5 전에 남은 줄은 새 컬럼이 비어 있다.
- 확인: 원본 306번 이름을 바꾸자 가격 -1 로 거절됐고, 19번에 `public.product / u / {id=306}` 이 남았다.

`@ApplicationModuleListener` 는 내보낸 쪽 트랜잭션이 **커밋된 뒤에** 불린다. recoverer는 트랜잭션 밖에서 돌기 때문에 `TransactionTemplate` 으로 감싸서 내보낸다.

| | 내보내는 곳 | 결과 |
|---|---|---|
| b | 트랜잭션 밖 | `거절` 로그는 찍히는데 `rejected_change` 는 비어 있다. 에러도 없다 |
| c | `TransactionTemplate` 안 | 남는다. `reason` 에 `violates check constraint "item_price_positive"`, `Failing row contains (209, 불량4, -1)` |

`reason` 은 Spring Kafka가 감싼 예외의 가장 안쪽 원인(`NestedExceptionUtils.getMostSpecificCause`)이다. 겉 예외의 말은 "Listener method ... threw exception" 이라 운영자에게 쓸모가 없다.

### 이벤트를 잃지 않게: 이벤트 기록

받는 쪽(`RejectedChangeRecorder`)의 저장이 실패하면 어떻게 되는지 보려고, 앱 DB `rejected_change` 에 `CHECK (false) NOT VALID` 를 걸어 새 행을 막았다.

| | 이벤트 기록 | 한 것 | 결과 |
|---|---|---|---|
| a | 없음 | 210번 거절 → 막은 것 풀기 | 저장 실패는 로그만 남고 오프셋은 넘어갔다. 풀어도 210번은 **돌아오지 않았다** |
| c | 켬 | 211번 거절 → 막은 것 풀기 → 앱 다시 켜기 | `event_publication` 에 `FAILED` 로 남았다가, 다시 켜자 다시 보내져 `COMPLETED`(시도 2번). 211번이 남았다 |

a에서 사라진 이유: 받는 쪽은 내보낸 트랜잭션이 커밋된 **뒤에** 돈다. 그 에러는 스프링 트랜잭션 쪽이 로그만 남기고 삼켜서 에러 처리기까지 올라오지 않는다. 에러 처리기는 recoverer가 성공한 줄 알고 오프셋을 옮긴다. 이벤트는 메모리에만 있었으니 다시 보낼 것이 없다.

이벤트 기록(Spring Modulith event publication registry)은 이벤트를 내보낼 때 **같은 트랜잭션 안에서** `event_publication` 테이블에 "이 이벤트를 이 리스너에게"를 적는다. 받는 쪽이 끝내면 완료를 표시하고, 못 끝내면 남는다. `republish-outstanding-events-on-restart: true` 로 앱을 켤 때 남은 것을 다시 보낸다. transfersystem에서 직접 만든 아웃박스와 같은 생각을, 앱 안 모듈 사이에 라이브러리로 쓴 것이다.

테이블은 Spring Modulith가 만들게 하지 않고, 라이브러리에 든 Postgres DDL(`spring-modulith-events-jdbc` 2.2.0 `schemas/v2/schema-postgresql.sql`)을 따라 Flyway V2로 만들었다.

### 끝난 이벤트 기록은 지운다 (`completion-mode: delete`)

기본값(`update`)은 받는 쪽이 끝내도 행을 지우지 않고 완료 시각만 채운다. 거절이 생길 때마다 행이 늘어난다.

| 값 | 끝나면 | 지난 기록 보기 |
|---|---|---|
| `update` (기본) | 같은 테이블에 남기고 완료 시각을 채운다 | 된다 |
| `delete` | 지운다 | 안 된다 |
| `archive` | `event_publication_archive` 로 옮긴다 | 된다 (테이블 하나 더) |

`delete` 를 골랐다. 이 테이블은 "아직 못 끝낸 일을 잃지 않기" 위한 송장이다. 끝난 송장은 할 일이 없고, 내용은 이미 `rejected_change` 에 있다. 이벤트가 언제 누구에게 갔는지 증명해야 하는 곳이면 `update` 나 `archive` 를 쓴다. `archive` 는 테이블을 Flyway로 하나 더 만들어야 해서 실험하지 않았다.

| | 한 것 | 결과 |
|---|---|---|
| a | 설정을 바꾸고 앱 다시 켜기 | 이미 끝난 기록(211번)은 그대로 남았다. 설정은 앞으로 끝나는 것에만 쓰인다 |
| b | 212번 거절 (저장 성공) | `rejected_change` 에 남고, 송장은 생겼다가 바로 지워졌다 |
| c | `rejected_change` 를 막고 213번 거절 | 송장이 `FAILED` 로 **남았다**. 풀고 다시 켜자 213번이 저장되고 송장이 지워졌다 |

실패한 송장까지 지우면 앞의 구멍이 다시 열리는데, `delete` 는 끝난 것만 지운다.

## 8. 저장된 컬럼 매핑으로 반영 (B-2, 2026-12-10)

반영이 코드에 박힌 컬럼 매핑 대신, 만들기 API로 앱 DB에 저장한 동기화의 컬럼 매핑을 쓴다.

```mermaid
sequenceDiagram
    participant L as ChangeListener kafka
    participant S as ApplyChangeService
    participant M as SyncMappings sync
    participant C as Change domain
    participant T as JdbcTargetTable jdbc
    L->>S: apply(public.product, 원본 컬럼 이름의 Change id name price)
    S->>M: findBySourceTable(public.product)
    M-->>S: 대상 테이블 item, 컬럼 매핑
    S->>C: mappedBy(컬럼 매핑)
    C-->>S: 대상 컬럼 이름의 새 Change item_id title price_won
    S->>T: upsert 또는 delete
    T->>T: 이름은 따옴표로 감싸고 값은 물음표로 넘겨 SQL 실행
```

이름이 바뀌는 곳은 `Change.mappedBy` 하나다.

고른 것:
- **컬럼 이름 바꾸기는 도메인(`Change.mappedBy`)에 둔다.** 반영의 업무 규칙이다. `Change` 는 값 객체(record)라서 고치지 않고 새 `Change` 를 돌려준다. 원본 컬럼 이름의 변경이 그대로 남아, 두 번 불려도 결과가 같다.
- **지우기의 키도 바꾼다.** 원본 키 `{id: 5}` 를 대상 키 `{item_id: 5}` 로. 가장 놓치기 쉬워 테스트(`ChangeTest`)를 이것 하나로 했다.
- **원본 테이블 이름은 토픽 이름이 아니라 메시지의 `source` 에서 꺼낸다.** 토픽 이름은 커넥터 설정으로 바뀔 수 있다.
- **sync 가 공개한 `SyncMappings` 를 유스케이스가 바로 부른다.** apply 안에 포트를 하나 더 두면 넘겨주기만 하는 클래스가 된다.
- **메시지마다 앱 DB에서 컬럼 매핑을 읽는다.** 캐시는 두지 않았다. 덕분에 매핑을 고치면 멈춰 있던 메시지가 다음 재시도에서 바로 풀린다(아래 B2-4a).

| | 한 것 | 결과 |
|---|---|---|
| B2-3 | 원본에서 310번 넣기(1200) → 고치기(1500) → 지우기 | 대상에 생김 → 1500으로 고쳐짐 → 사라짐. 거절 없음, lag 0 |

### 이름에 SQL 조각을 넣으면 (주입)

JDBC의 `?` 는 값에만 쓸 수 있고 테이블·컬럼 이름에는 못 쓴다. 이름은 문자열로 붙는데, 그 이름이 운영자 입력(만들기 API)에서 온다. 컬럼 이름을 `item_id = item_id OR item_id` 로 한 동기화를 API로 만들고(201로 통과) 원본에서 한 줄을 지웠다.

| | 바꾸기 전 (이름을 그대로 붙임) | A: 따옴표로 감쌈 | A + B: 만들 때 이름 검사 |
|---|---|---|---|
| 만들기 API | 201 | 201 | **400** |
| 원본에서 지운 것 | 304 한 줄 | 307 한 줄 | |
| 실행된 SQL | `DELETE FROM item WHERE item_id = item_id OR item_id = ?` | `DELETE FROM "item" WHERE "item_id = item_id OR item_id" = ?` | |
| 대상 `item` | 7줄 → **0줄** | 7줄 그대로 | |
| 반영 | 조용히 성공, 거절 없음, lag 0 | "그런 컬럼 없음" 에러, 5초마다 재시도 | |

동기화를 정상 매핑으로 다시 만들자, A에서 멈춰 있던 307 지우기가 다음 재시도에서 통과했다(lag 0).

두 겹으로 막는다.

| 겹 | 자리 | 하는 일 |
|---|---|---|
| A 마지막 | `JdbcTargetTable.quote` | 이름을 `"` 로 감싸고 안의 `"` 는 `""` 로. 이름이 어디서 왔든 SQL로 읽히지 않는다 |
| B 앞문 | `Sync` 생성자 | 대상 테이블·컬럼 이름은 소문자 영문, 숫자, `_` 만. 이상한 이름은 만들 때 400 |

감수한 것:
- **따옴표를 쓰면 Postgres가 대소문자를 구분한다.** B를 소문자만 받게 한 이유다. 대문자·한글 이름을 쓰는 대상 테이블은 지금 연결할 수 없다. DB 등록이 생기면 대상의 실제 컬럼 목록과 맞춰 보는 방식으로 바꾼다.
- **스키마가 붙은 대상 테이블(`public.item`)는 안 된다.** 감싸면 테이블 하나의 이름으로 읽힌다.
- **따옴표와 upsert 문법은 Postgres 것이다.** MySQL은 백틱(`` ` ``)과 `ON DUPLICATE KEY UPDATE` 를 쓴다. MySQL 대상은 `TargetTable` 의 구현을 하나 더 두는 쪽으로 간다.

### 동기화가 없으면

처음에는 동기화가 없으면 `IllegalStateException` 을 던졌다. 거절이 아니라서 에러 처리기가 끝없이 다시 했다.

| | 한 것 | 바꾸기 전 | 바꾼 뒤 (`NoSyncException` 을 거절로) |
|---|---|---|---|
| 1 | 동기화를 지우고 원본 풀 10번 가격을 950으로 | lag 1에서 멈춤. 그 뒤 변경도 모두 멈춤 | `rejected_change` 에 한 줄, lag 0 |
| 2 | 동기화를 다시 만들고 990으로 | | 대상 10번이 990 |

계속 다시 하기(뒤의 변경이 모두 멈춤), 건너뛰기(조용히 버림) 대신 거절로 남겼다. 잃지 않고, 운영자 눈에 보이고, 반영은 계속 흐른다.

감수한 것: 동기화를 지워도 커넥터는 그대로라, 그 원본 테이블이 바뀔 때마다 거절이 쌓인다. 동기화를 지울 때 커넥터도 지우는 일(지우기 기능)에서 막는다. → 2026-12-11 지우기가 커넥터, 슬롯, publication 까지 지우게 됐다([시작·멈춤·지우기](sync-lifecycle.md)). 이제는 손으로 만든 커넥터가 남아 있을 때만 생긴다.

`RejectedByTargetException` 을 다시 쓰지 않았다. 대상까지 가지도 않았는데 "대상이 거절했다"고 남으면 `rejected_change` 를 읽는 사람이 헷갈린다.

### 원인을 모르고 넘어간 것

B2-2를 앱으로 시험할 때 309번 넣기에서 반영이 멈췄고, 그동안 대상에 쓴 수가 0이었다. 앱 로그를 보지 않고 넘어가서 원인은 모른다(짐작: 고치기 전 코드로 앱이 떠 있었다). B2-3에서 그 코드가 통째로 바뀐 뒤 앱을 다시 켜자 309번이 반영됐다.

## 9. 아직 안 한 것

- **앱을 켜지 않아도 다시 보내기.** 지금은 앱을 다시 켤 때만 남은 이벤트를 다시 보낸다.
- **거절된 변경 다시 넣기.** 원인을 고친 뒤 남긴 메시지를 다시 반영한다. 화면은 미리 보기로만 그려 두었다([운영 화면](../ui/operation-screens.md)).
- ~~**토픽 이름.**~~ 2026-12-23 에 풀었다. 커넥터마다 `topic.prefix` 를 따로 주고, 리스너는 패턴으로 들어 토픽 이름의 id 로 동기화를 찾는다([ADR 0003](../adr/0003-name-per-sync.md)). 예전 메모: 리스너가 듣는 토픽 `tablelink.public.product` 는 아직 코드에 박혀 있다. 앱이 만드는 커넥터도 `topic.prefix` 를 `tablelink` 로 두어 같은 토픽에 쓴다([시작·멈춤·지우기](sync-lifecycle.md)).
- **원본 하나, 대상 여럿.** 반영은 이제 동기화 id 로 찾는다. 다시 넣기만 `findBySourceTable` 을 쓰고, 이것은 하나만 돌려준다. 원본 하나를 여러 대상에 보내는 동기화가 생기면 목록으로 바꾼다.
- **반영은 동기화 상태를 보지 않는다.** 커넥터가 시작할 때만 생겨 `DRAFT` 의 변경은 오지 않는다. 그래서 상태 검사를 넣지 않았다([시작·멈춤·지우기](sync-lifecycle.md) 5장).
- **원본 키와 대상 키가 어긋날 때.** 원본 기본 키를 대상 기본 키가 아닌 컬럼에 짝지으면 `ON CONFLICT` 컬럼이 어긋난다. 만들 때 검사할 일이다.
- **③ 대상 테이블 모양 문제는 여전히 끝없이 다시 한다.** 동기화를 `FAILED` 로 멈추는 일은 동기화 상태를 만들 때 한다.
- **MySQL 대상.** upsert 문법이 다르다(Postgres `ON CONFLICT`, MySQL `ON DUPLICATE KEY UPDATE`). 대상 DB 종류마다 SQL을 만드는 곳이 필요하다.
- **초기 복사 끝 알리기.** 마지막 `r` 메시지에 `snapshot=last` 가 붙는다. 이걸 보고 `SNAPSHOTTING` → `RUNNING` 을 누가 알릴지는 모듈 지도의 열린 문제로 남아 있다.
