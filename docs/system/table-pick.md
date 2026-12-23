# 테이블 고르기

> 시스템 설계. 동기화를 만들 때 테이블과 컬럼을 입력하지 않고, 등록된 DB 에서 읽어 고른다.
> 상태: T-1 (실제 값 보기), T-2a (원본 기본 키), T-2b (대상 테이블 이름), T-2c (대상 기본 키), T-2d (신호 테이블), T-3a (DB 목록 공개), T-3b (테이블 규칙), T-3c-1 (못 읽음 알리기), T-3c-2 (고를 것 모으기), T-3c-3 (화면 앞부분), T-4a (저장할 것), T-4b (도메인과 저장), T-4d-1 (컬럼 매핑 실험), T-4d-2 (만들기 유스케이스), T-4e-1 (컬럼 매핑 줄), T-4e-2 (만들기 버튼), T-4e-3 (함께 흐르기), T-5 (자리 옮기기) 끝 (2026-12-22).
> 화면은 [동기화 화면](../ui/sync-screens.md) 4장, 테이블 목록은 [DB 등록](database.md) 13장.

## 범위

**이번에는 고르기만 한다.** 동기화에 고른 DB 의 id 도 함께 남기지만, 실제로 붙는 곳은 아직 설정 파일 하나다.

| 쪽 | 실제로 붙는 곳 |
|---|---|
| 원본 | Connect 커넥터 ← `tablelink.source.hostname/port` |
| 대상 | apply ← `tablelink.target.url` |

| | 범위 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **고르기만 한다. 붙는 쪽을 고른 DB 로 바꾸는 일은 다음 기능** | 그 전까지는 설정 파일과 같은 DB 를 골라야 실제로 흐른다 |
| ㄴ | 커넥터 주소, `${file:...}` 비밀번호, apply 접속까지 한 번에 | 단계가 두 배쯤이고 Debezium 과 apply 를 함께 건드린다 |

**ㄱ을 고른다.** 화면과 규칙(불변식)을 먼저 끝낸다. 붙는 쪽 바꾸기는 실험이 많아 따로 한다.

## 단계

| 단계 | 할 일 | 검증 | 상태 |
|---|---|---|---|
| T-1 | 대상 DB 를 등록하고 원본·대상 테이블 목록을 실제로 받아 본다 | 대상 `item` 의 컬럼과 기본 키가 나온다 | 끝 |
| T-2a | 결정: 원본 기본 키 없는 테이블 (불변식 1) | 기본 키 없는 테이블을 만들어 재현 | 끝 |
| T-2b | 결정: 대상 테이블 이름에 스키마를 붙이나 | apply 가 `public.item` 을 받는지 | 끝 |
| T-2c | 결정: 대상 기본 키를 DB 에서 받기, 두 컬럼이면 | apply 의 SQL 을 어긋난 키로 실행 | 끝 |
| T-2d | 신호 테이블을 어디서 빼나 | | 끝 |
| T-3a | database 가 등록된 DB 목록을 공개한다 (`sources()`, `targets()`) | `ModularityTests` | 끝 |
| T-3b | 6장의 규칙을 sync 도메인에 둔다 | 단위 테스트 | 끝 |
| T-3c-1 | 테이블을 못 읽을 때 sync 에 알리는 방법 | 대상 DB 를 끄고 재현 | 끝 |
| T-3c-2 | 유스케이스: DB·테이블 목록을 모아 규칙을 붙인다. sync 가 `DatabaseCatalog` 를 처음 부른다 | `ModularityTests` | 끝 |
| T-3c-3 | 화면 앞부분 `/syncs/pick` | 고른 테이블의 컬럼이 보인다, 실험 넷 | 끝 |
| T-4a | 결정: 동기화에 더 저장할 것, 이미 있는 동기화 15 | 컬럼을 더하는 마이그레이션을 재현 | 끝 |
| T-4b | 도메인과 저장: 불변식 2 새 모양, 마이그레이션 V8 | `SyncTest`, API 로 만들고 다시 꺼내기 | 끝 |
| T-4d-1 | 실험: 컬럼 매핑이 잘못되면 무엇이 깨지나 | apply 의 SQL 을 대상에서 재현 | 끝 |
| T-4d-2 | 만들기 유스케이스: DB id 로 테이블을 다시 읽고 검사 | API 로 잘못된 요청 400, 맞는 요청 201 | 끝 |
| T-4e-1 | 화면: 두 테이블을 고르면 원본 컬럼마다 받을 대상 컬럼을 고르는 줄 | product → item 에 줄 3개, id 에 item_id 가 골라져 있다 | 끝 |
| T-4e-2 | 화면: 만들기 버튼. 실패하면 같은 화면에 이유 | 잘못된 매핑은 이유, 맞으면 목록으로 | 끝 |
| T-4e-3 | 화면으로 만들고 시작해 변경이 흐르는지 | memo → memo_copy 가 흐른다 | 끝 ([ADR 0003](../adr/0003-name-per-sync.md) 뒤) |
| T-5 | 미리 보기 지우기, `/syncs/pick` 을 `/syncs/new` 로, 문서 | `/preview/syncs/new` 404 | 끝 |

