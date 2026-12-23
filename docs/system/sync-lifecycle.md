# 동기화 시작·멈춤·지우기

> 시스템 설계. 동기화의 생애([동기화 도메인](../domain/sync-model.md) 3장) 중 `DRAFT`, `RUNNING`, `PAUSED` 를 앱이 Debezium 커넥터와 함께 다루게 한 기록이다.
> 상태: 시작·멈춤·지우기 끝 (2026-12-11), 흐름 그림 더함 (2026-12-12). 용어는 [용어집](../domain/glossary.md)을 따른다.

## 한 줄로

**운영자가 앱에서 시작·멈춤·지우기를 누르면, 앱이 Kafka Connect에 Debezium 커넥터를 만들고, 멈추고, 지운다. 지울 때는 원본 DB의 슬롯과 publication까지 치운다.**

전에는 동기화를 앱 DB에 저장만 하고, 커넥터는 curl로 손으로 만들었다. 둘이 따로 놀아서 동기화를 지워도 커넥터는 계속 돌았고(거절이 쌓임), 흐르고 있어도 상태는 늘 `DRAFT` 였다.

## 1. 흐름

```mermaid
stateDiagram-v2
    [*] --> DRAFT: 만들기
    DRAFT --> RUNNING: 시작, 커넥터 만들기
    RUNNING --> PAUSED: 멈춤, Connect pause
    PAUSED --> RUNNING: 다시 시작, Connect resume
    DRAFT --> [*]: 지우기
    PAUSED --> [*]: 지우기, 커넥터와 슬롯까지
```

지금 코드에 있는 상태는 셋이다. 도메인 문서의 `SNAPSHOTTING`, `FAILED` 는 아직 없다(6장). `RUNNING` 에서 바로 지우는 화살표가 없는 것이 핵심이다. 먼저 멈춘다.

```
POST   /api/syncs/{id}/start    DRAFT   → RUNNING   원본에 신호 테이블을 만들고 커넥터를 만든다. Connect 가 슬롯·publication 을 만들고 초기 복사부터 한다
POST   /api/syncs/{id}/pause    RUNNING → PAUSED    커넥터를 멈춘다 (Connect pause)
POST   /api/syncs/{id}/resume   PAUSED  → RUNNING   멈춘 자리부터 다시 읽는다 (Connect resume)
DELETE /api/syncs/{id}          DRAFT 또는 PAUSED    커넥터 → 슬롯 → publication → 신호 테이블 → 앱 DB 의 동기화 순서로 지운다
```

지금 상태에서 할 수 없는 일(시작한 것을 또 시작, 흐르는 중에 지우기)은 409다. 화면은 같은 일을 폼 POST 로 한다(`/syncs/{id}/start`, `pause`, `resume`, `delete`). 화면 주소와 부딪혀 API 를 `/api` 아래로 옮겼다([동기화 화면](../ui/sync-screens.md)).

커넥터·슬롯·publication 이름은 동기화마다 하나로 같게 둔다(`tablelink_sync_{id}`). 다시 넣기용 신호 테이블은 `tablelink_signal_{id}` 다([다시 넣기](retry.md) 5장). `topic.prefix` 도 같은 이름이라 토픽은 `tablelink_sync_{id}.public.product` 다. 처음에는 모두 `tablelink` 였는데, 두 동기화를 함께 돌리니 커넥터 하나가 멈췄다([ADR 0003](../adr/0003-name-per-sync.md)).

## 2. 층

시작·멈춤·다시 시작은 모두 같은 모양으로 흐른다.

```mermaid
flowchart LR
    REQ["POST start, pause, resume<br/>SyncController 또는 SyncPageController"] --> FIND["ControlSyncService<br/>동기화 찾기"]
    FIND -->|"없음"| E400["400 없는 동기화다"]
    FIND --> RULE{"Sync.start, pause, resume<br/>지금 상태에서 되나"}
    RULE -->|"안 됨"| E409["409 IllegalStateException"]
    RULE -->|"됨"| OUT["ChangeCapture<br/>Connect 커넥터 만들기, pause, resume"]
    OUT --> SAVE["SyncRepository.save<br/>새 상태 저장"]
```

규칙(도메인)에 걸리면 바깥(Connect)은 부르지 않는다. 바깥이 실패하면 저장하지 않아 상태가 그대로다.

