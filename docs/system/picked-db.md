# 고른 DB 에 붙기

> 시스템 설계. 화면에서 고른 원본·대상 DB 에, 커넥터와 반영이 실제로 붙게 한다.
> 상태: B-1 (실험), B-2 (결정), B-3 (반영), B-4a (앱이 원본에 붙기), B-4b (Connect 가 원본에 붙기), B-5 (설정 정리) 끝 (2026-12-23).

## 1. 왜 하나

동기화는 고른 DB 의 번호(`source_database_id`, `target_database_id`)를 저장한다([테이블 고르기](table-pick.md)). 그런데 실제로 DB 에 붙는 두 곳은 이 번호를 보지 않고, `application.yml` 의 주소 하나만 쓴다.

| 하는 일 | 코드 | 붙는 곳 |
|---|---|---|
| 커넥터 만들기, 신호 테이블, 슬롯 지우기 | `KafkaConnectChangeCapture` | `tablelink.source.*` (늘 `source-postgres:15432/source`) |
| 대상에 쓰기 | `JdbcTargetTable` | `tablelink.target.*` (늘 `localhost:35432/target`) |

지금까지는 등록된 DB 가 원본 3, 대상 6 하나씩이고 설정 파일의 주소와 같아서 우연히 맞았다.

## 2. 단계

| 단계 | 하는 것 | 검증 | 상태 |
|---|---|---|---|
| B-1 | 실험: 대상 DB 를 하나 더 등록하고 그쪽 동기화를 만들어, 값이 어디로 가는지 | 고른 DB 가 아닌 곳으로 간다 | 끝 |
| B-2 | 결정: 반영과 커넥터가 고른 DB 의 주소와 비밀번호를 어떻게 얻나 (모듈 경계) | | 끝 |
| B-3 | 반영이 동기화의 대상 DB 에 붙는다 | B-1 을 다시 해서 고른 DB 에 들어간다 | 끝 |
| B-4a | 앱이 원본에 붙는 일(신호 테이블, 슬롯 지우기, 다시 읽기)을 동기화의 원본 DB 연결로 | 지우기·시작에서 슬롯과 신호 테이블이 그대로 지워지고 만들어진다 | 끝 |
| B-4b | 커넥터 설정의 주소와 비밀번호를 동기화의 원본 DB 로 (`${file:...}`) | 커넥터 설정에 등록된 값, 비밀번호는 평문이 아니다 | 끝 |
| B-5 | `tablelink.source.*`, `tablelink.target.*` 를 지우고 문서 정리 | 그 설정 없이 흐름이 그대로다 | 끝 |

실험부터 한다. 대상(B-3)을 원본(B-4)보다 먼저 한다. 대상은 앱 혼자 붙지만, 원본은 Connect 와 앱이 둘 다 붙고 비밀번호 파일까지 걸린다.

## 3. 엉뚱한 DB 로 간다 (B-1)

같은 대상 Postgres 안에 DB `report` 를 만들고 "리포트 대상"(7) 으로 등록했다. `report` 와 `target` 둘 다에 `memo_report (memo_id PK, content)` 를 만들고, 화면으로 동기화 22 (원본 3 `public.memo` → 대상 7 `memo_report`) 를 만들어 시작했다. 사용자는 "둘 다 들어갈 것" 이라고 짐작했다.

| DB | `memo_report` |
|---|---|
| `target` (설정 파일의 대상, 고르지 않음) | **2행.** 초기 복사 2 + 고침 1 (`2 리포트로 가야 함`) |
| `report` (고른 대상 7) | **비어 있다** |

반영은 메시지마다 붙는 곳이 하나뿐이라, 둘 다 들어갈 수는 없다. 오류도 거절도 없어서 운영자는 모른다. `target` 에 `memo_report` 가 없었다면 변경이 모두 거절된 변경이 됐을 것이다.

동기화 22 와 `report` DB 는 B-3 에서 같은 실험을 다시 하려고 남겼다.

## 4. database 모듈은 연결만 빌려준다 (B-2)

반영이 대상 DB 7 에 쓰려면 비밀번호가 있어야 한다. 비밀번호는 database 모듈만 파일(`secrets/db-7.properties`)로 갖고 있다. apply 는 이미 database 를 부를 수 있다(`allowedDependencies`).

| | database 가 내주는 것 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **연결(`DataSource`)만 빌려준다.** 커넥터 설정에는 비밀번호 없는 주소만 준다 | 공개 포트에 JDBC 타입이 보인다 |
| ㄴ | 주소와 비밀번호를 그대로 준다. 부르는 쪽이 연결을 만든다 | 비밀번호가 여러 모듈로 퍼진다 |

**ㄱ을 고른다.** 지금까지 지킨 "비밀번호는 앱 DB, 커넥터 설정, 화면에 두지 않는다" 를 그대로 지킨다. 커넥터의 비밀번호는 Connect 가 같은 파일을 `${file:/secrets/db-3.properties:password}` 로 직접 읽는다.

## 5. 반영이 고른 대상 DB 에 쓴다 (B-3)

```
메시지 (동기화 22)
  → ApplyChangeService: 동기화 22 의 매핑 → 대상 DB 7, 테이블 memo_report
  → DatabaseConnections.dataSource(7): 7번 주소 + 비밀번호 파일로 연결 풀을 만들어 빌려준다 (한 번 만들고 다시 쓴다)
  → JdbcTargetTable: 빌린 연결로 report DB 의 memo_report 에 쓴다
```