형식 ⚠ (대상 컬럼이 더 짧음 등)는 막는 규칙이 아니라 알리기라 이번에는 뺀다.

## 1. 실제 값 (T-1)

대상 `분석 대상` 을 등록했다 (id 6, `localhost:35432/target`). 대상에는 Connect 가 붙지 않고 apply(앱)만 붙어서, `tablelink.target.url` 과 같은 주소로 넣었다. 연결 시험은 접속과 테이블만 보고 통과했다.

| DB | 테이블 | 컬럼 | 기본 키 |
|---|---|---|---|
| 운영 원본 (id 3) | `public.memo` | id bigint, body text (빈 값 허용) | id |
| | `public.product` | id bigint, name character varying, price integer | id |
| | `public.tablelink_signal_15` | id, type, data | id |
| 분석 대상 (id 6) | `public.item` | item_id bigint, title character varying, price_won integer | item_id |

지금 있는 동기화 15 (손으로 입력해 만든 것) 와 견주면:

| 동기화 15 에 저장된 것 | 테이블 목록에서 오는 것 |
|---|---|
| 원본 테이블 `public.product` | `public` + `product` |
| 대상 테이블 **`item`** | `public` + `item` |
| 대상 기본 키 `item_id` (운영자가 고름) | `primaryKey [item_id]` (DB 가 줌) |
| 컬럼 매핑 id→item_id, name→title, price→price_won | 원본 컬럼 3개, 대상 컬럼 3개 |

T-2 에서 정할 것이 드러났다.

- **대상 테이블 이름에 스키마를 붙이나.** 지금 apply 는 `item` 으로 쓴다. 고르면 `public.item` 이 온다.
- **대상 기본 키를 고르지 않아도 된다.** DB 가 준다. 기본 키가 두 컬럼 이상인 테이블은 어떻게 하나.
- **신호 테이블이 원본 목록에 나온다.** 앞에서 정한 대로 sync 가 뺀다.
- **`character varying` 에 길이가 없다.** 형식 ⚠ 를 만들 때 길이(`character_maximum_length`)를 더 읽어야 한다. 이번 범위가 아니다.

## 2. 원본 기본 키가 없는 테이블 (T-2a)

원본에 `CREATE TABLE note (body text)` 를 만들고, 실험하는 동안만 커넥터 `table.include.list` 에 `public.note` 를 더했다.

| 경우 | 결과 |
|---|---|
| 테이블 목록 | `public.note`, `primaryKey []` |
| 넣기 | 들어간다. Kafka 메시지 `key = null`, `op = c` |
| 고치기 | **원본이 거절한다.** `cannot update table "note" because it does not have a replica identity and publishes updates` |
| 지우기 | **원본이 거절한다.** `cannot delete from table "note" because it does not have a replica identity and publishes deletes` |
| 커넥터에서 뺀 뒤 고치기 | 된다. publication 에서도 빠졌다 |

Debezium 이 테이블을 publication 에 넣으면, Postgres 는 고치기·지우기를 알릴 때 어느 행인지 말해야 한다(replica identity, 기본값은 기본 키). 기본 키가 없으면 말할 수 없어서 고치기·지우기 자체를 막는다. **동기화 하나를 잘못 만들면 원본을 쓰는 서비스가 고치기와 지우기를 못 한다.** 넣기는 되지만 key 가 비어 대상에서 행을 찾을 수 없다.

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **고를 수 없게 막는다.** 목록에는 꺼서 보이고 이유를 적는다. 만들기 요청이 직접 와도 서버가 막는다 | 기본 키 없는 테이블은 원본 담당자가 기본 키를 넣어야 동기화할 수 있다 |
| ㄴ | tablelink 가 `REPLICA IDENTITY FULL` 로 바꿔 고치기·지우기를 살린다 | 손님의 테이블을 바꾼다. key 는 여전히 비어 대상에서 행을 찾지 못하고, 같은 행 둘을 구별하지 못한다 |

**ㄱ을 고른다.** 불변식 1 이 이것이다. 숨기지 않고 꺼서 보이는 것은 "내 테이블이 왜 없지" 를 막으려고다.

## 3. 대상 테이블 이름 (T-2b)

테이블 목록은 스키마와 이름을 따로 준다(`public`, `item`). 지금 동기화는 이름만(`item`) 저장하고, apply 는 이름을 통째로 큰따옴표로 감싼다(SQL 조각 막기, [반영](apply.md) 8장).

| 경우 | 결과 |
|---|---|
| `public.item` 으로 만들기 요청 | 400 "대상 이름은 소문자 영문, 숫자, _ 만 쓸 수 있다" |
| `SELECT ... FROM "public.item"` | `relation "public.item" does not exist`. 따옴표 안의 점은 글자다 |
| `SELECT ... FROM "public"."item"` | 된다 |

이름만 저장하면 다른 스키마의 같은 이름 테이블(`report.item`)를 골라도 apply 는 `public.item` 에 쓴다.

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **이름만 저장한다. 고르기에서 기본 스키마(`public`) 테이블만 고르게 하고 다른 스키마 테이블은 꺼서 보인다** | 다른 스키마 테이블은 아직 동기화할 수 없다 |
| ㄴ | 스키마를 따로 저장하고 apply 가 `"public"."item"` 으로 감싼다 | 마이그레이션, `Sync`, 불변식 3 비교, apply 를 함께 바꾼다 |
| ㄷ | `public.item` 한 줄로 저장하고 apply 가 점으로 자른다 | 이름 규칙을 어댑터가 갖는다 |

