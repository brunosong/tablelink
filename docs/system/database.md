# DB 등록

> 시스템 설계. 운영자가 원본·대상 DB 의 접속 정보를 등록하고, 앱이 그 DB 의 표와 칸을 읽는다.
> 상태: D-1(도메인), D-2a(연결 시험 실험), D-2b(결과 모양), D-2c-1(판단), D-2c-2(포트·어댑터·유스케이스) 끝 (2026-12-20). 화면은 [등록된 DB 화면](../ui/database-screens.md)의 미리 보기만 있다.

## 단계

| 단계 | 무엇 | 층 · 포트 | 상태 |
|---|---|---|---|
| D-1 | `Database` 애그리거트: 역할, 종류, 주소, 사용자 | 도메인 | 끝 |
| D-2 | 연결 시험: 접속, `wal_level`, 복제 권한, 표 읽기 | 나가는 포트 + JDBC 어댑터 | 2a~2c 끝, 2d 남음 |
| D-3 | 등록 저장 (시험을 통과해야 등록) | 저장소 포트 + JPA | |
| D-4 | 표·칸 목록 읽기 (기본 키, 형식) | 공개 포트 `DatabaseCatalog` | |
| D-5 | 화면을 진짜로 바꾸고 미리 보기 지우기 | web | |

동기화가 등록된 DB 를 쓰게 하는 일(`application.yml` 의 고정 접속 값을 대신하기)은 다음 기능으로 미룬다.

## 1. 주소는 하나다 (D-1)

등록한 주소는 두 곳에서 쓴다.

```
운영자가 등록한 주소
   ├─① 앱이 직접 붙는다 (연결 시험, 표 목록, 신호 표)
   └─② 앱이 Connect 에 커넥터 설정으로 보낸다. Connect 가 그 주소로 붙는다
```

로컬에서는 앱이 PC 에서, Connect 가 컨테이너 안에서 돈다. 그래서 `localhost:15432` 는 ①에서만 닿는다. 컨테이너 안의 `localhost` 는 컨테이너 자신이기 때문이다. 지금 `application.yml` 에 원본 주소가 둘(`jdbc-url`, `hostname`) 있는 이유다.

| | 방법 | 얻는 것 | 감수하는 것 |
|---|---|---|---|
| ㄱ | 주소 둘 (앱용, Connect 용) | 네트워크가 갈려도 된다 | 같은 DB 를 두 번 넣는다. 로컬 사정이 도메인에 들어온다 |
| ㄴ | 주소 하나 + 어댑터에서 `localhost` 바꿔치기 | 도메인이 깔끔하다 | 로컬용 꼼수가 코드에 숨는다 |
| **ㄷ** | **주소 하나. 로컬은 둘 다 닿는 `host.docker.internal:15432` 로 등록** | 도메인도 코드도 그대로 | 로컬 실행 방법에 "이 이름으로 등록" 한 줄이 생긴다 |

**ㄷ을 고른다.** 운영에서는 DB 에 도메인(예: `db.example.com`)이 있고, 앱과 Connect 가 같은 이름으로 붙는다. 주소가 둘인 것은 로컬 구성 때문에 생긴 문제라 도메인에 넣지 않는다. `host.docker.internal` 은 Docker Desktop 이 PC 의 hosts 파일과 컨테이너 양쪽에 넣어 주는 이름이라, 로컬에서 그 "진짜 도메인" 자리를 대신한다.

ㄱ의 실험(Connect 에 `localhost` 를 주면 실패하는지)은 하지 않았다. 컨테이너 안의 `localhost` 가 컨테이너 자신이라는 것으로 충분하다고 사용자와 정했다.

**바꾸려면:** 앱과 Connect 가 정말 다른 네트워크에 놓이면(예: Connect 만 다른 클러스터) ㄱ로 바꾼다. `Database` 에 Connect 용 주소를 더하고, 커넥터 설정만 그 값을 쓴다.

## 2. 원본은 PostgreSQL 만 (D-1)

`Database` 생성자가 원본 + PostgreSQL 이 아닌 것을 막는다(`DatabaseTest`). Debezium 커넥터 설정이 DB 종류마다 달라서, 지금은 PostgreSQL 커넥터 하나만 만든다. 대상은 PostgreSQL, MySQL 을 받는다.

D-1 에 넣지 않은 것: 비밀번호(D-3 에서 둘 곳을 정한다), `id` 와 `restore`(저장할 때 생긴다), 버전(규칙이 없다), 칸마다 빈 값 검사(D-2 연결 시험에서 걸린다).

## 3. 시험이 실패하면 무엇이 오나 (D-2a 실험)

원본 DB 에 복제 권한도, 표 권한도 없는 사용자 `reader` 를 만들고(`CREATE ROLE reader LOGIN PASSWORD '1234' NOREPLICATION`), 그 사용자로 시험할 것을 하나씩 물었다. 로컬의 `tablelink` 는 Docker 이미지가 만든 슈퍼유저라 모든 시험을 통과해서 실패를 볼 수 없다.

| 묻는 것 | SQL | 결과 | 실패를 어떻게 아나 |
|---|---|---|---|
| `wal_level` | `SHOW wal_level` | `logical` | 값을 앱이 본다 |
| 복제 권한 | `pg_roles.rolreplication` | `f`, 오류 없음 | 값을 앱이 본다 |
| 표 목록 | `information_schema.tables` | **오류 없이 0줄** | 0줄을 앱이 판단해야 한다 |
| 표 직접 읽기 | `SELECT * FROM public.product` | `permission denied for table product` | 예외 |

