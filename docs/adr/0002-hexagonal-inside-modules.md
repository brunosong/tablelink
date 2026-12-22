# ADR 0002. [시스템] 모듈 안도 헥사고날로 나누고, 그 경계를 테스트가 지킨다

- 상태: 결정
- 날짜: 2026-12-07
- 관련 문서: [ADR 0001](0001-modular-monolith-debezium.md), [모듈 지도](../system/module-map.md), [동기화 도메인](../domain/sync-model.md), [작업 규칙](../../CLAUDE.md) 0.5

## 맥락

[ADR 0001](0001-modular-monolith-debezium.md)에서 앱 하나에 하위 도메인마다 모듈을 두었다. Spring Modulith를 고른 이유는 **경계를 잘 지키기 위해서**다. 모듈 사이의 경계는 `package-info.java` 에 적고 `ApplicationModules.verify()` 테스트가 지킨다.

모듈 **안**은 정하지 않았다. 그 사이 반영, 거절된 변경, 동기화 만들기를 만들면서 모듈 안이 이렇게 됐다.

| 모듈 | 생긴 모양 | 문제 |
|---|---|---|
| `apply` | `ChangeListener` 하나가 Kafka 받기, 컬럼 매핑, SQL 쓰기를 다 한다 | 업무(컬럼 매핑대로 바꾸기)가 Kafka 어댑터에 묻혔다. Kafka 없이 시험할 수 없다 |
| `apply` | 에러 처리기 설정에 거절 기준과 이벤트 발행이 섞였다 | 업무 규칙(무엇을 거절로 보나)이 설정 클래스에 있다 |
| `sync` | 컨트롤러가 Spring Data 리포지토리를 바로 부른다 | 유스케이스가 없다 |
| `sync` | 도메인 `Sync` 에 JPA 표시를 붙였다 | 도메인이 저장 방식(lazy, 빈 생성자)을 안다 |
| `operation` | JPA 엔티티와 리스너뿐이다 | 도메인과 유스케이스가 없다 |

"과한 설계를 피한다"를 앞세우다 층을 빼 버린 결과다. 그리고 **모듈 안의 경계는 아무것도 지키지 않았다.** 컨트롤러가 리포지토리를 바로 불러도 테스트는 통과했다.

정할 것은 셋이다.
1. 모듈 안을 나눌지, 나눈다면 모든 모듈에 같은 구조를 둘지
2. 폴더를 어떻게 나누고 이름을 어떻게 짓나
3. 모듈 안의 경계를 누가 지키나

### 헥사고날을 걷어 낸 사례