**ㄱ을 고른다.** 지금 대상 스키마는 하나이고 범위가 "고르기만" 이다. 막는 곳이 화면에 보여 엉뚱한 테이블에 쓰는 일은 없다. MySQL 대상은 DB 가 곧 스키마라 등록한 DB 의 테이블을 모두 고를 수 있다.

## 4. 대상 기본 키 (T-2c)

apply 는 대상에서 행을 찾을 때 저장된 `target_key_column` 을 읽지 않는다. Debezium 메시지 key(원본 기본 키)의 이름을 컬럼 매핑으로 바꿔 쓴다.

```
key {"id": 201} → 짝 id → item_id → {"item_id": 201}
→ ON CONFLICT ("item_id") ...,  DELETE ... WHERE "item_id" = 201
```

그래서 "원본 기본 키가 가는 대상 컬럼" 이 대상 기본 키가 아니면 깨진다. 지금 불변식 2("대상 기본 키를 채우는 짝이 있나")는 이것을 못 잡는다. 원본 `name → item_id`, `id → title` 이면 통과한다.

apply 가 만들 SQL 을 대상에서 트랜잭션 안에서 실행하고 되돌렸다.

| 경우 | 결과 |
|---|---|
| `ON CONFLICT ("item_id")` (맞는 짝) | 된다 |
| `ON CONFLICT ("title")` (어긋난 짝) | `there is no unique or exclusion constraint matching the ON CONFLICT specification`. 넣기·고치기가 모두 거절된 변경이 된다 |
| `DELETE ... WHERE "title" = '201'` | **오류 없이 실행된다.** 제목이 '201' 인 행을 지우거나 아무것도 지우지 않는다. 아무도 모른다 |

### 결정 1: 어긋남을 막는 규칙

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **불변식 2 를 "원본 기본 키가 짝으로 가는 대상 컬럼 = 대상 기본 키" 로 바꾼다.** 둘 다 DB 가 준다. 운영자는 기본 키를 고르지 않는다. 화면과 서버가 막는다 | `target_key_column` 은 DB 가 준 값을 담는다 |
| ㄴ | 운영자가 고르게 두고 "원본 기본 키가 채우나" 만 더 본다 | 고를 필요 없는 것을 고르게 해 틀릴 기회가 남는다 |

**ㄱ을 고른다.** DB 가 정답을 안다. 동기화 하나만 보면 알 수 있는 규칙이라 `Sync` 가 검사한다.

### 결정 2: 기본 키가 두 컬럼 이상인 테이블

Debezium(key 에 모든 컬럼), apply(`ON CONFLICT ("a", "b")`, `WHERE a = ? AND b = ?`), 테이블 목록(`primaryKey` 가 목록)은 이미 여러 컬럼을 받는다. 동기화 저장(`target_key_column` 하나)만 못 받는다.

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **원본·대상 모두 기본 키가 한 컬럼인 테이블만 고른다.** 여러 컬럼은 꺼서 이유를 보인다 | 주문 줄 같은 테이블은 아직 동기화할 수 없다 |
| ㄴ | 키 컬럼을 여러 개 저장하고 규칙을 "컬럼들이 같은가" 로 | 마이그레이션과 규칙을 바꾼다. 지금 확인할 실제 예가 없다 |

**ㄱ을 고른다.** 지금 테이블은 모두 한 컬럼이다. 넓힐 때는 저장과 규칙만 바꾸면 된다.

## 5. 신호 테이블 (T-2d)

`tablelink_signal_{id}` 는 tablelink 가 원본에 만든 테이블이다(다시 읽기 신호). 기본 키 `id` 한 컬럼, `public` 이라 앞의 규칙을 모두 통과한다. database 는 있는 그대로 주고 sync 가 뺀다([DB 등록](database.md) 11장).

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **숨긴다.** `tablelink_signal_` 로 시작하는 원본 테이블을 목록에서 뺀다 | 손님의 테이블 이름이 우연히 이렇게 시작하면 그 테이블도 숨는다 |
| ㄴ | 꺼서 보이고 "tablelink 가 쓰는 테이블" 라고 적는다 | 동기화가 늘수록 목록에 운영자와 상관없는 테이블이 는다 |

**ㄱ을 고른다.** 기본 키 없는 테이블은 운영자의 테이블이라 이유를 보여야 고칠 수 있다. 신호 테이블은 tablelink 의 테이블이라 운영자가 고칠 것이 없다.

## 6. 정한 규칙 모음

