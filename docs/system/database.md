# DB 등록

> 시스템 설계. 운영자가 원본·대상 DB 의 접속 정보를 등록하고, 앱이 그 DB 의 테이블과 컬럼을 읽는다.
> 상태: D-1~D-5 끝 (2026-12-21). 대상 MySQL 은 아직 확인하지 않았다. 화면은 [등록된 DB 화면](../ui/database-screens.md).

## 단계

| 단계 | 무엇 | 층 · 포트 | 상태 |
|---|---|---|---|
| D-1 | `Database` 애그리거트: 역할, 종류, 주소, 사용자 | 도메인 | 끝 |
| D-2 | 연결 시험: 접속, `wal_level`, 복제 권한, 테이블 읽기 | 나가는 포트 + JDBC 어댑터 | 끝 (대상 MySQL 은 아직 못 봄) |
| D-3 | 등록 저장 (시험을 통과해야 등록) | 저장소 포트 + JPA, 비밀 저장소 포트 | 3a(비밀번호 둘 곳), 3b(테이블과 저장소), 3c(비밀 저장소, 등록 유스케이스), 3d(화면 등록 버튼) 끝 |
| D-4 | 테이블·컬럼 목록 읽기 (기본 키, 형식) | 공개 포트 `DatabaseCatalog` | 4a(실험), 4b(꺼내기, 비밀번호 읽기), 4c(목록 읽기), 4d(입구) 끝 |
| D-5 | 화면을 진짜로 바꾸고 미리 보기 지우기 | web | 끝 |

동기화가 등록된 DB 를 쓰게 하는 일(`application.yml` 의 고정 접속 값을 대신하기)은 다음 기능으로 미룬다.

## 1. 주소는 하나다 (D-1)

등록한 주소는 두 곳에서 쓴다.

```
운영자가 등록한 주소
   ├─① 앱이 직접 붙는다 (연결 시험, 테이블 목록, 신호 테이블)
   └─② 앱이 Connect 에 커넥터 설정으로 보낸다. Connect 가 그 주소로 붙는다
```

로컬에서는 앱이 PC 에서, Connect 가 컨테이너 안에서 돈다. 그래서 `localhost:15432` 는 ①에서만 닿는다. 컨테이너 안의 `localhost` 는 컨테이너 자신이기 때문이다. 지금 `application.yml` 에 원본 주소가 둘(`jdbc-url`, `hostname`) 있는 이유다.

| | 방법 | 얻는 것 | 감수하는 것 |
|---|---|---|---|
| ㄱ | 주소 둘 (앱용, Connect 용) | 네트워크가 갈려도 된다 | 같은 DB 를 두 번 넣는다. 로컬 사정이 도메인에 들어온다 |
| ㄴ | 주소 하나. Connect 로 보낼 때만 설정대로 이름을 바꾼다 | hosts 를 건드리지 않는다 | 등록한 이름과 Connect 가 받는 이름이 달라진다. 바꾸는 코드가 생긴다 |
| ㄷ | 주소 하나. 로컬은 `host.docker.internal:15432` 로 등록 | 도메인도 코드도 그대로 | PC 쪽 이름이 낡으면 깨진다 (아래) |
| **ㄹ** | **주소 하나. 로컬은 `source-postgres:15432`. PC hosts 에 `127.0.0.1 source-postgres`, 원본은 컨테이너 안에서도 15432 로 듣는다** | 앱과 Connect 가 정말 같은 이름을 쓴다. 코드와 설정에 바꾸기가 없다 | 로컬 PC 의 hosts 를 관리자 권한으로 한 번 고친다 |

운영에서는 DB 에 도메인(예: `db.example.com`)이 있고, 앱과 Connect 가 같은 이름으로 붙는다. 주소가 둘인 것은 로컬 구성 때문에 생긴 문제라 도메인에 넣지 않는다.

**ㄹ을 고른다.** hosts 한 줄은 "이 PC 에서만 쓰는 DNS" 다. 운영에서 진짜 DNS 가 할 일을 로컬에서 대신 적어 둔 것이라, 운영에 나갈 때 코드도 설정도 바뀌지 않는다. 이름이 같아도 포트가 다르면 소용없어서 원본의 안쪽 포트도 15432 로 맞췄다(compose `-p 15432`, `15432:15432`).

```
PC:        source-postgres → hosts 127.0.0.1 → PC 의 15432 → 원본
컨테이너:  source-postgres → compose 이름     → 원본 컨테이너의 15432
```

