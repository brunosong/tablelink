# 반영

> 시스템 설계. [모듈 지도](module-map.md)의 `apply` 모듈이 하는 일을 처음 흐름(원본 `product` → 대상 `item`)으로 만들고 정한 것을 적는다.
> 상태: 처음 흐름 끝 (2026-12-05), 거절 실험 (2026-12-06). 칸 매핑은 아직 코드에 박혀 있다. 용어는 [용어집](../domain/glossary.md)을 따른다.

## 한 줄로

**Kafka에서 변경 하나를 받아, 칸 매핑대로 대상 표에 쓰는 SQL 한 문장으로 바꾼다. 같은 변경을 두 번 받아도 결과가 같게 쓴다.**

```
원본 Postgres ──→ Kafka Connect(Debezium) ──→ Kafka 토픽 ──→ 앱(apply) ──→ 대상 Postgres
                  변경을 메시지로 만든다       tablelink.      칸 매핑대로     item
                                             public.product  upsert·delete
```

Connect와 앱은 Kafka를 사이에 두고 서로를 모른다. 앱이 꺼져 있어도 Debezium은 토픽에 쌓고, 앱은 다시 켜지면 컨슈머 그룹 `tablelink-apply`가 기억하는 오프셋부터 읽는다. 대상에 쓰는 일을 Connect(JDBC 싱크)에 맡기지 않은 이유는 [ADR 0001](../adr/0001-modular-monolith-debezium.md)에 있다.

## 1. 메시지마다 할 일

| 받은 메시지 | 대상 `item` 에 | 왜 |
|---|---|---|
| `r`, `c`, `u` | `after` 를 upsert | 셋을 나누지 않는다. 초기 복사(`r`)가 이미 있는 행을 줄 수도, `u`가 아직 없는 행에 올 수도 있다 |
| `d` | 메시지 키의 기본 키로 지운다. 없어도 성공 | `d` 에는 `after` 가 없다. 키는 늘 원본 기본 키다 |
| 값이 `null` (tombstone) | 건너뛴다 | Kafka에게 하는 말이라 반영할 것이 없다 (아래 3장) |
| 그 밖의 `op` (`t` 등) | 로그만 남긴다 | 지금 원본 설정에서는 오지 않는다 |

칸 매핑은 지금 코드에 박아 두었다: `id → item_id`, `name → title`, `price → price_won`.

```sql
INSERT INTO item (item_id, title, price_won) VALUES (?, ?, ?)
ON CONFLICT (item_id) DO UPDATE SET title = EXCLUDED.title, price_won = EXCLUDED.price_won;

DELETE FROM item WHERE item_id = ?;
```

메시지는 키와 값 모두 `{"schema": ..., "payload": ...}` 로 감싸여 온다(Connect의 JSON 변환기 기본값). 쓰는 것은 `payload` 뿐이다. 메시지마다 `schema` 가 붙어 무겁지만, 끄려면 커넥터 설정을 바꿔야 해서 지금은 그대로 둔다.

## 2. 정한 것

### 우리 표는 JPA, 남의 표는 JdbcTemplate

처음에는 대상 `item` 을 JPA 엔티티로 쓰려 했다. 바꾼 이유는 tablelink가 무엇을 만드는지에 있다.

| | JPA 엔티티 | JdbcTemplate |
|---|---|---|
| 표를 언제 아나 | 컴파일할 때. `Item` 클래스를 써 둬야 한다 | 실행 중. SQL을 만들어 보낸다 |
| 운영자가 화면에서 고른 표 | 클래스를 만들 수 없다 | 칸 매핑으로 SQL을 만들면 된다 |
| 대상 DB 연결 | 앱이 뜰 때 정해진다 | 실행 중에 만들 수 있다 |

반영이 하는 일은 결국 "칸 매핑으로 SQL 만들기"다. 그래서 대상 표는 JdbcTemplate으로 쓴다. 앱 DB의 표(동기화, 칸 매핑, 거절된 변경)는 우리가 설계하는 고정된 표라서 JPA로 쓴다.

메시지를 `Product` 같은 클래스로 바꾸지 않고 `JsonNode` 로 다루는 것도 같은 이유다. `after` 안의 칸은 표마다 다르다.

### 대상 DB 연결은 스프링 빈으로 만들지 않는다

대상 접속 정보는 `spring.datasource` 가 아니라 `tablelink.target` 아래에 두고, 반영 코드 안에서 `DataSource` 와 `JdbcTemplate` 을 직접 만든다.

스프링은 `DataSource` 빈이 하나라도 있으면 "직접 만들었네" 하고 자동 설정을 끈다. 대상 DB를 빈으로 만들면 앱 DB의 DataSource, JPA, Flyway까지 직접 설정해야 한다. 나중에는 운영자가 등록한 DB에 실행 중에 연결해야 하니, 지금 모양이 그때와도 같다.

### 한 파일에 둔다

받기 → 꺼내기 → 쓰기를 `apply/listener/ChangeListener` 하나에 두었다. 처음 흐름에서는 흐름이 한눈에 보이는 게 낫다. 모듈 지도에 적은 `apply/domain`(변경 하나를 칸 매핑대로 바꾸기)은 칸 매핑을 저장하고 표가 여럿이 될 때 나눈다.

리스너는 하위 패키지에 둔다. 다른 모듈이 부를 일이 없는 입구라서, 맨 위 패키지(공개)에 두지 않는다.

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

## 6. 아직 안 한 것

- **거절된 변경 남기기.** 5장처럼 지금은 대상이 거절한 변경이 사라진다. 이것을 거절된 변경(`RejectedChange`)으로 남기고 `ChangeRejected` 이벤트로 운영에 알린다.
- **칸 매핑 저장.** 토픽 이름, 대상 표, 칸 짝이 코드에 박혀 있다. 동기화 정의에서 앱 DB에 저장하고 `sync` 에서 읽어 온다.
- **MySQL 대상.** upsert 문법이 다르다(Postgres `ON CONFLICT`, MySQL `ON DUPLICATE KEY UPDATE`). 대상 DB 종류마다 SQL을 만드는 곳이 필요하다.
- **초기 복사 끝 알리기.** 마지막 `r` 메시지에 `snapshot=last` 가 붙는다. 이걸 보고 `SNAPSHOTTING` → `RUNNING` 을 누가 알릴지는 모듈 지도의 열린 문제로 남아 있다.
