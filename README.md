# tablelink

원본 DB의 테이블을 골라, 대상 테이블의 컬럼에 화면에서 짝지어 두면, 원본이 바뀔 때마다 계속 따라가게 하는 **DB 동기화 제품**이다. AWS DMS의 "한 번 옮긴 뒤 CDC로 계속 따라가기"를, 운영자가 화면에서 컬럼 매핑까지 정하는 제품으로 만든다.

- 변경 잡기: Debezium(Kafka Connect)
- 앱: Spring Boot 4.2 모듈러 모놀리식(Spring Modulith 2.2), Gradle, Java 21

앞 프로젝트 [transfersystem](https://github.com/brunosong/transfersystem)(커리큘럼 배포, MSA)에서 갈라져 나왔다.

## 한눈에

```mermaid
flowchart LR
    OP["운영자"] -->|"화면 /syncs<br/>API /api/syncs"| SYNC

    subgraph APP["tablelink 앱 (Spring Modulith)"]
        SYNC["sync<br/>동기화 정의·시작·멈춤·지우기"]
        APPLY["apply<br/>컬럼 매핑대로 반영"]
        OPER["operation<br/>거절된 변경 남기기"]
        SYNC -.->|"컬럼 매핑 읽기"| APPLY
        APPLY -.->|"거절 이벤트"| OPER
    end

    SYNC -->|"커넥터 만들기·멈추기·지우기<br/>tablelink_sync_{id}"| CONNECT
    SYNC -->|"시작할 때 신호 테이블 만들기<br/>지울 때 슬롯·publication·신호 테이블 정리"| SRC

    SRC[("원본 DB<br/>Postgres product")] -->|"WAL 을 복제 슬롯으로 읽음"| CONNECT["Kafka Connect<br/>+ Debezium"]
    CONNECT -->|"변경 메시지 r·c·u·d"| KAFKA[["Kafka<br/>tablelink_sync_{id}.public.product"]]
    KAFKA -->|"컨슈머 그룹 tablelink-apply"| APPLY
    APPLY -->|"upsert·delete"| TGT[("대상 DB<br/>Postgres item")]
    OPER --> APPDB[("앱 DB<br/>sync, rejected_change")]
    SYNC --> APPDB
```

위쪽 줄은 운영자가 동기화를 정하고 켜고 끄는 길이고, 아래쪽 줄은 원본의 변경이 대상까지 흐르는 길이다. 앱은 원본 DB 를 직접 읽지 않는다. 변경은 Debezium 이 잡아 Kafka 로 보내고, 앱은 Kafka 에서 받아 대상에 쓴다.

## 문서

- [동기화 도메인](docs/domain/sync-model.md): 핵심·지원·일반 하위 도메인, 생애, 불변식
- [모듈 지도](docs/system/module-map.md): 모듈 다섯과 부르는 방향
- [반영](docs/system/apply.md): Kafka의 변경을 컬럼 매핑대로 대상 테이블에 쓰기, tombstone, 두 번 받기 실험
- [시작·멈춤·지우기](docs/system/sync-lifecycle.md): 앱이 커넥터를 만들고 멈추고 지우기, 슬롯이 남는 실험
- [커넥터가 멈춘 것 알아채기](docs/system/capture-failure.md): 커넥터·task 상태를 10초마다 묻고 멈췄으면 `FAILED`, 비밀번호·Kafka 끄기 실험, 앱 여러 대일 때 ShedLock
- [다시 넣기](docs/system/retry.md): 받은 메시지를 다시 보내면 옛 값으로 덮는 실험, 원본의 지금 값을 Debezium 신호로 다시 읽기
- [DB 등록](docs/system/database.md): 원본·대상 DB 등록, 앱과 Connect 가 같은 주소 하나로 붙기
- [Debezium 따라 하기](docs/system/debezium-walkthrough.md): WAL, 복제 슬롯, publication, 커넥터, 메시지 모양을 한 단계씩
- [동기화 화면](docs/ui/sync-screens.md): 목록과 만들기, 상태마다 되는 버튼, 컬럼 매핑에서 기본 키 고르기
- [등록된 DB 화면](docs/ui/database-screens.md): DB 목록과 등록, 원본은 wal_level·복제 권한까지 연결 시험 (미리 보기)
- [운영자 화면](docs/ui/operator-screens.md): tablelink 를 쓰는 사람의 목록과 등록, 로그인. 운영자가 0명이면 첫 운영자 등록부터
- [운영 화면](docs/ui/operation-screens.md): 동기화 하나(컬럼 매핑, 커넥터·슬롯, 밀린 변경, 최근 거절, 진짜. 지연은 아직), 거절된 변경 (목록·하나 보기·다시 넣기·처리 상태는 진짜, 버리기는 미리 보기)
- [용어집](docs/domain/glossary.md)
- [ADR 0001](docs/adr/0001-modular-monolith-debezium.md): 앱 하나에 모듈로 나누고, 원본 변경은 Kafka Connect 위의 Debezium으로 잡는다
- [ADR 0002](docs/adr/0002-hexagonal-inside-modules.md): 모듈 안도 헥사고날로 나누고, 그 경계를 테스트가 지킨다
- [ADR 0003](docs/adr/0003-name-per-sync.md): 동기화마다 이름을 따로 주고, apply 는 토픽 이름으로 동기화를 찾는다
- [ROADMAP](docs/ROADMAP.md)

## 로컬에서 돌려 보기

지금은 원본 Postgres 테이블 하나(`product`)를 대상 Postgres 테이블(`item`)로 따라가게 하는 데까지다. 동기화를 만들고 시작하면 앱이 커넥터를 만들고, 원본의 변경을 저장된 컬럼 매핑대로 대상에 반영한다. 멈춤·다시 시작·지우기도 된다.

```mermaid
flowchart TD
    A["1. 컨테이너 켜기<br/>docker compose up -d"] --> B["2. 비밀번호 파일<br/>application-local-secret.yml"]
    B --> C["3. 앱 켜기<br/>./gradlew bootRun (8085)"]
    C --> D["4. 동기화 만들기<br/>화면 /syncs/new 또는 http/sync.http"]
    D --> E["5. 시작<br/>앱이 커넥터를 만든다. 초기 복사부터"]
    E --> F["6. 원본 product 를 바꾼다"]
    F --> G["7. 대상 item 에서 본다"]
    A -.->|"Debezium 만 따로 볼 때"| H["손으로 커넥터 만들기<br/>source-connector.json"]
```

앱을 쓸 때는 손으로 커넥터를 만들지 않는다(점선은 [Debezium 따라 하기](docs/system/debezium-walkthrough.md)용). 손으로 만든 커넥터는 토픽 `tablelink.public.product` 에 쓰고, 앱은 이 토픽을 듣지 않는다. 앱이 만드는 커넥터는 동기화마다 이름이 따로다([ADR 0003](docs/adr/0003-name-per-sync.md)).

```bash
cd infrastructure/docker-compose
cp .env.example .env          # DB 비밀번호 넷을 정한다. .env 는 커밋하지 않는다
docker compose up -d          # 원본 Postgres(15432), 앱 DB(25432), 대상 Postgres(35432)·MySQL(23306), Kafka(29092), Kafka Connect + Debezium(8083)

# 커넥터를 손으로 만들어 본다 (Debezium 따라 하기용). 앱을 쓸 때는 앱이 동기화마다 만든다(아래)
curl -X POST -H "Content-Type: application/json" \
  --data @source-connector.json localhost:8083/connectors

# 원본을 바꾸고
docker exec tablelink-source-postgres psql -U tablelink -d source -p 15432 \
  -c "INSERT INTO product VALUES (3,'지우개',300); UPDATE product SET price=1800 WHERE id=2; DELETE FROM product WHERE id=1;"

# Kafka 토픽 tablelink.public.product 에서 본다
docker exec tablelink-kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server kafka:9092 --topic tablelink.public.product --from-beginning
```

돌려 보고 안 것 (2026-12-02):

| 원본에서 | Kafka에 온 것 (`op`) | 비고 |
|---|---|---|
| 커넥터를 만들 때 이미 있던 행 | `r` 하나씩 | 초기 복사. 첫 행에 `snapshot=first`, 마지막 행에 `snapshot=last` 가 붙는다 |
| 추가 | `c` | `after` 에 행 전체 |
| 수정 | `u` | `after` 에 행 전체. `before` 는 비어 있다(원본 테이블이 `REPLICA IDENTITY DEFAULT` 라서) |
| 삭제 | `d` 다음에 값이 빈 메시지 하나 | `d` 의 `before` 에는 기본 키만 있다. 빈 메시지(tombstone)는 Kafka 압축용이다 |

반영은 `after`(넣기·고치기)와 기본 키(지우기)만 있으면 된다. 그래서 원본 테이블의 설정을 바꾸지 않아도 된다.

### 앱

```bash
cp src/main/resources/application-local-secret.yml.example src/main/resources/application-local-secret.yml
# APP_DB_PASSWORD, TARGET_POSTGRES_PASSWORD, SOURCE_DB_PASSWORD 를 .env 의 값과 맞춘다. 이 파일은 커밋하지 않는다

# 한 번만: PC hosts 에 원본 이름을 넣는다 (관리자 PowerShell). 앱과 Connect 가 같은 주소 source-postgres:15432 로 붙는다
# Add-Content -Path C:\Windows\System32\drivers\etc\hosts -Value "127.0.0.1 source-postgres"
# 등록한 DB 의 비밀번호는 infrastructure/docker-compose/secrets/ 에 파일로 둔다. Connect 가 /secrets 로 읽는다. 커밋하지 않는다

./gradlew test       # 모듈 경계 검사 (DB, Kafka 없이 돈다)
./gradlew bootRun    # 8085. compose 의 컨테이너가 모두 떠 있어야 한다 (지우기는 원본 DB 에도 붙는다)
```

모듈은 `com.brunosong.tablelink` 아래 패키지 다섯(`database`, `sync`, `apply`, `operation`, `operator`)이다. `database` 는 연결 시험과 등록까지 있다([DB 등록](docs/system/database.md)). 누가 누구를 부를 수 있는지는 [모듈 지도](docs/system/module-map.md)를 따른다. 모듈 안은 `domain`, `application`(`port/in`, `port/out`, `service`), 어댑터(`web`, `persistence`, `connect`, `kafka`, `jdbc` 등)로 나눈다([ADR 0002](docs/adr/0002-hexagonal-inside-modules.md)). `preview` 는 서버가 없는 화면을 샘플 데이터로 그리는 임시 패키지다.

앱을 켜면 `apply` 모듈이 동기화 토픽(`tablelink_sync_{id}.스키마.테이블`)을 모두 컨슈머 그룹 `tablelink-apply` 로 읽고, 토픽 이름의 id 로 동기화를 찾아 그 대상 테이블에 쓴다. 새 동기화의 토픽은 10초 안에 찾는다([ADR 0003](docs/adr/0003-name-per-sync.md)).

| 받은 메시지 | 대상 `item` 에 |
|---|---|
| `r`, `c`, `u` | `after` 를 컬럼 매핑대로 바꿔 upsert (예: `id → item_id`, `name → title`, `price → price_won`) |
| `d` | 메시지 키를 대상 키 컬럼 이름으로 바꿔 지운다. 없어도 성공 |
| 값이 `null`(tombstone) | 건너뛴다 |

동기화 만들기: 화면 http://localhost:8085/syncs/new 에서 원본·대상 테이블과 컬럼 매핑을 고르고 "만들기" 를 누른다. API 는 [`http/sync.http`](http/sync.http)(`POST /api/syncs`)다. 원본·대상 DB id, 테이블(`스키마.이름`), 컬럼 매핑을 받는다. 서버가 두 DB 의 테이블을 다시 읽어 기본 키를 정하고 검사한 뒤 앱 DB(`sync`, `sync_column_mapping`)에 `DRAFT`로 남긴다. 기본 키가 없거나 두 컬럼 이상이거나, 원본 기본 키가 대상 기본 키로 가지 않거나, 매핑의 컬럼이 테이블에 없거나, 대상의 NOT NULL 컬럼을 받는 매핑이 없거나, 대상 테이블에 이미 동기화가 있으면 400이다. 테이블을 읽지 못하면(DB 꺼짐) 409다. 반영은 메시지마다 이 컬럼 매핑을 읽는다. 원본 테이블에 동기화가 없으면 그 변경은 거절된 변경으로 남는다.

시작·멈춤·지우기도 같은 파일에 있다. 손으로 만든 커넥터(`tablelink-product`)가 있으면 먼저 지운다. 같은 테이블을 둘이 잡으면 변경이 두 번 온다.

| 요청 | 상태 | 앱이 하는 일 |
|---|---|---|
| `POST /api/syncs/{id}/start` | `DRAFT` → `RUNNING` | 커넥터 `tablelink_sync_{id}` 를 만든다. 초기 복사부터 한다 |
| `POST /api/syncs/{id}/pause` | `RUNNING` → `PAUSED` | 커넥터를 멈춘다. 그동안의 변경은 원본 슬롯에 쌓인다 |
| `POST /api/syncs/{id}/resume` | `PAUSED` → `RUNNING` | 멈춘 자리부터 다시 읽는다 |
| `DELETE /api/syncs/{id}` | `DRAFT`, `PAUSED`, `FAILED` (따라가는 중만 막는다) | 커넥터, 슬롯, publication, 신호 테이블, 동기화를 지운다 |

할 수 없는 상태면 409다. 앱은 10초마다 Kafka Connect 에 `RUNNING` 인 동기화의 커넥터 상태를 묻는다. task 가 `FAILED` 면 바로, 커넥터가 `UNASSIGNED` 로 20초 이어지면 동기화를 `FAILED` 로 바꾸고 이유와 때를 `sync` 에 남긴다(Connect 가 대답하지 않으면 실패로 보지 않는다). 앱을 여러 대 띄워도 이 확인은 ShedLock 으로 한 차례에 한 대만 돈다(잠금은 앱 DB `shedlock` 테이블). `FAILED` 면 목록과 동기화 하나에 이유와 언제부터가 보인다. `FAILED` 에서 다시 시작하는 버튼은 아직이다([커넥터가 멈춘 것 알아채기](docs/system/capture-failure.md)). 화면 http://localhost:8085/syncs 에서도 만들기와 시작·멈춤·지우기를 버튼으로 한다([동기화 화면](docs/ui/sync-screens.md)). 거절된 변경은 http://localhost:8085/rejected-changes 에서 보고, `POST /api/rejected-changes/{id}/retry` 로 원본의 지금 값으로 다시 넣는다([다시 넣기](docs/system/retry.md)). 등록하려는 DB 는 `POST /api/databases/test` 로 연결 시험을 하고 `POST /api/databases` 로 등록한다. 등록한 DB 의 테이블·컬럼·기본 키는 `GET /api/databases/{id}/tables` 로 본다(로컬 원본은 `source-postgres:15432`, [DB 등록](docs/system/database.md)). 등록된 DB 는 http://localhost:8085/databases 에서 보고 등록한다. 운영자는 http://localhost:8085/operators 에서 보고 등록한다. 모든 화면은 로그인해야 열린다. 처음 켜서 운영자가 0명이면 첫 운영자 등록 화면으로 간다. API 는 운영자의 아이디와 비밀번호(Basic)로 부른다. 동기화 하나는 http://localhost:8085/syncs/{id} 에서 컬럼 매핑, 커넥터·슬롯, 밀린 변경, 이 동기화의 거절을 본다([운영 화면](docs/ui/operation-screens.md) 1장). 서버가 아직 없는 화면(버리기 제안, 누가 등록했나)은 http://localhost:8085/preview 에서 샘플 데이터로 본다. 서버를 만들면 `preview` 패키지를 지운다. 원본·대상·앱 DB 의 테이블, 복제 슬롯, 커넥터, 컨슈머 offset 은 http://localhost:8085/inspect (DB 보기, 로컬 개발 도구)에서 한 화면으로 본다. 자세한 것은 [시작·멈춤·지우기](docs/system/sync-lifecycle.md).

같은 메시지를 다시 받아도 결과가 같은지 보려면, 앱을 끄고 오프셋을 맨 앞으로 되돌린 뒤 다시 켠다. 앱이 켜져 있으면 Kafka가 되돌리기를 거절한다.

```bash
docker exec tablelink-kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092   --group tablelink-apply --topic tablelink_sync_20.public.product --reset-offsets --to-earliest --execute
```

해 본 결과 (2026-12-05): 메시지 15개를 두 번 다시 읽혀도 `item` 은 원본 `product` 와 같았다. 넣었다 지운 행은 `c` 다음 `d` 로 다시 지워져 남지 않았다.