| 규칙 | 원본 테이블 | 대상 테이블 | 보이는 모양 | 근거 |
|---|---|---|---|---|
| tablelink 신호 테이블 | 숨김 | | 안 보임 | 5장 |
| 기본 키가 없다 | 막음 | 막음 | 꺼서 이유 | 2장 (원본이 고치기·지우기를 못 함), 4장 (`ON CONFLICT` 거절) |
| 기본 키가 두 컬럼 이상 | 막음 | 막음 | 꺼서 이유 | 4장 결정 2 |
| `public` 이 아닌 스키마 (Postgres) | | 막음 | 꺼서 이유 | 3장 |
| 원본 기본 키가 대상 기본 키로 가지 않는다 | 만들기를 막음 | | 컬럼 매핑 아래 이유 | 4장 결정 1 (불변식 2) |
| 이미 동기화가 있는 대상 테이블 | | 막음 | 꺼서 이유 | 불변식 3 |

## 7. 등록된 DB 목록 공개 (T-3a)

sync 가 쓸 수 있는 것은 database 의 공개 타입뿐이다. `FindDatabases` 는 database 안쪽 포트이고 도메인 `Database` 를 돌려줘 밖에 줄 수 없다. 그래서 공개 포트 `DatabaseCatalog` 에 `sources()`, `targets()` 를 더하고 `DatabaseInfo(id, name)` 을 돌려준다.

- **메서드 둘로 나눈다.** `databases(role)` 은 역할 enum `DatabaseRole` 이 database 안쪽이라 sync 에 보일 수 없다.
- **이름과 id 만 준다.** 고르기 목록에는 이름이 보이고, 고른 뒤 id 로 테이블을 읽는다.
- **`findAll()` 뒤 자바에서 거른다.** 등록된 DB 는 몇 개라 저장소에 `findByRole` 을 늘릴 이유가 없다.

**기본 스키마를 함께 준다 (T-3a 뒤에 더함).** T-2b 의 "public 테이블만" 을 그대로 쓰면 MySQL 대상은 스키마가 DB 이름이라 테이블이 모두 막힌다. sync 는 테이블이 어느 종류의 DB 것인지 모른다. 그래서 `DatabaseInfo(id, name, defaultSchema)` 로 기본 스키마를 함께 주고, 규칙은 "기본 스키마의 테이블만" 이 된다. 기본 스키마를 정하는 것은 종류에 따른 규칙이라 도메인 `Database.defaultSchema()` 가 한다(Postgres 는 `public`, MySQL 은 DB 이름). `kind` 를 그대로 내보내면 sync 가 종류별 규칙을 알아야 해서 고르지 않았다.

## 8. 테이블 규칙 (T-3b)

6장의 규칙 중 테이블 하나만 보면 알 수 있는 것을 sync 도메인 `TableRules` 에 둔다. 고르는 화면(T-3c)과 만들기(T-4) 두 곳에서 쓴다.

| 메서드 | 받는 것 | 돌려주는 것 |
|---|---|---|
| `isSignalTable(table)` | 테이블 이름 | 신호 테이블이면 `true` → 숨긴다 |
| `whyNotSource(primaryKey)` | 원본 기본 키 | 못 쓰는 이유, 쓸 수 있으면 비어 있음 |
| `whyNotTarget(schema, defaultSchema, primaryKey)` | 대상 스키마, 그 DB 의 기본 스키마, 기본 키 | 같다 |

- **값을 받는다.** database 의 `TableInfo` 를 받으면 sync 도메인이 다른 모듈의 타입에 기댄다.
- **`Sync` 밖에 둔다.** 고르는 중에는 `Sync` 가 아직 없다.
- **신호 테이블 이름 앞부분을 한 곳에서 정한다.** 커넥터 어댑터도 `TableRules.SIGNAL_TABLE_PREFIX` 로 신호 테이블을 만든다. 한쪽만 바뀌면 신호 테이블이 목록에 다시 보인다.
- 테스트는 틀리기 쉬운 둘만 둔다: 두 컬럼 기본 키 원본("기본 키가 있나" 만 보면 통과한다), 기본 키는 맞지만 다른 스키마의 대상.
- 불변식 3(이미 쓰는 대상 테이블)은 다른 동기화를 봐야 해서 여기 없다. 유스케이스가 본다.

## 9. 테이블을 못 읽을 때 (T-3c-1)

고르는 화면은 원본과 대상 DB 의 테이블을 읽는다. 하나가 실패해도 다른 쪽은 고를 수 있어야 한다. 실패는 셋이다.

| 실패 | 예 | 고치는 사람 | 안쪽 예외 |
|---|---|---|---|
| 붙지 못함 | 대상 DB 가 꺼짐 | 운영자 | `CannotConnectException` |
| 비밀번호 파일 없음 | `db-3.properties` 를 지움 | 운영자 | `SecretNotFoundException` |
| 질의가 깨짐 | tablelink 의 SQL 이 틀림 | 개발자 | `IllegalStateException` |

앞의 둘은 database 의 도메인 예외라 sync 가 이름을 쓸 수 없다. 쓰면 `ModularityTests` 가 실패하고, 못 잡으면 화면 전체가 500 이 된다.

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **공개 예외 `CatalogUnavailableException` 하나를 두고, `DatabaseCatalogService.tables` 가 앞의 둘을 바꿔 던진다.** 이유 문구와 원래 예외를 담는다 | 예외 클래스가 하나 는다 |
| ㄴ | 두 예외를 공개 패키지로 옮긴다 | sync 가 database 의 실패 종류를 다 알아야 한다. `CannotConnectException` 은 연결 시험도 쓰는 안쪽 일이다 |
| ㄷ | sync 가 `RuntimeException` 을 통째로 잡는다 | 앱 고장까지 "못 읽었다" 로 묻힌다 (D-4d 에서 나눈 것을 다시 섞는다) |