- database 모듈에 공개 포트 `DatabaseConnections` 를 더했다. 구현(`DatabaseConnectionsService`)은 DB 번호마다 연결 풀을 하나만 만들어 둔다. 메시지마다 만들면 풀이 끝없이 생긴다. 풀을 만드는 일은 나가는 포트 `ConnectionFactory` 와 어댑터 `JdbcConnectionFactory` 가 한다.
- **연결은 유스케이스가 빌려 어댑터에 넘긴다.** 처음에는 `JdbcTargetTable`(어댑터)이 `DatabaseConnections` 를 바로 불렀는데, `ModularityTests` 가 막았다. 어댑터가 다른 모듈의 들어오는 포트를 부르면 안 된다는 규칙이다([ADR 0002](../adr/0002-hexagonal-inside-modules.md)). `SyncMappings` 를 유스케이스가 부르는 것과 같은 모양으로 맞췄다. 감수한 것: 나가는 포트 `TargetTable` 과 유스케이스에 `DataSource` 가 보인다.
- 감수한 것: 등록된 DB 의 비밀번호를 바꾸면 앱을 다시 켜야 새 비밀번호로 붙는다. 지금은 비밀번호를 바꾸는 화면이 없다.

| 원본 memo 를 고침 | B-1 (바꾸기 전) | B-3 (바꾼 뒤) |
|---|---|---|
| 동기화 21 (대상 6) | `target.memo_copy` | `target.memo_copy` |
| 동기화 22 (대상 7) | **`target.memo_report`** (고르지 않은 곳) | **`report.memo_report`** (고른 곳) |

`target.memo_report` 에는 B-1 때 들어간 2행이 그대로 있다. 이제 아무도 쓰지 않는다.

## 6. 앱이 원본에 붙는 일 (B-4a)

원본 쪽은 붙는 곳이 둘이라 나눴다.

```
① 앱이 원본에 직접 붙음   신호 테이블 만들기·지우기, 슬롯 지우기, 다시 넣기   ← B-4a
② Connect 가 원본에 붙음   커넥터 설정의 주소와 비밀번호                     ← B-4b
```

B-3 과 같은 모양이다. 유스케이스(`ControlSyncService`, `RereadSourceService`)가 `DatabaseConnections` 에서 동기화의 원본 DB 연결을 빌려 `ChangeCapture` 에 넘긴다. `KafkaConnectChangeCapture` 는 설정 파일로 만들던 연결(`tablelink.source.jdbc-url`, `password`)을 쓰지 않는다. `pause`, `resume` 은 Connect 에만 말해서 연결을 받지 않는다.

| 확인 | 결과 |
|---|---|
| 동기화 22 지우기 | 슬롯, publication, 신호 테이블 `tablelink_signal_22` 가 지워졌다 |
| 같은 동기화를 23 으로 다시 만들어 시작 | 슬롯, publication, 신호 테이블 `tablelink_signal_23` 이 생겼다 |

## 7. Connect 가 원본에 붙는 주소와 비밀번호 (B-4b)

커넥터 설정의 주소는 설정 파일(`tablelink.source.*`)에서 읽었고, 비밀번호는 Connect 의 환경 변수(`${env:SOURCE_DB_PASSWORD}`)였다. 둘 다 동기화가 고른 원본 DB 의 것으로 바꿨다.

- database 모듈이 공개 값 `DatabaseAddress`(host, port, dbname, username, passwordReference)를 `DatabaseConnections.address(id)` 로 준다. 비밀번호는 담지 않는다.
- `passwordReference` 는 `${file:/secrets/db-3.properties:password}` 다. Connect 가 비밀 파일을 직접 읽는다. 파일 이름을 아는 곳은 `FileSecretStore` 하나다(`connectReference`).
- 유스케이스(`ControlSyncService`)가 주소를 받아 `ChangeCapture.start` 에 넘긴다.

동기화 23 을 지우고 24 로 다시 만들어 시작했다.

```
database.hostname = source-postgres
database.port     = 15432
database.dbname   = source
database.user     = tablelink
database.password = ${file:/secrets/db-3.properties:password}
```

커넥터는 `RUNNING` 이고, 원본 memo 를 고치니 `report.memo_report` 에 들어왔다. Connect 가 비밀 파일의 비밀번호로 원본에 붙은 것이다.

동기화 20, 21 의 커넥터는 바꾸기 전에 만들어 아직 `${env:SOURCE_DB_PASSWORD}` 다. 커넥터 설정은 시작할 때만 정해진다.

## 8. 설정 정리 (B-5)

제품 코드는 이제 `tablelink.source.*`, `tablelink.target.*` 를 읽지 않는다. 그런데 DB 보기(`/inspect`, 로컬 개발 도구)가 같은 값으로 원본·대상을 읽고 있었다. 이 도구는 "다른 모듈의 코드를 부르지 않는다" 가 규칙이다.

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **`tablelink.inspect.source.*`, `tablelink.inspect.target.*` 로 이름을 바꿔 도구 전용으로 남긴다** | 도구는 여전히 원본 하나, 대상 하나만 본다. report DB 는 보이지 않는다 |
| ㄴ | 도구도 등록된 DB 를 모두 보여 준다 | database 모듈을 불러야 해서 도구의 규칙이 깨진다 |

**ㄱ을 골랐다.** 이름만 보고 "개발 도구만 쓰는 설정" 인 것을 안다. 커넥터만 쓰던 `hostname`, `port`, `dbname` 은 지웠다.

| 원본을 고침 | 들어간 곳 |
|---|---|
| 동기화 21 (memo → 6) | `target.memo_copy` |
| 동기화 24 (memo → 7) | `report.memo_report` |
| 동기화 20 (product → 6) | `target.item` |

`/inspect`, `/syncs/new`, `/databases` 모두 200 이다.