카카오페이 홈 서버는 헥사고날을 적용했다가 걷어 냈다([Hexagonal Architecture, 진짜 하실 건가요?](https://tech.kakaopay.com/post/home-hexagonal-architecture/), 2025-01-21). 하위 서버 API 40여 개를 불러 화면을 조립하는 서비스였다.
- 핵심 로직이 "외부 데이터를 조합하여 SDUI에 맞게 렌더링하는 것"이라 도메인보다 어댑터에 가까웠다.
- 포트를 외부 API 응답 모양으로 만들어, 바깥이 안쪽 모양을 정하는 주객전도가 됐다.
- 바깥 하나마다 포트를 두어 40개가 넘었고, 층마다 DTO와 옮겨 담는 코드가 생겼다.
- 결론: "구조적 장점보다, 운영과 개발 과정에서의 비효율성이 더 크다".

글은 헥사고날이 맞는 조건으로 "도메인 모델이 분명할 것", "외부 호출이 로직의 대부분이 아닐 것", "핵심을 쓰는 입구가 둘 이상일 것"을 꼽는다.

## 선택지

### 1. 모듈 안 구조

| | 방식 | 얻는 것 | 잃는 것 |
|---|---|---|---|
| A | 나누지 않음 (지금) | 클래스가 적다 | 업무가 어댑터에 섞이고, 밖 없이 시험할 수 없다 |
| B | 하위 도메인 등급에 따라 두께를 다르게 (핵심은 헥사고날, 지원은 얇게) | 카카오페이가 겪은 비용을 지원 모듈에서 피한다 | 모듈마다 구조가 달라 읽는 사람이 모듈마다 다시 익힌다 |
| **C** | **모든 모듈에 같은 헥사고날 구조** | 어느 모듈이든 같은 자리에 같은 것이 있다. 업무를 밖 없이 시험한다 | 클래스와 손이 더 간다 |

### 2. 폴더와 이름

| | 방식 | 예 |
|---|---|---|
| 예제 틀 | 책과 예제 저장소의 폴더를 그대로 | `application/port/in/CreateSyncUseCase`, `adapter/out/persistence/SyncPersistenceAdapter` |
| **도메인 말** | **이름은 용어집의 말로. 폴더는 역할만큼만** (2026-12-10에 `application` 안만 `port/in`, `port/out`, `service` 로 나눔) | `domain/Sync`, `application/port/in/CreateSync`, `application/port/out/SyncRepository`, `web/`, `persistence/` |

### 3. 모듈 안 경계를 지키는 것

| | 방식 | 컨트롤러가 리포지토리를 바로 부르면 |
|---|---|---|
| 약속 | 폴더 이름과 리뷰 | 통과한다 |
| **테스트** | **jMolecules 표시(`@PrimaryAdapter`, `@SecondaryPort` 등) + `verify()`** | 실패한다 |

## 결정

**1-C, 2-도메인 말, 3-테스트.** 2는 2026-12-10에 `application` 안의 폴더만 예제 틀처럼 나눴다. 이름은 그대로 도메인 말이다(써 보며 알게 된 것).

### 모양 (모든 모듈 같음)

```
<모듈>/                 공개: 다른 모듈이 부르는 들어오는 포트, 다른 모듈이 받는 이벤트, 공개 값
├── domain/             애그리거트, 값 객체, 업무 규칙. 프레임워크도 포트도 모른다
├── application/        흐름만 쓰고 규칙은 도메인에 맡긴다
│   ├── port/in/        들어오는 포트(유스케이스 interface)    @PrimaryPort
│   ├── port/out/       나가는 포트(interface) 모두            @SecondaryPort
│   └── service/        유스케이스 구현. 공개하지 않는다
├── <들어오는 어댑터>/   web, kafka, event ...   @PrimaryAdapter
└── <나가는 어댑터>/     persistence, jdbc, connect ...   @SecondaryAdapter
```

그림으로 보면 의존은 모두 안쪽(domain)으로 향한다. 나가는 어댑터는 `port/out` 을 구현할 뿐, 유스케이스가 어댑터를 부르지 않는다.

```mermaid
flowchart LR
    subgraph IN["들어오는 어댑터"]
        WEB["web<br/>컨트롤러"]
        KAF["kafka · event<br/>리스너"]
    end
    subgraph APP["application"]
        PIN["port/in<br/>유스케이스 interface"]
        SVC["service<br/>유스케이스 구현"]
        POUT["port/out<br/>나가는 포트 interface"]
    end
    DOM["domain<br/>애그리거트·값 객체·규칙"]
    subgraph OUT["나가는 어댑터"]
        PER["persistence · jdbc · connect"]
    end
    WEB --> PIN
    KAF --> PIN
    SVC -. "구현" .-> PIN
    SVC --> DOM
    SVC --> POUT
    PER -. "구현" .-> POUT
```

| 모듈 | domain | application | 들어오는 어댑터 | 나가는 어댑터 |
|---|---|---|---|---|
| `sync` | `Sync`, `SyncStatus` | 동기화 만들기(`CreateSync`)·다루기(`ControlSync`)·목록(`FindSyncs`), 다른 모듈에 공개하는 `SyncMappings`, `SyncRepository`(저장 포트), `ChangeCapture`(변경 잡기 포트) | `web`(API `SyncController`, 화면 `SyncPageController`) | `persistence`(JPA), `connect`(Kafka Connect) |
| `apply` | `Change`(변경 하나, 컬럼 매핑대로 바꾸기), 거절 예외 둘 | 변경 반영하기(`ApplyChange`), 대상 테이블 쓰기 포트(`TargetTable`) | `kafka` | `jdbc` |
| `operation` | `RejectedChange` | 거절된 변경 남기기, 저장 포트 | `event` | `persistence`(JPA) |

`preview` 패키지는 모듈이 아니라 잠시 둔 것이다. 서버가 없는 화면을 샘플 데이터로 그린다(2026-12-12). 다른 모듈을 부르지 않아 층을 두지 않았고, 서버를 만들면 지운다.

### 요청 하나가 층을 지나는 길: 동기화 시작

```mermaid
flowchart TB
    REQ["POST /api/syncs/12/start<br/>또는 화면의 시작 버튼"] --> CTL["web: SyncController · SyncPageController"]
    CTL --> PORT["port/in: ControlSync.start"]
    PORT --> SVC["service: ControlSyncService"]
    SVC -->|"1. 찾기"| REPO1["port/out: SyncRepository.findById"]
    SVC -->|"2. 규칙"| DOM["domain: Sync.start<br/>DRAFT 만 RUNNING 으로"]
    SVC -->|"3. 바깥"| CC["port/out: ChangeCapture.start"]
    CC -. "구현" .-> KC["connect: KafkaConnectChangeCapture<br/>Connect REST 로 커넥터 만들기"]
    SVC -->|"4. 저장"| REPO2["port/out: SyncRepository.save"]
    REPO1 -. "구현" .-> JPA["persistence: JpaSyncRepository"]
    REPO2 -. "구현" .-> JPA
```

- 규칙에 걸리면(이미 시작함) 2에서 예외가 나 3과 4를 하지 않는다. 컨트롤러가 409로 바꾼다.
- 유스케이스는 Debezium도 JPA도 모른다. 아는 것은 포트 이름과 도메인뿐이다.

- **포트는 모두 `application` 에 둔다.** 애그리거트 저장소(`SyncRepository`)도, 바깥 시스템에 일을 시키는 포트(대상 테이블 쓰기, 커넥터 만들기)도 같다. 포트를 새로 만들 때 자리를 판단하지 않아도 된다. DDD 책(에반스, 버논)은 리포지토리 interface를 도메인 모델에 두지만, 그 해석은 버렸다(써 보며 알게 된 것).
- **도메인은 저장을 모른다.** JPA 엔티티는 `persistence` 에 따로 두고 도메인과 옮겨 담는다. A-1에서 정한 "도메인에 JPA 표시를 바로 붙인다"를 바꾼다.
- **모듈 사이도 같은 틀이다.** 다른 모듈을 부를 때는 그 모듈이 공개한 들어오는 포트(예: `sync.SyncMappings`)를 부른다. 다른 모듈의 이벤트를 받는 `@ApplicationModuleListener` 는 들어오는 어댑터(`event`)다.

### 카카오페이가 겪은 비용을 피하는 규칙

1. **포트 모양은 안쪽이 정한다.** 포트는 "도메인이 바깥에 시키는 일" 하나에 하나다. 바깥 시스템 하나, 바깥 API 하나마다 두지 않는다. 바깥 응답 모양을 포트에 그대로 옮기지 않는다.
2. **층마다 DTO를 새로 만들지 않는다.** 도메인 객체를 넘길 수 있으면 그대로 넘긴다. 바깥 모양(웹 요청·응답, JPA 엔티티, Kafka 메시지)만 어댑터 안에 따로 둔다.
3. **넘겨주기만 하는 클래스는 만들지 않는다.** 들어오는 포트는 interface 하나와 구현 하나다. 같은 일을 하는 "도메인 서비스"를 따로 두지 않는다(transfersystem에서 지운 것).

### 경계를 지키는 것

Spring Modulith 2.2의 `verify()` 는 jMolecules가 클래스패스에 있으면 헥사고날 규칙(`JMoleculesArchitectureRules.ensureHexagonal`)과 DDD 규칙(`JMoleculesDddRules`)도 함께 돌린다(`spring-modulith-core` 2.2.0의 `Types$JMoleculesTypes.getRules` 에서 확인). 그래서 `ModularityTests` 하나가 두 경계를 함께 지킨다.

| 경계 | 적는 곳 | 지키는 것 |
|---|---|---|
| 모듈 사이 | `package-info.java` 의 `@ApplicationModule` | `verify()` |
| 모듈 안 | 패키지·클래스의 jMolecules 표시 | 같은 `verify()` |

## 결과

### 얻은 것
- **업무를 밖 없이 시험한다.** 컬럼 매핑대로 바꾸기, 거절 기준, 불변식을 Kafka와 DB 없이 JUnit으로 확인한다.
- **어느 모듈이든 같은 자리에 같은 것이 있다.** 새 모듈을 만들거나 읽을 때 다시 익히지 않는다.
- **밖이 바뀌어도 어댑터만 고친다.** 대상이 MySQL이 되면 `jdbc` 를, 커넥터 관리 방식이 바뀌면 `connect` 를 고친다.
- **지름길을 테스트가 막는다.** 컨트롤러가 리포지토리를 바로 부르거나 도메인이 어댑터를 알면 `verify()` 가 실패한다.

### 감수한 것
- **클래스와 손이 더 간다.** 들어오는 포트, 나가는 포트, JPA 엔티티, 옮겨 담는 코드.
- **얇은 모듈에도 같은 구조가 생긴다.** 지금 `operation` 은 기록 하나를 남기는 일뿐인데도 도메인, 유스케이스, 어댑터 둘을 둔다.
- **jMolecules에 기댄다.** 표시는 실행에 영향이 없지만, 규칙 검사는 jMolecules와 Spring Modulith의 연동에 기댄다. 버전은 Spring Modulith가 기대는 것(jMolecules 2.0.1, archunit 연동 0.33.0)에 맞춘다.

## 실무에서는

앞 프로젝트 transfersystem에서도 도메인을 Maven 모듈(`domain-core`)로 떼어 스프링 없이 두었고, 유스케이스는 들어오는 포트와 구현으로 두었다. 넘겨주기만 하던 `DomainService` 와 웹 전용 DTO는 지웠다. 층은 지키되 층 안을 비대하게 만들지 않는다는 기준이 그때 생겼다. 그때는 경계를 Maven 모듈 의존으로 지켰고, tablelink에서는 패키지와 테스트로 지킨다.

## 바꾸려면

**지원 모듈을 얇게(1-B)**: `apply` 처럼 바깥이 대부분인 모듈에서 옮겨 담는 코드가 짐이 되면, 그 모듈만 도메인을 빼고 관심사별 패키지로 바꾼다. 카카오페이가 간 길이다. jMolecules 표시만 걷어 내면 `verify()` 가 그 모듈의 층 검사를 하지 않는다.

**도메인에 JPA를 다시 붙이기**: 옮겨 담는 코드가 짐이 되고 도메인이 저장 방식에 휘는 일이 없다고 판단되면, JPA 엔티티를 지우고 도메인에 표시를 붙인다. 포트와 어댑터는 그대로 둔다.

## 써 보며 알게 된 것

모듈마다 옮기면서 편했던 것과 짐이었던 것을 쌓는다. "바꾸려면"을 판단할 근거다.

### sync 를 옮긴 실험 (2026-12-07)

코드는 그대로 두고 `web` 에 `@PrimaryAdapter`, `persistence` 에 `@SecondaryAdapter` 만 붙인 뒤 `./gradlew test` 를 돌렸다.

| | `ModularityTests` (`verify()`) | 만들기 요청 | 대상 기본 키가 빠진 요청 |
|---|---|---|---|
| 바꾸기 전 (표시만 붙임) | 실패. `SyncController` 가 `SyncRepository` 를 생성자, 필드, `save()` 호출로 안다는 위반 6줄 | 201 | 400 |
| 바꾼 뒤 | 통과 | 201, 테이블 내용 같음 | 400 |

- **편했던 것:** 지름길을 테스트가 잡았다. 코드를 고치지 않고 패키지에 역할만 적었는데 잡혔다.
- **짐이었던 것:** 저장 모양을 도메인과 따로 두느라 JPA 엔티티와 옮겨 담는 코드(`from`, `toDomain`)가 생겼다.
- **헷갈렸던 것:** 같은 들어오는 포트인데 `CreateSync` 는 interface와 구현, `SyncMappings` 는 클래스 하나였다. 둘 다 interface와 숨긴 구현으로 맞췄다. 다른 모듈에 공개하는 포트도 interface만 맨 위에 두고 구현은 `application` 에 숨긴다.
- **표시를 다는 자리:** 역할이 패키지 전체에 걸치면 패키지에(`@PrimaryAdapter`, `@SecondaryAdapter`, `@Application`), 한 타입에만 해당하면 그 타입에(`@PrimaryPort`, `@SecondaryPort`) 단다.

### apply 를 옮긴 실험 (2026-12-08)

`ChangeListener` 하나를 kafka, application, domain, jdbc 넷으로 나눴다. 넣기·고치기·지우기와 거절 실험 결과가 옮기기 전과 같았다([반영](../system/apply.md) 2장).

- **편했던 것:** Debezium 말(`op`, `payload`, tombstone)과 Spring JDBC 말(`DataIntegrityViolationException`)이 각 어댑터에서 끝난다. 에러 처리기도 도메인 예외 하나만 본다.
- **짐이었던 것:** 유스케이스 `ApplyChangeService` 가 지금은 변경 종류에 따라 포트를 부르는 것뿐이라 얇다. B-2에서 컬럼 매핑 찾기와 바꾸기가 들어오면 두꺼워진다.
- **다듬은 규칙:** 나가는 포트 `TargetTable` 을 처음엔 `domain` 에 두었다가 `application` 으로 옮겼다. 애그리거트 저장소가 아니고 유스케이스만 부르기 때문이다.
- **테스트가 못 잡는 것:** 같은 모듈 안에서 포트 대신 구현 클래스를 받아 쓰는 것은 헥사고날 규칙상 막히지 않는다(짐작). 구현 클래스에서 `public` 을 빼 컴파일러가 막게 한다.
- **실험이 증명하지 못한 것:** 에러 처리기는 원인 예외까지 거슬러 보므로, 설정을 바꾸기 전(`DataIntegrityViolationException`)이었어도 거절 실험은 같았을 것이다(짐작). 이 실험은 동작이 그대로인지를 본 것이다.

### 나가는 포트의 자리를 하나로 정했다 (2026-12-08)

처음에는 "애그리거트 저장소는 `domain`, 바깥에 일을 시키는 포트는 `application`"으로 나눴다(에반스, 버논의 해석). 써 보니 포트를 만들 때마다 어느 쪽인지 판단해야 했고, 이틀 사이 두 번 헷갈렸다(`TargetTable`, `RejectedChangeRepository`). 처음 적은 이유("유스케이스만 부른다")도 저장소에 똑같이 들어맞아 기준이 되지 못했다.

판단이 필요한 규칙은 모듈이 늘수록 사람마다 다르게 적용된다. 카카오페이 글이 짚은 "팀원마다 다르게 이해한다"와 같은 문제다. 그래서 헥사고날 쪽 해석(Hombergs)을 따라 **포트는 모두 `application`** 으로 정했다. `SyncRepository` 를 `application` 으로 옮겼다. 도메인은 프레임워크도 포트도 모르는 모델과 규칙만 남는다.

### operation 을 옮긴 실험 (2026-12-08)

`rejected/` 하나(JPA 엔티티, Spring Data, 리스너)를 domain, application, persistence, event 넷으로 나눴다. 리스너 이름은 `RejectedChangeRecorder` 에서 `ChangeRejectedListener` 로 바꿨다. 받은 이벤트를 넘기기만 하니 "무엇을 받는가"로 짓는다.

| 실험 | 결과 |
|---|---|
| 새 리스너로 거절 하나(307번) | `rejected_change` 에 남고 `event_publication` 은 비었다. 옮기기 전과 같다 |
| 끝나지 않은 이벤트 기록을 남기고 리스너를 옮긴 뒤 다시 켜기(306번) | 저장됐다. 그런데 Spring Modulith 2.2 소스(`DefaultFailedEventPublications`)는 적어 둔 리스너 이름을 못 찾으면 `Listener ... not found!` 를 남기고 실패로 둔다. 옛 리스너가 저장했을 가능성이 크다(짐작). 다시 해 봐야 한다 |

- **편했던 것:** 다른 모듈의 이벤트 모양(`ChangeRejected`)을 아는 곳이 event 어댑터 하나로 줄었다.
- **짐이었던 것:** 저장 한 줄을 위해 유스케이스, 포트, JPA 엔티티, 옮겨 담기가 생겼다. "감수한 것"에 적은 얇은 모듈의 비용이 가장 크게 보인 곳이다.
- **조심할 것:** 이벤트 기록은 받을 리스너를 클래스와 메서드 이름으로 적는다. 리스너를 옮기거나 이름을 바꾸기 전에 `event_publication` 에 끝나지 않은 기록이 없는지 본다.

### application 을 port/in, port/out, service 로 나눴다 (2026-12-10)

`application` 한 폴더에 들어오는 포트, 나가는 포트, 구현을 함께 두었다. sync 에 시작·멈춤(`ControlSync`, `ChangeCapture`)이 들어오자 파일이 일곱 개가 됐고, 이름만 보고는 어느 쪽 문인지 알 수 없었다. 새 코드를 칠 때마다 "이건 들어오는 쪽인가 나가는 쪽인가"를 파일을 열어 확인했다.

| | 모양 | 판단 |
|---|---|---|
| A | `application/in`, `application/out`, 구현은 `application` 바로 아래 | 처음 골랐다. 방향 구분은 이것으로 충분하고 한 층이 적다 |
| **B** | **`application/port/in`, `application/port/out`, `application/service`** | **써 보고 바꿨다.** 포트(문), 구현이 같은 높이에 나란히 서서 폴더 이름만으로 셋이 갈린다 |

예제 틀을 그대로 옮기지 않겠다고 2에서 정했는데, 폴더는 결국 예제 틀(Hombergs)로 갔다. 그 모양이 왜 그렇게 생겼는지는 포트가 늘어 본 뒤에야 보였다. 이름은 그대로 도메인 말이다(`CreateSyncUseCase` 가 아니라 `CreateSync`). 세 모듈을 함께 옮겼고(1-C), `verify()` 와 테스트는 옮기기 전후 모두 통과했다.

- **편했던 것:** 포트를 새로 만들 때 자리를 고민하지 않는다. 들어오면 `port/in`, 나가면 `port/out`.
- **짐이었던 것:** 서비스가 `service` 패키지로 가서, package-private 서비스를 만드는 테스트도 같은 패키지로 따라가야 한다.
- **가짜 저장소의 단점:** 유스케이스 테스트의 가짜 저장소(`FakeSyncRepository`)는 포트를 구현한다. 포트에 `findById` 가 늘자 그 테스트와 상관없는데도 컴파일이 깨져 함께 고쳤다. 포트 메서드가 늘수록 가짜도 늘어난다.
- **표시가 빠져도 통과했다:** sync 의 `application` 에는 처음부터 `@Application` 표시(package-info)가 없었는데 `verify()` 는 계속 통과했다. 표시가 없는 패키지는 헥사고날 규칙이 어느 쪽으로도 보지 않아 검사할 것이 적었던 것으로 보인다(짐작). 이번에 넣었다. 표시를 빠뜨려도 테스트가 알려 주지 않는다는 뜻이라, 새 모듈을 만들 때 package-info 를 먼저 만든다.