**ㄱ을 고른다.** 두 실패가 처음 만나는 곳이 서비스라 거기서 바꾼다. 질의 고장은 바꾸지 않아 500 그대로다. API 의 409 처리도 이 예외로 바꿨다.

| `GET /api/databases/{id}/tables` | 바꾸기 전 | 바꾼 뒤 |
|---|---|---|
| 대상 DB 를 끔 | **500**, 0.1초 (포트가 바로 거절) | **409** "localhost:35432 에 대한 연결이 거부되었습니다 …" |
| 비밀번호 파일을 치움 | 409 | 409 "비밀번호를 찾을 수 없다: db-3 …" |

처음에는 409 처리를 화면 컨트롤러(`DatabasePageController`)에 두어 여전히 500 이었다. `@ExceptionHandler` 는 같은 컨트롤러로 온 요청의 예외만 잡는다. API 컨트롤러로 옮겨 409 가 됐다.

## 10. 고를 것 모으기 (T-3c-2)

sync 가 처음으로 database 를 부른다. 테이블이 무엇인지는 database 가 알고, 그 테이블로 동기화를 만들 수 있는지(신호 테이블, 이미 쓰는 대상 테이블, 기본 키 규칙)는 sync 가 안다. 둘을 합치는 곳은 sync 의 유스케이스 `FindTableChoices` 다.

| | 합치는 곳 | 고르지 않은 이유 |
|---|---|---|
| **ㄱ** | **sync 유스케이스가 database 를 부른다** | |
| ㄴ | database 가 sync 를 부른다 | database 가 동기화를 알아야 하고 서로를 부르게 된다 |
| ㄷ | 화면(컨트롤러)이 둘을 따로 불러 합친다 | 규칙이 어댑터에 들어간다. 만들 때 서버가 다시 막아야 해서(화면을 거치지 않은 요청, 본 뒤에 바뀐 상황) 같은 규칙을 또 쓰게 된다 |

`find(원본 DB id, 대상 DB id)` 의 답 (지금 값으로):

```
TableChoices
 ├ sourceDatabases [운영 원본(3)]     targetDatabases [분석 대상(6)]
 ├ sourceTables  memo, product        (tablelink_signal_15 는 숨김)
 └ targetTables  item  reason "이미 동기화가 있는 테이블이다"   (불변식 3, 동기화 15)
```

- **원본과 대상을 따로 `try` 한다.** `CatalogUnavailableException` 이 나면 그쪽만 `error` 에 이유를 담고 다른 쪽은 계속 고른다.
- **database 의 공개 타입(`DatabaseInfo`, `TableInfo`)을 답에 그대로 담는다.** 같은 컬럼의 타입을 sync 에 또 만들면 옮겨 담기만 하는 코드가 생긴다.
- **`reason` 은 없으면 `null` 이다.** 화면에서 바로 쓰기 쉽다.
- **불변식 3 은 아직 테이블 이름만 비교한다.** 대상 DB 가 하나라서다. 붙는 쪽을 고른 DB 로 바꾸는 다음 기능에서 "대상 DB + 테이블" 로 바꾼다.
- 테스트는 새로 만들지 않는다. 규칙은 `TableRulesTest` 가 보고, "한쪽만 실패" 는 T-3c-3 에서 대상 DB 를 진짜로 끄고 본다.

## 11. 화면 앞부분 (T-3c-3)

`/syncs/pick` 은 고를 때마다 폼을 GET 으로 다시 보낸다(`?sourceDb=3&targetDb=6&sourceTable=public.product`). 고른 값이 주소에 남아 새로고침해도 그대로다. 지금의 입력 화면 `/syncs/new` 는 T-4 가 끝날 때까지 둔다. 미리 보기는 `syncs/pick-sample` 로 이름만 옮겼다.

실험하려고 대상 DB 에 `memo_copy (memo_id bigint PRIMARY KEY, content text)` 를 만들었다. 대상 테이블이 `item` 하나뿐이고 동기화 15 가 쓰고 있어서, 그대로면 대상을 하나도 고를 수 없다. 컬럼 이름을 원본 `memo (id, body)` 와 다르게 지어 T-4 의 컬럼 고르기를 확인한다.

| 경우 | 화면 |
|---|---|
| 원본 운영 원본, 대상 분석 대상, 원본 `product` 고름 | 원본 `memo`, `product` (신호 테이블은 없음). 대상 `item` 꺼짐 "✕ 이미 동기화가 있는 테이블이다", `memo_copy` 고를 수 있음. `product` 의 컬럼 id(기본 키)·name·price |
| 꺼진 `item` 을 주소로 보냄 | 고르지 않은 것이 된다 |
| 대상 DB 를 끔 | 대상 쪽만 "✕ 테이블 목록을 읽지 못했다 / localhost:35432 에 대한 연결이 거부되었습니다 …". 원본은 그대로 고른다 |
| 원본에 `note (body text)` 를 잠깐 만듦 | `note` 꺼짐 "✕ 기본 키가 없어 동기화할 수 없다" |