**고르기까지 (D-2d).** 처음에는 ㄷ을 골랐다. `host.docker.internal` 이 PC 의 hosts 파일에도 있어서 양쪽에서 통한다고 봤다. 실제로 PC 에서 붙어 보니 맞는 비밀번호로도 5초 뒤에 실패했다.

| 어디서 | `host.docker.internal` 을 누가 푸나 | 값 | 닿나 |
|---|---|---|---|
| 컨테이너 안 | Docker 내부 DNS | `192.168.65.254` | 닿는다 |
| PC | hosts 파일에 Docker Desktop 이 적어 둔 줄 | `10.201.195.78` (예전 네트워크 IP, 지금 PC 는 `192.168.31.223`) | 아무도 없어 5초 뒤 끊긴다 |

이 이름은 원래 "컨테이너에서 PC 로 나가는 이름"이고, PC 쪽 줄은 네트워크가 바뀌면 낡는다. 그다음 hosts 를 건드리기 싫어 ㄴ을 잠깐 골랐다가, hosts 줄이 로컬만의 DNS 이고 운영에는 아무것도 바꾸지 않는다는 것을 보고 ㄹ로 정했다. ㄹ은 IP 가 늘 `127.0.0.1` 이라 네트워크가 바뀌어도 낡지 않는다.

**바꾸려면:** 앱과 Connect 가 정말 다른 네트워크에 놓이면(예: Connect 만 다른 클러스터) ㄱ로 바꾼다. `Database` 에 Connect 용 주소를 더하고, 커넥터 설정만 그 값을 쓴다.

## 2. 원본은 PostgreSQL 만 (D-1)

`Database` 생성자가 원본 + PostgreSQL 이 아닌 것을 막는다(`DatabaseTest`). Debezium 커넥터 설정이 DB 종류마다 달라서, 지금은 PostgreSQL 커넥터 하나만 만든다. 대상은 PostgreSQL, MySQL 을 받는다.

D-1 에 넣지 않은 것: 비밀번호(D-3 에서 둘 곳을 정한다), `id` 와 `restore`(저장할 때 생긴다), 버전(규칙이 없다), 컬럼마다 빈 값 검사(D-2 연결 시험에서 걸린다).

## 3. 시험이 실패하면 무엇이 오나 (D-2a 실험)

원본 DB 에 복제 권한도, 테이블 권한도 없는 사용자 `reader` 를 만들고(`CREATE ROLE reader LOGIN PASSWORD '1234' NOREPLICATION`), 그 사용자로 시험할 것을 하나씩 물었다. 로컬의 `tablelink` 는 Docker 이미지가 만든 슈퍼유저라 모든 시험을 통과해서 실패를 볼 수 없다.

| 묻는 것 | SQL | 결과 | 실패를 어떻게 아나 |
|---|---|---|---|
| `wal_level` | `SHOW wal_level` | `logical` | 값을 앱이 본다 |
| 복제 권한 | `pg_roles.rolreplication` | `f`, 오류 없음 | 값을 앱이 본다 |
| 테이블 목록 | `information_schema.tables` | **오류 없이 0줄** | 0줄을 앱이 판단해야 한다 |
| 테이블 직접 읽기 | `SELECT * FROM public.product` | `permission denied for table product` | 예외 |

**예상과 달랐던 것.** 사용자는 권한이 없으면 테이블 목록에서 권한 오류가 날 것이라고 예상했다. 실제로는 `information_schema` 가 권한이 있는 테이블만 보여 줘서 0줄이 나왔다. "테이블이 없음"과 "권한이 없어 안 보임"이 같은 모양이다.

**알게 된 것.** 네 시험 중 실패를 예외로 알려 주는 것은 접속뿐이다. 나머지는 값을 읽고 앱이 판단한다. 그래서 시험 결과는 예외 하나가 아니라 시험마다 통과·실패와 이유를 담아야 한다(D-2b). 틀린 비밀번호는 컨테이너 안 접속이 비밀번호를 묻지 않아(trust) 여기서 재현하지 않았다. D-2d 에서 앱으로 재현한다. `reader` 는 그때 다시 쓰려고 남겨 둔다.

## 4. 판단은 도메인, 어댑터는 사실만 (D-2b)