**예상과 달랐던 것.** 사용자는 권한이 없으면 표 목록에서 권한 오류가 날 것이라고 예상했다. 실제로는 `information_schema` 가 권한이 있는 표만 보여 줘서 0줄이 나왔다. "표가 없음"과 "권한이 없어 안 보임"이 같은 모양이다.

**알게 된 것.** 네 시험 중 실패를 예외로 알려 주는 것은 접속뿐이다. 나머지는 값을 읽고 앱이 판단한다. 그래서 시험 결과는 예외 하나가 아니라 시험마다 통과·실패와 이유를 담아야 한다(D-2b). 틀린 비밀번호는 컨테이너 안 접속이 비밀번호를 묻지 않아(trust) 여기서 재현하지 않았다. D-2d 에서 앱으로 재현한다. `reader` 는 그때 다시 쓰려고 남겨 둔다.

## 4. 판단은 도메인, 어댑터는 사실만 (D-2b)

```
POST /api/databases/test  (web)
   │  접속 정보 + 비밀번호
   ▼
ProbeDatabaseService  (application, 들어오는 포트 ProbeDatabase)
   ├─ new Database(...)                       도메인: 원본 MySQL 막기
   ├─ DatabaseProbe.read(database, 비밀번호)    나가는 포트. JDBC 어댑터가 사실만 읽는다
   │     → DatabaseFacts(wal_level, 복제 권한, 읽을 수 있는 표 수)
   │     → 접속 실패면 CannotConnectException(이유)
   └─ database.judge(facts)                    도메인: 시험마다 통과·실패와 이유
         → ProbeResult
```

| | 어댑터가 판단 | **도메인이 판단** |
|---|---|---|
| 규칙 위치 | JDBC 코드 안 | `Database` 안 |
| 테스트 | DB 를 띄워야 한다 | JUnit 만으로 "대상은 `wal_level` 을 보지 않는다" 를 확인한다 |
| 작업 규칙 0.5 | 어긋난다 | 맞다 |

**도메인이 판단한다.** `wal_level` 이 `logical` 이어야 하는 것, 복제 권한, 표가 0개면 실패인 것은 업무 규칙이다. 어댑터는 값을 읽어 넘기기만 한다.

함께 정한 것:

- **읽을 수 있는 표가 0개면 실패다.** 실험(3장)에서 권한이 없으면 표 목록이 0줄로 나왔다. 동기화는 원본이든 대상이든 이미 있는 표를 고르므로 표가 없는 DB 는 쓸 데가 없다. 감수한 것: 막 만든 빈 대상 DB 는 표를 만든 뒤에야 등록된다.
- **비밀번호는 시험할 때 인자로 받고 버린다.** 둘 곳은 D-3 에서 정한다.
- **접속 실패만 예외다.** 실험에서 예외로 온 것이 접속뿐이었다. 서비스가 받아서 "접속 ✕, 나머지는 시험하지 못함"으로 바꾼다.
- **대상 MySQL 도 함께 한다.** 대상은 표 수만 읽고, 질의만 종류에 따라 나뉜다.

판단은 `Database.judge(DatabaseFacts)` 가 시험마다 한 줄(`ProbeCheck`)을 만들어 `ProbeResult` 로 돌려준다(D-2c-1). `DatabaseTest` 가 두 경우를 본다. 하나는 D-2a 의 `reader`(복제 권한과 표가 실패)이고, 하나는 대상이 `wal_level` 을 보지 않는 것이다.

## 5. 포트와 어댑터 (D-2c-2)

| 층 | 타입 | 하는 일 |
|---|---|---|
| 들어오는 포트 | `ProbeDatabase` | 접속 정보와 비밀번호를 받아 `ProbeResult` 를 돌려준다 |
| 유스케이스 | `ProbeDatabaseService` | `Database` 를 만들고, 사실을 읽게 하고, 판단을 맡긴다. 접속 실패(`CannotConnectException`)는 접속 ✕ 한 줄로 바꾼다 |
| 나가는 포트 | `DatabaseProbe` | 사실(`DatabaseFacts`)만 읽는다 |
| 어댑터 | `jdbc/JdbcDatabaseProbe` | `DriverManager` 로 열고 닫는다. 붙을 때 난 오류만 `CannotConnectException`, 붙은 뒤 질의 오류는 고장(`IllegalStateException`) |

- **풀을 쓰지 않는다.** 시험은 가끔 한 번이고, 등록 전의 DB 라 풀을 둘 곳이 없다.
- **복제 권한은 `rolsuper OR rolreplication` 으로 본다.** 슈퍼유저는 REPLICATION 표시가 없어도 슬롯을 만들 수 있다.
- **접속은 5초에서 끊는다** (`connectTimeout`). 실제로 몇 초 걸리는지는 D-2d 에서 잰다.
- `ProbeDatabaseServiceTest` 는 "붙지 못하면 예외 대신 접속 한 줄"만 본다. 이것을 빠뜨리면 화면에 ✕ 대신 500 이 뜬다. 어댑터는 D-2d 에서 진짜 DB 로 확인한다.