| 층 | 무엇 |
|---|---|
| domain `Sync` | `start`, `pause`, `resume` 은 정해진 상태에서만 바뀐다. `checkDeletable` 은 시작 전이거나 멈춘 것만. `wasStarted` 는 정리할 커넥터가 있는지 |
| port/in `ControlSync` | 시작, 멈춤, 다시 시작, 지우기. 넷 다 "찾기 → 규칙 → 바깥 → 저장" 같은 모양이라 한 포트에 둔다 |
| port/out `ChangeCapture` | 변경 잡기(CDC)를 시작·멈춤·다시 시작·정리하라. 유스케이스는 Debezium도 Kafka Connect도 모른다 |
| connect `KafkaConnectChangeCapture` | Kafka Connect REST, 원본 DB(JDBC)에 붙어 슬롯·publication 지우기 |

- **커넥터를 만드는 건 sync 모듈이다.** 모듈 지도에서 "동기화 정의 → 커넥터 만들기"로 정해 두었다.
- **원본 DB 비밀번호를 커넥터 설정에 넣지 않는다.** `${env:SOURCE_DB_PASSWORD}` 를 글자 그대로 보내고, Connect가 자기 환경 변수에서 바꿔 끼운다. → 2026-12-23 부터는 고른 원본 DB 의 비밀 파일을 가리키는 `${file:/secrets/db-{id}.properties:password}` 다([고른 DB 에 붙기](picked-db.md)).
- **슬롯을 지우려면 앱이 원본 DB에 직접 붙는다.** 지금까지는 Connect만 원본에 붙었다. 접속 정보는 `tablelink.source.jdbc-url`, 비밀번호는 커밋하지 않는 `application-local-secret.yml`. → 2026-12-23 부터는 동기화가 고른 원본 DB 의 연결을 database 모듈에서 빌린다.
- **순서는 규칙 → 바깥 → 저장이다.** 시작은 규칙에 걸리면 커넥터를 만들지 않는다. 지우기는 원본 쪽부터 치우고 앱 DB를 마지막에 지운다. 정리가 실패해도 동기화 기록이 남아 다시 지울 수 있다.

### 지우기의 흐름

```mermaid
flowchart TD
    DEL["DELETE 동기화"] --> CHK{"Sync.checkDeletable<br/>DRAFT 또는 PAUSED 인가"}
    CHK -->|"RUNNING"| E409["409 먼저 멈춘다"]
    CHK -->|"됨"| STARTED{"wasStarted<br/>시작한 적이 있나"}
    STARTED -->|"아니오 DRAFT"| APPDB["앱 DB 에서 동기화와 컬럼 매핑 지우기"]
    STARTED -->|"예"| CONN["Connect 에 커넥터 DELETE"]
    CONN -->|"200 또는 404"| WAIT{"슬롯이 놓였나<br/>0.5초마다 active 확인"}
    WAIT -->|"10초 넘게 active"| E409B["409 잠시 뒤 다시 지운다"]
    WAIT -->|"active = f 또는 없음"| SLOT["pg_drop_replication_slot<br/>있을 때만"]
    SLOT --> PUB["DROP PUBLICATION IF EXISTS"]
    PUB --> APPDB
```

원본 쪽(커넥터, 슬롯, publication)을 먼저 치우고 앱 DB 를 마지막에 지운다. 중간에 실패해도 동기화가 남아 있어 다시 누를 수 있고, 다시 누르면 이미 지운 것은 건너뛴다.

## 3. 해 본 것

### 커넥터만 지우면 (손으로, 시작 기능을 만들기 전)

| | 한 것 | 결과 |
|---|---|---|
| 1 | 손으로 만든 커넥터 `tablelink-product` 를 Connect에서 지움 | 커넥터 목록 `[]` |
| 2 | 원본 DB 보기 | 슬롯 `tablelink_product` 가 **남음** (`active = f`, 붙잡은 WAL 5480 bytes). publication도 남음 |
| 3 | `pg_drop_replication_slot`, `DROP PUBLICATION` | 둘 다 사라짐 |

Debezium은 슬롯·publication을 만들 때는 알아서 만들지만 지우지는 않는다. 커넥터 삭제가 "고쳐서 다시 만들기"일 수 있어서, 이어 읽을 책갈피를 남긴다. 대신 아무도 읽지 않는 슬롯은 원본 WAL을 계속 붙잡아 원본 DB 디스크를 채운다.

### 시작