```
POST /api/databases/test  (web)
   │  접속 정보 + 비밀번호
   ▼
ProbeDatabaseService  (application, 들어오는 포트 ProbeDatabase)
   ├─ new Database(...)                       도메인: 원본 MySQL 막기
   ├─ DatabaseProbe.read(database, 비밀번호)    나가는 포트. JDBC 어댑터가 사실만 읽는다
   │     → DatabaseFacts(wal_level, 복제 권한, 읽을 수 있는 테이블 수)
   │     → 접속 실패면 CannotConnectException(이유)
   └─ database.judge(facts)                    도메인: 시험마다 통과·실패와 이유
         → ProbeResult
```

| | 어댑터가 판단 | **도메인이 판단** |
|---|---|---|
| 규칙 위치 | JDBC 코드 안 | `Database` 안 |
| 테스트 | DB 를 띄워야 한다 | JUnit 만으로 "대상은 `wal_level` 을 보지 않는다" 를 확인한다 |
| 작업 규칙 0.5 | 어긋난다 | 맞다 |

**도메인이 판단한다.** `wal_level` 이 `logical` 이어야 하는 것, 복제 권한, 테이블이 0개면 실패인 것은 업무 규칙이다. 어댑터는 값을 읽어 넘기기만 한다.

함께 정한 것:

- **읽을 수 있는 테이블이 0개면 실패다.** 실험(3장)에서 권한이 없으면 테이블 목록이 0줄로 나왔다. 동기화는 원본이든 대상이든 이미 있는 테이블을 고르므로 테이블이 없는 DB 는 쓸 데가 없다. 감수한 것: 막 만든 빈 대상 DB 는 테이블을 만든 뒤에야 등록된다.
- **비밀번호는 시험할 때 인자로 받고 버린다.** 둘 곳은 D-3 에서 정한다.
- **접속 실패만 예외다.** 실험에서 예외로 온 것이 접속뿐이었다. 서비스가 받아서 "접속 ✕, 나머지는 시험하지 못함"으로 바꾼다.
- **대상 MySQL 도 함께 한다.** 대상은 테이블 수만 읽고, 질의만 종류에 따라 나뉜다.

판단은 `Database.judge(DatabaseFacts)` 가 시험마다 한 줄(`ProbeCheck`)을 만들어 `ProbeResult` 로 돌려준다(D-2c-1). `DatabaseTest` 가 두 경우를 본다. 하나는 D-2a 의 `reader`(복제 권한과 테이블이 실패)이고, 하나는 대상이 `wal_level` 을 보지 않는 것이다.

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

## 6. 입구와 재현 (D-2d)

`POST /api/databases/test` 가 `ProbeDatabase` 를 부르고 `{passed, checks}` 를 돌려준다. 시험이 실패해도 200 이다. 시험은 끝났고 결과가 실패일 뿐이다. 원본 MySQL 처럼 규칙에 걸리면 400 이다. 붙은 뒤 질의가 깨지는 고장은 500 그대로 둔다.

원본 `localhost:15432` 로 재현했다(ㄹ로 정하기 전이라 `localhost` 를 썼다).

| 경우 | 결과 | 걸린 때 |
|---|---|---|
| `tablelink`, 맞는 비밀번호 | 네 줄 모두 통과 | 0.02초 |
| `tablelink`, 틀린 비밀번호 | 접속 실패 `password authentication failed for user "tablelink"` | 0.02초 |
| `reader` | 복제 권한 실패, 테이블 실패 (D-2a 와 같다) | 0.02초 |
| 없는 포트 15999 | 접속 실패 "연결이 거부되었습니다" | 0.02초 (바로) |
| 닿지 않는 IP | 접속 실패 | 5.0초 (`connectTimeout` 이 끊는다) |
| 원본 MySQL | 400 "원본은 지금 PostgreSQL 만 등록할 수 있다" | |

ㄹ로 바꾼 뒤 `source-postgres:15432` 로 같은 시험을 다시 했다. 맞는 비밀번호는 네 줄 모두 통과(0.05초), 틀린 비밀번호와 `reader` 는 위와 같았다. 같은 이름이 컨테이너 안(Connect)에서는 `192.168.80.2` 로 풀리고, 그 주소로 고친 커넥터 15 가 원본 변경을 대상까지 옮기는 것도 확인했다.