원본 DB 컬럼에 대상 DB id 를 주소로 넣으면 500 이다(`고를 수 있는 DB 가 아니다`). 화면에서는 고를 수 없는 값이라 그대로 둔다.

## 12. 동기화에 더 저장할 것 (T-4a)

더하는 컬럼: `source_database_id`, `target_database_id` (어느 DB 를 골랐나, 1장 범위 ㄱ), `source_key_column` (새 불변식 2 를 검사하려면 원본 기본 키가 필요하다).

앱 DB `sync` 에는 동기화 15 한 줄이 있다. 트랜잭션 안에서 컬럼을 더해 보고 되돌렸다.

| 경우 | 결과 |
|---|---|
| `ADD COLUMN source_database_id BIGINT NOT NULL` | `column "source_database_id" of relation "sync" contains null values` |
| `ADD COLUMN source_database_id BIGINT` | 된다. 동기화 15 의 값은 비어 있다 |

빈 값은 더 큰 문제로 이어진다. 저장소에서 꺼낼 때 `Sync.restore` 가 생성자를 다시 불러 규칙을 검사한다. 새 불변식 2 는 원본 기본 키를 알아야 하는데 동기화 15 는 비어 있어, 꺼내는 순간 예외가 난다. 목록 화면이 500 이 되고, apply 가 product 변경을 받을 때 동기화를 찾지 못해 흐르던 동기화가 멈춘다.

| | 방법 | 감수하는 것 |
|---|---|---|
| ㄱ | 빈 값을 허용하고 도메인도 받아 준다 | 규칙에 "예전 것은 빼고" 라는 구멍이 남는다 |
| ㄴ | V8 에서 빈 값 허용으로 더하고, 동기화 15 를 손으로 채우고, V9 에서 `NOT NULL` | 마이그레이션이 둘이다 |
| **ㄷ** | **동기화 15 를 API 로 지우고, V8 은 처음부터 `NOT NULL`. 새 화면으로 다시 만든다** | 동기화 15 가 사라진다. 남은 거절된 변경(LEFT 1건)은 다시 만들기 전까지 다시 넣기가 실패한다 |

**ㄷ을 고른다.** 아직 손님이 없어 구멍이나 마이그레이션 두 번을 남길 이유가 없다. `product → item` 을 새 화면으로 다시 만드는 것이 그대로 확인이 된다. 거절된 변경은 동기화 id 가 아니라 원본 테이블 이름으로 동기화를 찾아, 다시 만들면 다시 넣기도 된다.

**실무에서는 ㄴ이다.** 손님의 동기화를 지울 수 없다. 값을 무엇으로 채울지는 SQL 이 몰래 정하지 않고 사람이 정한다(V4 와 같은 생각).

## 13. 도메인과 저장 (T-4b)

`Sync` 생성자가 바뀌면 만드는 곳(유스케이스, API, 예전 입력 화면)과 꺼내는 곳(JPA 의 `restore`) 이 모두 컴파일되지 않는다. 그래서 도메인과 저장을 한 단계로 했다.

- **불변식 2 새 모양** (`Sync` 생성자): 원본 기본 키를 받는 짝이 없으면 "원본 기본 키 id 를 받는 대상 컬럼이 없다", 다른 컬럼으로 가면 "원본 기본 키 id 는 대상 기본 키 item_id 로 가야 한다: 지금은 title". `SyncTest` 는 예전 규칙이 놓치던 `id → title, name → item_id` 로 바꿨다.
- **V8**: `source_database_id`, `source_key_column`, `target_database_id` 를 `NOT NULL` 로 더한다. 앞서 동기화 15 를 멈추고 지웠다(커넥터, 슬롯, publication, 신호 테이블이 함께 지워졌다). DB id 에 외래 키는 두지 않는다. `registered_database` 는 database 모듈의 테이블이다.
- **`CreateSync` 는 아직 키 컬럼을 요청에서 그대로 받는다.** T-4d 에서 고른 DB 의 테이블을 다시 읽어 정한다.
- **예전 입력 화면 `/syncs/new` 를 지웠다.** 고른 DB 의 id 를 보낼 수 없다. 두 길을 남기면 만들기 규칙이 갈라진다. T-4e 까지는 API 로만 만든다.

| 확인 | 결과 |
|---|---|
| 앱 시작 | Flyway 가 V8 을 적용했다 |
| `POST /api/syncs` 어긋난 짝 (`id → title`) | 400 "원본 기본 키 id 는 대상 기본 키 item_id 로 가야 한다: 지금은 title" |
| 맞는 짝 | 201, 동기화 16. 앱 DB 에 `3, public.product, id, 6, item, item_id` |
| 만든 뒤 `/syncs` (꺼낼 때 `restore` 가 규칙을 다시 검사) | 200 |
| 동기화 16 | 확인 뒤 지웠다. T-4e 에서 화면으로 다시 만든다 |

## 14. 컬럼 매핑이 잘못되면 (T-4d-1)

`Sync` 는 컬럼 이름의 모양만 본다. 그 컬럼이 진짜 있는지는 보지 않는다. apply 가 만들 SQL 을 대상에서 트랜잭션 안에서 실행하고 되돌렸다. apply 는 원본 행에 없는 원본 컬럼의 매핑을 건너뛴다(`Change.rename`).