| | 한 것 | 결과 |
|---|---|---|
| 1 | `POST /syncs/8/start` (그때 주소, 지금은 `/api/syncs`) | 커넥터 `tablelink_sync_8` connector·task `RUNNING`, 슬롯·publication 생김, 동기화 `DRAFT` → `RUNNING` |
| 2 | 초기 복사 | 원본 7줄이 `r` 메시지 7개로 옴. 가격 -1인 306번은 거절 |
| 3 | 같은 요청 한 번 더 | 409 "DRAFT 인 동기화만 RUNNING 로 바꿀 수 있다. 지금: RUNNING" |
| 4 | 원본 10번 가격을 1100으로 | 대상 10번 1100 |

초기 복사는 원본에 있는 행을 "있게 할" 뿐, 원본에 없는 대상 행은 지우지 않는다. 시작 전부터 대상에 있던 304번(원본에서는 지워짐)이 그대로 남았다.

### 멈춤과 다시 시작

| | 한 것 | 결과 |
|---|---|---|
| 1 | 멈춤 | Connect connector·task `PAUSED`, 동기화 `PAUSED` |
| 2 | 멈춘 동안 원본에서 10번 고침, 305번 고침, 한 줄 지움 | 대상 그대로 |
| 3 | 다시 시작 | `u`, `u`, `d`, tombstone 이 순서대로 와서 반영. lag 0 |
| 4 | 멈춘 동안 슬롯 보기 | **`active = t`**, 원본 DB 연결(PID) 하나가 붙어 있음 |

멈춘 동안의 변경은 원본 WAL에서 기다린다. 슬롯이 "여기까지 읽었다"를 들고 그 뒤 WAL을 못 지우게 붙잡기 때문이다. Connect의 `pause` 는 task를 내리지 않고 보내기만 멈춰서 원본 연결이 남는다. 그래서 다시 시작이 빠르다. Connect 3.5부터 있는 `stop` 은 task를 내려 연결을 끊지만, 멈춤은 "잠깐"이라 `pause` 를 골랐다.

### 지우기

| | 한 것 | 바꾸기 전 | 바꾼 뒤 |
|---|---|---|---|
| 1 | 흐르는 중에 지우기 | 409 | 409 |
| 2 | 멈춘 직후 지우기 | **500.** 커넥터는 지워졌는데 슬롯 지우기가 `replication slot "tablelink_sync_8" is active for PID 7337` 로 거절. publication과 동기화는 남음 | 성공 (동기화 9번으로 처음부터 다시 함) |
| 3 | 2 뒤에 다시 지우기 | **500.** 커넥터가 이미 없어 Connect가 404 `Connector tablelink_sync_8 not found`. 몇 번을 눌러도 막힘 | 404는 지운 것으로 보고 이어서 지움. 8번이 끝까지 정리됨 |

바꾸기 전과 바꾼 뒤를 그림으로 보면 이렇다.

```mermaid
sequenceDiagram
    participant APP as 앱 KafkaConnectChangeCapture
    participant CON as Kafka Connect
    participant TASK as 커넥터 task
    participant SRC as 원본 DB
    Note over APP,SRC: 바꾸기 전
    APP->>CON: DELETE 커넥터
    CON-->>APP: 바로 응답
    APP->>SRC: pg_drop_replication_slot
    SRC-->>APP: 거절, 슬롯이 PID 7337 에 쓰이는 중
    TASK->>SRC: 조금 뒤 연결 끊음
    Note over APP: 500, 다시 누르면 커넥터 404 로 또 500
    Note over APP,SRC: 바꾼 뒤
    APP->>CON: DELETE 커넥터
    CON-->>APP: 응답, 404 도 지운 것으로 봄
    loop 0.5초마다 최대 10초
        APP->>SRC: 슬롯 active 인가
        SRC-->>APP: active = t
    end
    TASK->>SRC: 연결 끊음
    APP->>SRC: 슬롯 active 인가
    SRC-->>APP: active = f
    APP->>SRC: 슬롯 지우기, publication 지우기
    Note over APP: 앱 DB 에서 지우고 성공
```

Connect의 커넥터 지우기는 요청만 받고 바로 돌아온다. task가 원본 연결을 끊는 건 조금 뒤라, 바로 슬롯을 지우면 아직 쓰이는 중이다. 두 가지로 고쳤다.
- **다시 눌러도 같은 결과가 나오게 한다.** 커넥터 404는 지운 것으로 보고, 슬롯·publication은 있을 때만 지운다. 중간에 실패해도 다시 누르면 이어서 지워진다.
- **슬롯이 놓일 때까지 기다린다.** 0.5초마다 `pg_replication_slots.active` 를 보고 최대 10초. 넘으면 409로 "잠시 뒤 다시 지운다". 슬롯을 쥔 연결을 `pg_terminate_backend` 로 끊으면 바로 끝나지만 고르지 않았다. 원본은 고객의 DB라 강제로 연결을 끊는 일은 피한다.

