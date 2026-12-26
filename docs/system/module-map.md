# 모듈 지도

> 시스템 설계 2단계. [ADR 0001](../adr/0001-modular-monolith-debezium.md)에서 앱 하나에 하위 도메인마다 모듈을 두기로 했다. 여기서는 모듈이 무엇을 공개하고, 누가 누구를 부르는지 정한다.
> 상태: 제안 (2026-12-02), 지금 코드에 맞춰 정리 (2026-12-12). 용어는 [용어집](../domain/glossary.md)을 따른다.

## 한 줄로

**모듈은 다섯이고, 화살표는 한 방향으로만 흐른다. `database` ← `sync` ← `apply`, 그리고 `operation`은 `sync`를 읽고 `apply`의 소식을 듣는다. `operator`는 `database`가 등록한 사람의 이름을 물을 때 부른다.**

## 1. 하위 도메인 → 모듈

| 하위 도메인 | 구분 | 모듈(패키지) | 하는 일 | 지금 |
|---|---|---|---|---|
| DB 등록 | 지원 | `database` | 원본·대상 DB 접속 정보를 저장한다. 테이블과 컬럼 목록(형식, 기본 키)을 읽어 준다 | 있다. 공개 포트 `DatabaseCatalog`. sync 는 아직 부르지 않는다 ([DB 등록](database.md)) |
| 동기화 정의 | **핵심** | `sync` | 동기화와 컬럼 매핑을 만들고 검사한다. 시작·멈춤·지우기를 하고, 그때마다 Debezium 커넥터를 만들고 멈추고 지운다 | 만들기, 목록, 시작·멈춤·다시 시작·지우기 |
| 반영 | 지원 | `apply` | Kafka에서 변경을 읽어 컬럼 매핑대로 대상 테이블에 넣고, 고치고, 지운다 | 된다. 대상 접속 정보는 아직 설정 파일에 있다 |
| 동기화 운영 | **핵심** | `operation` | 거절된 변경을 남기고, 동기화마다 지금 상태와 지연을 보여 준다 | 거절된 변경 남기기만 |
| 운영자 | 일반 | `operator` | tablelink 를 쓰는 사람을 등록하고 로그인하게 한다 | 등록, 목록, 로그인 (2026-12-26) ([운영자 화면](../ui/operator-screens.md)) |
| 변경 잡기, 메시지 나르기 | 일반 | (앱 밖) | Debezium, Kafka Connect, Kafka | |

커넥터를 다루는 코드(Kafka Connect REST)는 `sync` 안(`sync/connect`)에 둔다. 커넥터를 만들고 지우는 때는 동기화의 생애가 정하기 때문이다. 따로 모듈로 빼면 `sync`만 쓰는 모듈이 하나 더 생길 뿐이다.

`preview` 패키지는 잠시 있는 것이다. 서버가 없는 화면을 샘플 데이터로 그린다(`/preview/**`). 다른 모듈을 부르지 않아 Spring Modulith 에는 아무와도 이어지지 않은 모듈 하나로 보인다. 서버를 만들면 지운다.

`inspect` 패키지도 제품 기능이 아니다. 원본·대상·앱 DB 의 테이블과 복제 슬롯, 커넥터, 컨슈머 offset 을 한 화면(`/inspect`)에 보이는 로컬 개발 도구다. 다른 모듈의 코드는 부르지 않고 SQL 과 Connect REST, Kafka Admin 으로 바로 읽는다. 다른 모듈의 테이블을 읽지만 코드로 이어지지 않아 경계 검사에는 걸리지 않는다. 운영에 내보내기 전에 지운다.

## 2. 누가 누구를 부르나

```mermaid
flowchart RL
    SYNC["sync<br/>동기화 정의"] -. "테이블·컬럼 목록, 원본 접속 정보 (계획)" .-> DB["database<br/>DB 등록"]
    APPLY["apply<br/>반영"] -->|"SyncMappings: 컬럼 매핑"| SYNC
    APPLY -. "대상 접속 정보 (계획)" .-> DB
    OPS["operation<br/>동기화 운영"] -->|"SyncDetails: 동기화 하나"| SYNC
    APPLY == "ChangeRejected 이벤트" ==> OPS
    DB -->|"OperatorNames: 등록한 사람"| WHO["operator<br/>운영자"]
```

실선은 지금 코드에서 상대가 공개한 것을 직접 부르는 것이다. 굵은 선은 이벤트, 점선은 허락만 해 두고 아직 부르지 않는 방향이다.

| 부르는 쪽 | 받는 쪽 | 무엇을 | 왜 직접 부르나 / 왜 이벤트인가 | 지금 |
|---|---|---|---|---|
| `sync` | `database` | 테이블·컬럼 목록, 원본 접속 정보 | 컬럼 매핑을 검사하려면 지금 답이 필요하다 | 계획 |
| `apply` | `sync` | 동기화의 컬럼 매핑(`SyncMappings`) | 변경 하나를 넣기 전에 지금 답이 필요하다 | 된다 |
| `apply` | `database` | 대상 접속 정보 | 위와 같다 | 계획 |
| `operation` | `sync` | 동기화 하나(`SyncDetails`: 원본·대상, 컬럼 매핑, 변경 잡기 상태) | 동기화 하나 화면에 보여 줄 때 읽기만 한다 | 된다 (2026-12-23) |
| `database` | `operator` | 로그인한 운영자 번호(`@LoginOperatorId`), 번호 → 이름(`OperatorNames`) | 등록할 때와 목록을 보일 때 지금 답이 필요하다 | 된다 (2026-12-26) |
| `apply` | `operation` | `ChangeRejected` 이벤트 | `apply`는 누가 거절을 모아 보는지 몰라도 된다. 운영이 바뀌어도 반영은 그대로다 | 된다 |