| 경우 | 결과 |
|---|---|
| `name → titel` (대상에 없는 컬럼) | `column "titel" of relation "item" does not exist` |
| `price_won`(NOT NULL) 을 받는 매핑이 없다 | `null value in column "price_won" ... violates not-null constraint` |
| `nmae → title` (원본에 없는 컬럼, 대상 NOT NULL) | `null value in column "title" ...` |
| `bdoy → content` (원본에 없는 컬럼, 대상은 빈 값 허용) | **오류 없이 들어간다.** `content` 가 비어 있다 |

앞의 셋은 변경이 올 때마다 모두 거절된 변경이 된다. 마지막은 아무도 모르게 값이 사라진다. 시작한 뒤에는 컬럼 매핑을 고치지 않으니(불변식 4) 만들 때 막아야 한다.

| 규칙 | 막는 경우 |
|---|---|
| 가. 매핑의 원본 컬럼은 원본 테이블에 있다 | `nmae`, `bdoy` |
| 나. 매핑의 대상 컬럼은 대상 테이블에 있다 | `titel` |
| 다. 대상의 NOT NULL 컬럼은 모두 매핑이 채운다 | `price_won` 이 빠짐 |

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **가·나·다를 만들 때 모두 막는다** | NOT NULL 이어도 기본값(DEFAULT)이 있으면 넣기가 되는데, 기본값을 읽지 않아 그런 컬럼도 막힌다. 필요해지면 `column_default` 를 읽는다 |
| ㄴ | 가·나만 막고 다는 화면에 ⚠ 로 알린다 | 넣기가 모두 거절되는 동기화가 만들어진다 |

**ㄱ을 고른다.** 지금 대상 테이블에는 기본값이 있는 컬럼이 없다.

## 15. 만들기 유스케이스 (T-4d-2)

요청에서 키 컬럼을 뺐다. 운영자가 정할 값이 아니라서, 받으면 틀릴 기회만 생긴다. 대상 테이블도 고르기 화면처럼 `스키마.이름` 으로 받고, 저장은 이름만 한다(T-2b).

```
POST /api/syncs {sourceDatabaseId 3, sourceTable "public.memo", targetDatabaseId 6, targetTable "public.memo_copy", columnMappings}
  1. 고른 DB 가 원본·대상인가        DatabaseCatalog.sources(), targets()
  2. 테이블을 다시 읽는다            DatabaseCatalog.tables(3), tables(6)      읽지 못하면 409
  3. 테이블 하나만 보는 규칙         TableRules.whyNotSource, whyNotTarget     (도메인)
  4. 컬럼 매핑이 두 테이블에 맞나    TableRules.whyMappingsDoNotFit            (도메인, 14장의 가·나·다)
  5. 이미 동기화가 있는 대상인가     SyncRepository (불변식 3)                 (유스케이스)
  6. new Sync(키 = DB 가 준 id, memo_id)  불변식 2, 이름 모양              (도메인)
```

4를 `Sync` 생성자가 아니라 `TableRules` 에 둔 것은, 저장소에서 꺼낼 때(`restore`)도 생성자를 다시 부르는데 그때는 테이블의 컬럼 목록이 없기 때문이다. 만들 때만 보는 규칙이다.

API 로 확인했다.

| 요청 | 결과 |
|---|---|
| `nmae → title` | 400 원본 테이블에 없는 컬럼이다: nmae |
| `bdoy → content` (14장에서 조용히 사라지던 것) | 400 원본 테이블에 없는 컬럼이다: bdoy |
| `name → titel` | 400 대상 테이블에 없는 컬럼이다: titel |
| `price_won` 매핑 없음 | 400 대상의 NOT NULL 컬럼을 받는 매핑이 없다: price_won |
| 원본 자리에 대상 DB 6 | 400 고를 수 있는 DB 가 아니다: 6 (고르기 화면은 아직 500) |
| 대상 DB 를 끄고 보냄 | 409 연결이 거부되었다 |
| `memo → memo_copy`, `id → memo_id`, `body → content` | 201. 저장된 키는 DB 가 준 `id`, `memo_id` |

확인한 동기화는 지웠다.

## 16. 컬럼 매핑 줄 (T-4e-1)

두 테이블을 고르면 원본 컬럼마다 줄이 하나 생긴다. 줄에서 받을 대상 컬럼을 고르거나 "받지 않음" 으로 둔다. 대상 컬럼에는 NOT NULL 을 붙여 보인다.

- **화면은 검사하지 않는다.** 14장의 가·나·다는 만들 때 서버가 본다. 화면에도 넣으면 규칙이 두 곳에 생긴다.
- **원본 기본 키 줄에만 대상 기본 키를 미리 골라 둔다.** 반드시 그렇게 가야 하는 줄이다(불변식 2). 이름이 같은 컬럼끼리 미리 고르는 것은 하지 않았다. 지금 테이블들은 이름이 달라 쓸 일이 없다.
- 줄마다 `sourceColumn`, `targetColumn` 을 같은 순서로 보낸다. 다음 단계에서 이 둘을 짝지어 컬럼 매핑을 만든다.

