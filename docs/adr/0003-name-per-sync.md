# ADR 0003. [시스템] 동기화마다 이름을 따로 주고, apply 는 토픽 이름으로 동기화를 찾는다

- 상태: 결정
- 날짜: 2026-12-23
- 관련 문서: [ADR 0001](0001-modular-monolith-debezium.md), [테이블 고르기](../system/table-pick.md), [반영](../system/apply.md), [다시 넣기](../system/retry.md)

## 맥락

테이블 고르기 화면으로 동기화 두 개를 만들고 함께 시작했다(T-4e-3).

| 동기화 | 원본 → 대상 |
|---|---|
| 18 | `public.product` → `item` |
| 19 | `public.memo` → `memo_copy` |

원본을 고쳤지만 대상에는 아무것도 들어오지 않았다. 막힌 곳이 둘이었다.

```
memo    : 원본 → 커넥터 19 → 토픽 tablelink.public.memo ✔ (3개) → apply ✕ 듣지 않음 → memo_copy 비어 있음
product : 원본 → 커넥터 18 ✕ 시작하다 멈춤 → 토픽에 안 감 → item 그대로
```

**ㄱ. apply 가 토픽 하나만 듣는다.** `ChangeListener` 에 `@KafkaListener(topics = "tablelink.public.product")` 가 박혀 있다. `product` 하나만 동기화하던 때 만든 코드다. 화면에서 무엇을 골라도 apply 는 `product` 만 받는다.

**ㄴ. 두 커넥터의 이름이 같다.** 두 커넥터 모두 `topic.prefix` 가 `tablelink` 다. Debezium 은 이 값을 커넥터 자신의 이름(서버 이름)처럼 써서 메트릭을 등록한다. 19 가 먼저 이름을 차지하자 18 은 시작 단계에서 다시 시도만 했다.

```
WARN Unable to register metrics as an old set with the same name exists, retrying in PT5S (attempt 10 out of 12)
```

Kafka Connect API 는 18 을 `RUNNING` 으로 보였지만, 원본의 복제 슬롯은 `active = f` 였다. 읽고 있지 않았다.

지금까지는 동기화를 하나씩만 돌려서 둘 다 드러나지 않았다. 둘의 뿌리는 같다. **동기화가 여럿인데, 커넥터와 토픽에는 동기화를 가르는 이름이 없다.**

하나 더 있다. apply 는 메시지의 원본 테이블 이름(`public.product`)으로 동기화를 찾는다(`findBySourceTable`). 원본 DB 가 둘이고 둘 다 `public.memo` 가 있으면, 어느 동기화의 변경인지 알 수 없다.

## 선택지

| | 방법 | ㄱ | ㄴ | 원본 테이블 이름이 겹칠 때 |
|---|---|---|---|---|
| **가** | 동기화마다 `topic.prefix` 를 따로 준다(`tablelink_sync_19`). apply 는 패턴으로 모든 동기화 토픽을 듣고, **토픽 이름에서 동기화 id 를 읽는다** | 풀림 | 풀림 | 풀림 (id 로 찾음) |
| 나 | 이름은 `tablelink` 그대로, apply 만 패턴(`tablelink\.public\..*`)으로 듣는다 | 풀림 | **남음** | 남음 |
| 다 | 가처럼 이름을 따로 주되, 동기화를 시작할 때마다 apply 에 리스너를 하나씩 만들어 붙인다 | 풀림 | 풀림 | 풀림 |

나는 동기화 두 개를 동시에 돌릴 수 없어 답이 아니다. 다는 리스너를 만들고 지우는 일을 시작·멈춤·지우기와 함께 관리해야 한다. 앱을 다시 켤 때 리스너를 다시 만드는 일도 생긴다.

## 결정

**가를 고른다.**

```
바꾸기 전                                   바꾼 뒤
커넥터  tablelink_sync_19                   커넥터  tablelink_sync_19
prefix  tablelink            ← 모두 같음    prefix  tablelink_sync_19          ← 커넥터 이름과 같음
토픽    tablelink.public.memo               토픽    tablelink_sync_19.public.memo
apply   "tablelink.public.product" 만 들음  apply   tablelink_sync_<숫자>.<스키마>.<테이블> 을 모두 들음
        원본 테이블 이름으로 동기화를 찾음          토픽 이름의 19 로 동기화를 찾음
```