### 앱 밖까지 함께 본 흐름

```mermaid
flowchart LR
    SRC[("원본 DB")] -->|"WAL"| CONNECT["Kafka Connect<br/>Debezium"]
    CONNECT -->|"변경 메시지"| KAFKA[("Kafka 토픽")]
    KAFKA -->|"구독"| APPLY["apply"]
    APPLY -->|"upsert, delete"| TGT[("대상 DB")]
    SYNC["sync"] -->|"REST: 커넥터 만들기·멈춤·지우기"| CONNECT
    SYNC -->|"JDBC: 슬롯·publication 지우기"| SRC
    APPLY -->|"컬럼 매핑"| SYNC
    APPLY -->|"ChangeRejected"| OPS["operation"]
    OPS -->|"rejected_change"| APPDB[("앱 DB")]
    SYNC -->|"sync, sync_column_mapping"| APPDB
```

`sync` 는 Connect 에 일을 시킬 뿐 메시지를 받지 않는다. 메시지를 받는 것은 `apply` 하나다. 두 모듈은 Kafka 를 사이에 두고 서로를 모른다.

지키는 규칙:
1. **고리가 없다.** `operator`는 아무도 부르지 않고, `database`는 `operator`만 부르고, `sync`는 `apply`와 `operation`을 모른다. 위 표의 방향은 각 모듈 `package-info.java`의 `allowedDependencies`에 적었다. Spring Modulith 테스트(`ModularityTests`, `ApplicationModules.verify()`)가 고리, 허락하지 않은 방향, 숨긴 것 쓰기를 막는다.
2. **공개하는 것은 모듈 맨 위 패키지에만 둔다.** 그 아래 패키지는 모두 숨긴 것이다(Spring Modulith 기본 규칙). 지금 공개한 것: `sync` 의 `SyncMappings`, `SyncMapping`, `ColumnMapping`, `SyncDetails`, `SyncDetail`, `CaptureStatus`, `apply` 의 `ChangeRejected`, `operator` 의 `OperatorNames`, `LoginOperatorId`.
3. **다른 모듈의 테이블을 읽지 않는다.** 필요하면 그 모듈이 공개한 것을 부른다.
4. **`ChangeRejected`는 잃으면 안 된다.** Spring Modulith의 이벤트 기록(event publication registry)으로 남겨, 앱이 내려갔다 올라와도 `operation`에 닿게 한다([반영](apply.md) 7장).

## 3. 모듈 안 모양

모듈 안은 [ADR 0002](../adr/0002-hexagonal-inside-modules.md)를 따른다. 모든 모듈이 같은 헥사고날 구조를 갖고, 그 경계를 jMolecules 표시와 `verify()` 가 지킨다.

```mermaid
flowchart LR
    IN["들어오는 어댑터<br/>web, kafka, event"] --> PIN["port/in<br/>유스케이스"]
    PIN --> SVC["service<br/>유스케이스 구현"]
    SVC --> DOM["domain<br/>규칙"]
    SVC --> POUT["port/out<br/>나가는 포트"]
    OUT["나가는 어댑터<br/>persistence, jdbc, connect"] -. "구현" .-> POUT
```

어댑터는 규칙을 갖지 않는다. 밖으로 나가는 일(저장, 대상 DB 쓰기, Kafka Connect)은 `port/out` 을 거친다.

공개하는 것의 이름 중 `SyncMappings` 는 실제로 쓰인다. `DatabaseCatalog` 는 만들었고(`tables(databaseId)`, 2026-12-21) 아직 부르는 모듈이 없다. `SyncStatuses` 는 아직 자리 이름이다. 기능을 만들면서 실제로 필요한 메서드만 넣는다.

## 4. 정하지 않은 것

- **초기 복사가 끝난 것(`SNAPSHOTTING` → `RUNNING`)을 누가 `sync`에 알리나.** 끝을 처음 보는 것은 `apply`다(Debezium이 마지막 스냅숏 행에 표시를 단다). 하지만 `sync`가 `apply`의 이벤트를 들으면 `apply` → `sync` → `apply` 고리가 생긴다. 커넥터 상태를 `sync`가 직접 읽을지, 이벤트를 `sync` 쪽에 둘지 정해야 한다. 지금은 시작하면 바로 `RUNNING` 이다.
- **커넥터가 멈춘 것(`FAILED`)을 어떻게 아나.** `sync`가 Kafka Connect에 주기마다 물어볼 가능성이 크다.
- **지연과 마지막 반영 시각을 `operation`에 어떻게 주나.** 행마다 이벤트를 남기면 너무 많다. [동기화 도메인](../domain/sync-model.md)의 "지연을 무엇으로 잴지"와 함께 정한다.

## 동기화 하나 화면을 operation 에 둔 이유 (2026-12-23)

처음에는 `sync/web` 에 두었다. 밀린 변경(S-3)과 거절된 변경(S-4)을 붙이려다 막혔다.

| 보일 것 | 아는 모듈 |
|---|---|
| 원본·대상, 컬럼 매핑, 변경 잡기 | `sync` |
| 밀린 변경 (반영 그룹이 어디까지 읽었나) | `apply` |
| 거절된 변경 | `operation` |

`sync` 는 `apply` 도 `operation` 도 부를 수 없다(고리가 된다). 셋을 모두 부를 수 있는 곳은 `operation` 뿐이라 화면을 옮겼다. `operation` 은 `Sync` 를 볼 수 없어서, `sync` 가 값을 풀어 담은 공개 record `SyncDetail` 을 준다. 어댑터는 다른 모듈의 포트를 부르지 않으므로 `operation` 의 유스케이스 `FindSyncOverview` 가 `SyncDetails` 를 부른다.