## 17. 만들기 버튼 (T-4e-2)

같은 폼을 `POST /syncs/pick` 으로 보낸다. 줄마다 같은 이름이 여러 번 가고, Spring 이 순서대로 목록에 담는다.

```
sourceColumn = [id, name, price]
targetColumn = [item_id, title, ""]     같은 자리끼리 짝짓고, 빈 값("받지 않음") 줄은 뺀다
→ createSync.create(3, "public.product", 6, "public.item", [id→item_id, name→title])
```

| | 성공 | 실패 |
|---|---|---|
| 고른 것 | 목록으로 보낸다(PRG). 새로고침해도 또 만들지 않는다 | **같은 화면을 바로 다시 그린다.** 이유와 운영자가 고른 매핑을 그대로 둔다 |
| 고르지 않은 것 | | 실패해도 redirect. 고른 매핑이 사라져 처음부터 다시 골라야 한다 |

짝짓기는 폼의 모양을 푸는 일이라 컨트롤러(어댑터)에 두었다. 규칙은 없다. 테이블을 못 읽는 경우(`CatalogUnavailableException`)도 같은 화면에 이유로 보인다.

감수한 것: 원본 테이블의 컬럼이 하나뿐이고 그 줄을 "받지 않음" 으로 두면, Spring 이 빈 값 하나를 빈 목록으로 바꿔 500 이 난다. 그 줄은 기본 키라 어차피 실패할 요청이라 막지 않았다.

| 보낸 것 | 결과 |
|---|---|
| `product → item`, `price` 받지 않음 | 같은 화면에 "만들지 못했다 — 대상의 NOT NULL 컬럼을 받는 매핑이 없다: price_won". 고른 `item_id`, `title` 이 그대로 있다 |
| `price → price_won` 까지 고름 | 목록으로 가서 "동기화 18 — 만들었다". 저장된 키는 `id`, `item_id` |

동기화 18 은 T-4b 에서 지운 `product → item` 을 화면으로 다시 만든 것이라 남겼다.

## 18. 두 동기화를 함께 돌리니 (T-4e-3)

화면으로 `memo → memo_copy`(동기화 19)를 만들고, 18(`product → item`)과 함께 시작했다. 사용자는 "memo 는 들어올 것 같다", "거절된 변경은 모르겠다" 고 짐작했다.

| 본 것 | 결과 |
|---|---|
| 원본 memo 를 고치고 넣음 | 토픽 `tablelink.public.memo` 에 3개(초기 복사 `r` 1, `u`, `c`). **`memo_copy` 는 비어 있다.** apply 가 `tablelink.public.product` 만 듣는다 |
| 원본 product 를 고침 | 토픽에 오지 않았다. 커넥터 18 이 19 와 같은 `topic.prefix` 라 메트릭 이름이 겹쳐 시작하다 멈췄다. API 는 `RUNNING`, 슬롯은 `active = f` |
| product 의 거절된 변경 32 | `LEFT` 그대로다. 시작해도 예전 거절된 변경을 다시 넣지 않는다. 이유도 "동기화 없음"이 아니라 예전 실험의 check 제약(`item_price_positive`)이었다 |

동기화를 하나씩만 돌려서 드러나지 않던 문제다. 동기화마다 이름을 따로 주기로 했다([ADR 0003](../adr/0003-name-per-sync.md)). 바꾼 뒤 18, 19 를 지우고 화면으로 20, 21 을 다시 만들어 같은 실험을 했다.

| 본 것 | 바꾸기 전 (18, 19) | 바꾼 뒤 (20, 21) |
|---|---|---|
| 두 커넥터의 슬롯 | 하나가 `active = f` | 둘 다 `active = t` |
| 원본 memo 고침 | `memo_copy` 비어 있음 | `memo_copy` 에 2행 |
| 원본 product 고침 | `item` 그대로 | `item` 2번이 `공책3` |
| 거절된 변경 32 다시 넣기 | | 310 만 다시 읽혀 들어갔다. 신호 테이블 메시지 5개는 건너뛰었다. 새 거절 없음 |

옛 토픽 `tablelink.public.*` 넷은 지웠다.

## 19. 자리 옮기기 (T-5)

만드는 동안 `/syncs/pick` 에 두었던 화면을 `/syncs/new` 로 옮기고 "만드는 중" 표시를 뗐다. 샘플로 그린 미리 보기(`/preview/syncs/new`)는 지웠다. 미리 보기와 다른 점은 [동기화 화면](../ui/sync-screens.md) 4장에 적었다.

| 주소 | 결과 |
|---|---|
| `/syncs/new` | 200. "만드는 중" 표시 없음. 목록의 "+ 동기화 만들기" 가 여기로 온다 |
| `/syncs/pick` | 404 |
| `/preview/syncs/new` | 400. 404 를 예상했는데, 남아 있는 "동기화 하나" 미리 보기(`/preview/syncs/{id}`)가 `new` 를 id 로 받으려다 숫자가 아니라 400 을 냈다. 고르기 미리 보기는 없다 |
| `POST /syncs/new` 로 `product → item` | 같은 화면에 "대상 테이블 item 에는 이미 동기화가 있다" (동기화 20 이 있다) |