- **"거부"와 "답 없음"은 다르다.** 없는 포트는 상대 PC 가 바로 거부해서 즉시 실패하고, 없는 주소는 거부해 줄 상대도 없어 5초를 기다린다. 5초 제한이 없으면 드라이버 기본값만큼 화면이 멈춘다.
- **대상 MySQL 은 아직 보지 않았다.** `target-mysql` 컨테이너가 꺼져 있었다. 인증 방식(`caching_sha2_password`) 때문에 옵션이 더 필요한지는 짐작으로 남긴다.

## 7. 비밀번호는 비밀 저장소에, 설정에는 이름만 (D-3a)

비밀번호는 앱만 쓰지 않는다. 앱은 연결 시험과 테이블 목록에, Connect 는 커넥터가 원본에 붙을 때 쓴다. 지금 원본 하나는 Connect 환경 변수(`${env:SOURCE_DB_PASSWORD}`)로 넘기지만, 화면에서 새로 등록한 DB 의 비밀번호는 환경 변수에 없다. 가장 쉬운 길은 커넥터 설정에 값을 그대로 넣는 것이라, 그때 어디에 남는지 먼저 봤다.

**실험 1. 커넥터 설정에 값을 넣으면** (커넥터 15 에 잠깐 넣었다가 되돌렸다)

| 단계 | `database.password` |
|---|---|
| 처음 | `${env:SOURCE_DB_PASSWORD}` |
| 값을 넣어 보낸 뒤 `GET /connectors/{이름}/config` | `1234` 그대로 (사용자 예상과 같다) |
| 되돌린 뒤 | `${env:SOURCE_DB_PASSWORD}` |
| 설정 토픽 `tablelink_connect_configs` | 되돌린 뒤에도 `1234` 기록이 남는다 |

REST 를 읽을 수 있는 누구에게나 보이고, 지워도 Kafka 토픽에 기록으로 남는다.

| | 방법 | 얻는 것 | 감수하는 것 |
|---|---|---|---|
| ㄱ | 앱 DB 에 암호화해 두고, 커넥터에는 값을 넣는다 | 가장 단순하다 | 실험 1 대로 REST 와 토픽에 남는다 |
| **ㄴ** | **비밀 저장소에 두고, 앱 DB 와 커넥터에는 이름만 둔다** | 설정과 토픽에 이름만 남는다. `${env:…}` 와 같은 원리다 | 나가는 포트 `SecretStore` 와 어댑터가 생긴다. Connect 에 config provider 를 더한다 |
| ㄷ | 환경 변수에만 두고 운영자가 직접 넣는다 | 코드가 거의 없다 | 등록할 때마다 앱과 Connect 를 다시 켠다. 화면 등록의 뜻이 줄어든다 |

**ㄴ을 고른다.** Connect 에서 비밀번호를 다루는 일반적인 방법이 "설정에는 이름, 값은 config provider 가 꺼낸다" 이다. 사용자가 본 제품이 비밀번호를 어떻게 다뤘는지는 알 방법이 없었다. 근거는 실험 1 이다.

```
운영자가 [등록] → 앱 DB 에 DB 저장 (비밀번호 컬럼 없음)
              → SecretStore 에 비밀번호 (로컬: secrets/db-{id}.properties)
동기화 시작   → 커넥터 설정 database.password = ${file:/secrets/db-{id}.properties:password}
Connect 시작  → FileConfigProvider 가 파일에서 값을 꺼내 붙는다
```

| | 로컬 | 운영 (예) |
|---|---|---|
| 앱이 쓰는 곳 (`SecretStore` 어댑터) | 파일. PC 의 `infrastructure/docker-compose/secrets/`, Connect 에는 `/secrets` 로 읽기 전용 연결 | Vault, AWS Secrets Manager |
| 커넥터에 적는 이름 | `${file:…}` | `${vault:…}` 등 |
| Connect 가 꺼내는 것 | `FileConfigProvider` (Kafka 에 기본으로 들어 있다) | 저장소용 config provider 플러그인 |

**실험 2. 파일에서 정말 꺼내나** (compose 에 `CONNECT_CONFIG_PROVIDERS: env,file` 과 `./secrets:/secrets:ro` 를 더하고, 커넥터 15 를 잠깐 파일로 바꿨다가 되돌렸다)

| 확인 | 결과 |
|---|---|
| REST 와 설정 토픽 | `${file:/secrets/db-experiment.properties:password}` 이름만 |
| 원본 변경이 대상까지 오나 | 온다 (가격 201 → 203) |
| 파일에 틀린 값을 넣고 커넥터를 다시 켜면 | 작업이 `FAILED` (`Couldn't obtain encoding for database source`) |
| 맞는 값으로 고치고 다시 켜면 | `RUNNING` |