- 커넥터, 복제 슬롯, publication, `topic.prefix` 가 모두 `tablelink_sync_{id}` 하나의 이름을 쓴다. 이름 하나만 보면 어느 동기화의 것인지 안다.
- 신호 테이블(`tablelink_signal_{id}`)의 변경도 같은 prefix 의 토픽으로 나온다. apply 는 이 토픽을 반영하지 않는다.
- 새 동기화를 시작하면 새 토픽이 생긴다. apply 는 패턴으로 듣기 때문에 다시 켜지 않아도 새 토픽을 찾는다. 찾기 전에 쌓인 메시지는 맨 앞부터 읽는다(`auto-offset-reset: earliest`).

## 결과

### 얻은 것

- 동기화 여럿을 함께 돌릴 수 있다.
- apply 가 동기화를 id 로 찾는다. 원본 테이블 이름이 겹쳐도 헷갈리지 않는다.
- 토픽 이름만 보고 어느 동기화의 변경인지 안다. 거절된 변경의 `topic` 에도 동기화 id 가 남는다.

### 감수한 것

- **새 토픽을 늦게 찾는다.** Kafka 컨슈머는 패턴에 맞는 새 토픽을 메타데이터를 새로 받을 때 찾는다. 기본값은 5분(`metadata.max.age.ms`)이다. 동기화를 시작하고 첫 변경이 대상에 들어오기까지 최대 5분이 걸린다. 메시지를 잃지는 않는다. 로컬에서는 이 값을 줄여 확인한다.
- **예전 토픽이 남는다.** `tablelink.public.product`, `tablelink.public.memo` 는 아무도 읽지 않는 토픽이 된다. 지운다.
- **예전 거절된 변경의 `topic` 값이 옛 이름이다.** 다시 넣기는 토픽이 아니라 원본 테이블 이름으로 동기화를 찾아 원본에 신호를 넣는다. 그래서 예전 거절된 변경도 다시 넣을 수 있다. 다만 다시 넣기의 "원본 테이블 이름으로 찾기"는 위의 겹침 문제를 그대로 가진다. 거절된 변경에 동기화 id 를 남기는 일은 이 결정에 넣지 않았다.

## 실무에서는

Debezium 문서는 `topic.prefix` 가 다른 모든 커넥터와 달라야 한다고 적는다. 이 값이 토픽 이름의 앞부분이자 커넥터를 가리키는 이름이라서다. 이번 실험은 이 조건을 어기면 무엇이 깨지는지를 본 것이다.

커넥터마다 토픽 이름에 커넥터를 가리키는 앞부분을 두고, 받는 쪽은 패턴으로 듣는 방식이 흔하다. 받는 쪽이 따로 떨어진 서비스라면, 받는 쪽마다 컨슈머 그룹을 두기도 한다.

## 바꾸려면

- **새 토픽을 늦게 찾는 것이 문제가 되면:** 다(시작할 때 리스너를 붙이기)로 바꾼다. 동기화 시작 이벤트를 apply 가 받아 리스너를 만든다.
- **이름 규칙을 바꾸면:** 커넥터를 지우고 다시 만들어야 한다. 슬롯 이름이 바뀌면 원본을 처음부터 다시 읽는다(초기 복사).
- **동기화가 아주 많아지면:** 토픽과 커넥터가 동기화 수만큼 늘어난다. 원본 DB 하나에 커넥터 하나를 두고 테이블 여럿을 한 커넥터에 넣는 방식을 검토한다. 그때는 토픽 이름에서 동기화 id 를 읽을 수 없어, apply 가 "원본 DB + 테이블" 로 동기화를 찾아야 한다.

## 바꾸며 확인한 것

| 단계 | 바꾼 것 | 본 것 |
|---|---|---|
| N-1 (2026-12-23) | 커넥터의 `topic.prefix` 를 커넥터 이름과 같게 | 18, 19 를 지우고 화면으로 20, 21 을 다시 만들어 시작했다. 두 슬롯 모두 `active = t`, 메트릭 이름 겹침 경고 0. 토픽 `tablelink_sync_20.public.product`(초기 복사 9 + 고침 1), `tablelink_sync_21.public.memo`(초기 복사 2 + 고침 1). **대상은 그대로다.** apply 가 아직 `tablelink.public.product` 만 듣는다 |