## 4. 슬롯과 컨슈머 offset

```mermaid
flowchart LR
    WAL[("원본 WAL")] -->|"슬롯이 위치를 기억<br/>안 읽은 WAL 을 붙잡음"| CONNECT["커넥터<br/>멈춰도 됨"]
    CONNECT --> TOPIC[("Kafka 토픽<br/>보관 기간 7일")]
    TOPIC -->|"컨슈머 offset 이 위치를 기억"| APP["앱 apply<br/>꺼져도 됨"]
    APP --> TGT[("대상 DB")]
```

둘 다 "어디까지 읽었나" 책갈피다. 일하는 쪽(커넥터, 앱)은 떨어져도 되고, 기억은 남는 쪽(원본 DB, Kafka)에 둔다. 그래서 커넥터를 멈추든 앱을 끄든 변경을 잃지 않는다.

| | 슬롯 (원본 DB) | 컨슈머 offset (Kafka) |
|---|---|---|
| 기억하는 것 | 원본 WAL에서 어디까지 읽었나 | 토픽에서 어디까지 반영했나 |
| 안 읽은 데이터 | **지킨다.** 읽을 때까지 WAL을 붙잡는다 | 지키지 않는다. 보관 기간(기본 7일)이 지나면 Kafka가 지운다 |
| 오래 안 읽으면 | 원본 DB 디스크가 찬다 | 안 읽은 메시지가 사라진다 |

슬롯을 지우는 일은 이 기억을 일부러 버리는 일이다. 그래서 정말 끝난 동기화(지우기)에서만 한다.

## 5. 고른 것과 감수한 것

- **반영은 상태를 보지 않는다 (S-3을 뺐다).** 처음에는 "반영은 `RUNNING` 인 동기화만, `DRAFT` 의 변경은 거절"을 넣으려 했다. 커넥터가 시작할 때만 생기니 `DRAFT` 의 변경이 올 길이 사실상 없다. 일어나지 않는 경우를 막는 코드는 넣지 않는다. 멈추기 전에 이미 Kafka에 들어간 변경은 반영한다. 이미 잡힌 변경이다.
- **`SNAPSHOTTING` 을 거치지 않고 바로 `RUNNING` 이다.** 초기 복사가 끝났다는 걸 누가 sync에 알릴지가 모듈 지도의 열린 문제다.
- **커넥터만 남는 틈.** 앱 DB와 Connect를 한 트랜잭션으로 묶을 수 없다. 시작에서 커넥터를 만든 뒤 앱 DB 커밋이 실패하면 커넥터만 남고 상태는 `DRAFT` 다. 그때는 손으로 커넥터를 지운다.
- **트랜잭션 안에서 HTTP를 부른다.** 그동안 앱 DB 연결을 붙잡는다. 시작·멈춤·지우기는 드물게 누르는 버튼이라 괜찮다고 봤다.
- **지우기가 몇 초 걸릴 수 있다.** 슬롯이 놓이길 기다리는 동안이다. 10초라는 숫자는 로컬에서 정한 것이다.
- **매핑하지 않은 컬럼도 Kafka로 나간다.** 커넥터는 테이블 단위로 걸고, 컬럼은 반영(`mappedBy`)에서 거른다. Debezium `column.include.list` 로 커넥터에서 거르면 민감한 컬럼이 원본 DB 밖으로 나가지 않는다. 아직 하지 않았다.

## 6. 아직 안 한 것

- **커넥터 오류 감지와 `FAILED`.** 커넥터나 task가 `FAILED` 가 돼도 동기화 상태는 그대로다. 동기화 하나 화면(미리 보기)에 커넥터·task 상태를 보일 자리를 그려 두었다([운영 화면](../ui/operation-screens.md)).
- **초기 복사 끝 알리기와 `SNAPSHOTTING`.**
- **원본 하나에 동기화 여럿.** 토픽 이름과 리스너를 그때 다시 정한다.
- **시작할 때 대상 테이블이 비어 있어야 하나.** 비어 있지 않으면 원본에 없는 행이 남는다.