- **Connect 는 커넥터를 켤 때 파일을 읽는다.** 비밀번호를 바꾸면 파일을 고치고 커넥터를 다시 켜야 한다. D-3 에서 비밀번호 바꾸기를 만들면 이 순서를 유스케이스에 넣는다.
- **틀린 비밀번호의 오류 문구가 엉뚱하다.** Debezium 은 인증 실패를 "encoding 을 얻지 못했다" 로 보인다. 연결 시험(D-2)을 등록 전에 하는 까닭이 하나 더 생겼다.
- 감수한 것: 로컬 파일은 디스크에 평문으로 있다. git 에서 빼고(`.gitignore`), 운영에서는 파일 어댑터를 쓰지 않는다.
- 감수한 것: 파일은 한 PC 안에서만 보인다. 앱 인스턴스나 Connect 워커가 여러 대면 공유 디스크(NFS, EFS)나 Kubernetes Secret 을 모두에 마운트하거나, 네트워크로 묻는 비밀 저장소(Vault 등)를 써야 한다. 로컬은 앱 하나, Connect 하나라 파일로 둔다. 로컬에 Vault 를 띄우는 것은 Connect 플러그인까지 넣어야 해서 하지 않는다(2026-12-21).

## 8. 테이블과 저장소 (D-3b)

앱 DB 에 `registered_database` 테이블을 만든다(Flyway V7). 컬럼은 `Database` 와 같고 비밀번호 컬럼은 없다. 비밀 저장소의 이름은 `db-{id}` 로 id 에서 바로 나와서 컬럼이 필요 없다. 나가는 포트 `DatabaseRepository` 에는 지금 쓰는 `save` 만 두고, 목록과 하나 찾기는 쓰는 단계(D-4, D-5)에서 더한다. 이름 중복은 아직 막지 않는다. 저장은 D-3d 에서 화면으로 등록하며 확인한다.

## 9. 비밀 저장소 포트와 파일 어댑터 (D-3c-1)

나가는 포트 `SecretStore` 에는 지금 쓰는 `putPassword(databaseId, password)` 만 둔다. 로컬 어댑터 `secret/FileSecretStore` 가 `tablelink.secrets.dir`(= `infrastructure/docker-compose/secrets`) 에 `db-{id}.properties` 를 쓴다. 키는 바뀌지 않는 id 다. 이름은 바뀌고 한글도 들어간다.

- **`Properties.store` 로 쓴다.** `"password=" + 값` 으로 쓰면 비밀번호의 `\` `#` `=` `:` 를 Connect 가 다르게 읽는다. 연결 시험은 통과하고 커넥터만 실패하는 일이 생긴다. `FileSecretStoreTest` 가 `p=a:ss#1\` 를 Connect 와 같은 `Properties.load` 로 읽어 같은 값이 나오는지 본다.
- 어댑터 패키지를 `persistence` 와 나눴다. 운영에서 Vault 로 바꿀 때 이 패키지만 바꾼다.

## 10. 등록 유스케이스: 시험 → 저장 → 비밀번호 (D-3c-2)

`RegisterDatabase` 가 `POST /api/databases` 로 들어온다. 순서는 이렇다.

```
① 연결 시험 (들어오는 포트 ProbeDatabase 를 그대로 부른다). 하나라도 실패하면 400, 저장하지 않는다
② DB 저장 → id 가 생긴다 (비밀번호 파일 이름에 id 가 들어가서 저장이 먼저다)
③ 비밀번호를 비밀 저장소에 쓴다 (db-{id})
```

**③이 실패하면 ②는 어떻게 되나.** 실험용으로 `secrets/` 안에 다음 id 이름의 **폴더**(`db-1.properties`)를 만들어 파일 쓰기를 일부러 실패시켰다.

| | 사용자 예상 | 결과 |
|---|---|---|
| `@Transactional` 없음 | 남는다 | **남는다.** 500, 앱 DB 에 id 1 줄, 비밀번호 파일 없음. 비밀번호 없는 DB 가 등록된다 |
| `@Transactional` 있음 | 처음엔 "남는다", 설명을 듣고 "사라진다" | **사라진다.** 500, id 2 줄 없음. ③의 예외로 ②의 저장까지 되돌린다 |

- **`@Transactional` 을 붙인다.** 비밀번호 없는 DB 는 목록에는 보이지만 테이블 목록 읽기와 동기화 시작에서 실패해, 운영자가 원인을 알기 어렵다.
- **id 번호는 되돌리지 않는다.** 되돌린 id 2 는 다시 쓰이지 않고 다음 정상 등록이 id 3 이었다. 번호가 빌 뿐이다.
- **감수한 것:** 파일 쓰기는 트랜잭션 밖이라, 파일은 썼는데 그 뒤 DB 커밋이 실패하면 파일만 남는다. 다시 쓰이지 않는 id 의 파일이라 아무도 읽지 않는다.
- 정상 등록(id 3)에서 PC 의 `secrets/db-3.properties` 와 Connect 안의 `/secrets/db-3.properties` 가 함께 보였다. 틀린 비밀번호로 등록하면 400 `연결 시험을 통과하지 못했다: CONNECT` 이고 아무것도 남지 않는다.
- `RegisterDatabaseServiceTest` 는 "시험에 실패하면 저장도 비밀번호 쓰기도 하지 않는다" 만 본다. 가짜 포트는 람다가 아니라 클래스로 둔다(사용자가 고름, 무엇을 구현하는지 보여서).

## 11. 원본에서 테이블·컬럼·기본 키를 읽으면 (D-4a 실험)

동기화를 만들 때 테이블 이름을 손으로 치지 않고 등록된 DB 의 목록에서 고르게 하려고, 원본 `source` 에서 `information_schema` 로 테이블, 기본 키, 컬럼을 읽어 봤다. 사용자는 "신호 테이블 같은 것도 나올 것" 이라고 예상했다.

| 묻는 것 | 결과 |
|---|---|
| 테이블 목록 (`tables`, 시스템 스키마 제외) | `memo`, `product`, `tablelink_signal_15` |
| 기본 키 (`table_constraints` + `key_column_usage`) | 셋 다 `id`. 그런데 스키마를 거르지 않아 시스템 테이블(`pg_aggregate` 등) 80여 개가 섞여 나왔다 |
| `product` 의 컬럼 (`columns`) | `id bigint NO`, `name character varying NO`, `price integer NO` |

- `memo` 는 Debezium 따라 하기 publication 실험에서 만든 테이블이다. 운영자에게는 이것도 업무 테이블이다.
- **신호 테이블이 나왔다** (예상대로). 그리고 신호 테이블에도 기본 키가 있어서 "기본 키가 있는 테이블만" 으로는 걸러지지 않는다.
- **기본 키 질의도 스키마를 걸러야 한다.** 테이블 목록만 거르면 기본 키 쪽에 시스템 테이블이 섞인다. 어댑터에서 두 질의 모두 같은 조건을 쓴다.

**신호 테이블은 `sync` 가 뺀다.**

| | 방법 | 얻는 것 | 감수하는 것 |
|---|---|---|---|
| ㄱ | `database` 가 `tablelink_signal_` 로 시작하는 테이블을 뺀다 | 목록이 처음부터 깨끗하다 | `database` 가 `sync` 의 이름 규칙을 안다. 아무도 모르는 모듈이라는 경계(모듈 지도)가 깨진다 |
| **ㄴ** | **`database` 는 있는 그대로 돌려주고, 신호 테이블을 만든 `sync` 가 테이블 고르기에서 자기 테이블을 뺀다** | 이름 규칙을 만든 모듈이 그 규칙을 안다 | API 목록(`GET /api/databases/{id}/tables`)에는 신호 테이블이 보인다 |

`database` 는 "DB 에 무엇이 있나" 를 정직하게 읽는 지원 모듈이고, 신호 테이블은 `sync` 의 사정이다. 이름 규칙이 바뀌어도 `sync` 만 고친다.

## 12. 저장된 DB 꺼내기와 비밀번호 읽기 (D-4b)

테이블을 읽으려면 등록된 DB 의 주소와 비밀번호가 있어야 한다. `DatabaseRepository.findById` 와 `SecretStore.password` 를 더했다.

- **비밀번호 파일이 없으면 예외다** (`IllegalStateException` "비밀번호를 찾을 수 없다: db-3. DB 를 다시 등록한다"). 빈 값으로 붙어 보게 두면 결국 "비밀번호가 틀렸다" 로 보여 진짜 원인(파일이 없음)을 가린다. Debezium 이 인증 실패를 엉뚱한 문구로 보였던 것(7장)과 같은 문제다. `FileSecretStoreTest` 가 이것을 본다.
- `findById` 는 `Optional` 이다. 없을 때 무엇을 할지는 유스케이스(D-4c)가 정한다.

## 13. 테이블·컬럼 목록 읽기 (D-4c)

`DatabaseCatalog.tables(databaseId)` 는 등록된 DB 를 꺼내고, 비밀번호를 읽고, 붙어서 질의 두 개를 날린다.

| 질의 | 무엇을 묻나 | 원본에서 온 것 |
|---|---|---|
| ① 컬럼 | `information_schema.columns` + `tables`, 진짜 테이블(`BASE TABLE`)만, 시스템 스키마 제외 | 줄 8개. 컬럼 하나가 한 줄이다 (`public, product, id, bigint, NO` …) |
| ② 기본 키 | `table_constraints` 의 `PRIMARY KEY` + `key_column_usage`, 시스템 스키마 제외 | 줄 3개 (`memo.id`, `product.id`, `tablelink_signal_15.id`) |

자바에서 `"schema.table"` 을 열쇠로 컬럼과 기본 키를 모아 `TableInfo(schema, name, columns, primaryKey)` 로 합친다. `is_nullable` 의 `YES` 는 `true` 다. 기본 키 줄이 없는 테이블은 `primaryKey` 가 비어 있다.

- **질의를 둘로 나눈다.** 컬럼과 기본 키가 `information_schema` 의 다른 곳에 있고, 기본 키가 없는 테이블도 목록에 나와야 한다(불변식 1 을 sync 가 보여 주려면). 하나로 합치면 LEFT JOIN 과 묶기가 복잡해진다.
- **MySQL 은 스키마 조건만 다르다.** `table_schema = 등록한 DB 이름`. MySQL 은 DB 하나가 스키마 하나다.
- **공개 타입(`DatabaseCatalog`, `TableInfo`, `ColumnInfo`)은 모듈 맨 위 패키지에 둔다.** 다른 모듈은 여기만 본다. `ModularityTests` 가 통과했다.
- 붙는 주소(5초 제한 포함)는 연결 시험과 같은 `JdbcDatabaseProbe.url` 을 쓴다. 두 곳에서 어긋나지 않게 한다.

## 14. 입구와 재현 (D-4d)

`GET /api/databases/{id}/tables` 가 `DatabaseCatalog.tables` 를 부른다. 화면은 아직 없다. 이 목록을 보여 주는 테이블 고르기는 동기화 만들기 화면(sync)의 일이고, 신호 테이블도 거기서 뺀다.

| 경우 | 바꾸기 전 | 바꾼 뒤 |
|---|---|---|
| id 3 | 200. `memo`, `product`, `tablelink_signal_15` 와 컬럼, 기본 키 (13장에서 손으로 따라간 것과 같다) | 같다 |
| 없는 id 99 | 400 "등록된 DB 가 없다: 99" | 같다 |
| `db-3.properties` 를 잠깐 치움 | **500** "Internal Server Error". 이유는 로그에만 남는다 | **409** "비밀번호를 찾을 수 없다: db-3. DB 를 다시 등록한다" |

D-4b 에서 "진짜 원인을 보여 주자" 고 예외로 정했는데, 웹에서 500 으로 나가 원인이 가려졌다.

| | 방법 | 감수하는 것 |
|---|---|---|
| **ㄱ** | **비밀번호 없음만 `SecretNotFoundException` 으로 나누고 그것만 409** | 예외 클래스가 하나 생긴다 |
| ㄴ | `IllegalStateException` 전체를 409 | 붙은 뒤 질의가 깨지는 고장까지 409 가 된다. "고장은 500" (6장) 과 어긋난다 |

**ㄱ을 고른다.** "운영자가 다시 등록해서 고칠 수 있는 일" 과 "앱이 고장 난 일" 을 응답 번호로 나눈다. D-4b 에서 "필요해지면 나눈다" 고 미뤄 둔 때가 이때였다.

## 15. 목록 화면 (D-5)

`/databases` 가 `FindDatabases.findAll()` → `DatabaseRepository.findAll()`(id 순) 으로 앱 DB `registered_database` 를 읽어 그린다. 미리 보기 `/preview/databases` 와 샘플 데이터를 지웠다. 연결 상태와 쓰는 동기화 수는 뺐다. 이유는 [화면 설계](../ui/database-screens.md) 1장에 있다.
