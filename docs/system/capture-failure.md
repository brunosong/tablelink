# 커넥터가 멈춘 것 알아채기

> 시스템 설계. 변경 잡기(Debezium 커넥터)가 멈추면 동기화 상태를 `FAILED` 로 바꿔 운영자에게 보인다.
> 상태: F-1 실험, 화면 미리 보기 (2026-12-24). F-2 결정, F-3 도메인·컬럼, F-4 스케줄러·ShedLock (2026-12-25). 화면(F-5)과 다시 시작(F-6)은 아직. 용어는 [용어집](../domain/glossary.md)을 따른다.

## 왜 하나

동기화 상태(`sync.status`)는 운영자가 시작·멈춤·다시 시작을 눌러야만 바뀐다. 커넥터가 실제로 멈춰도 앱은 모른다. 목록은 "따라가는 중"으로 남는다. 그동안 대상은 옛 값을 보이고, 원본 슬롯은 WAL 을 붙잡아 원본 디스크가 찬다.

[동기화 도메인](../domain/sync-model.md)의 `RUNNING → FAILED` 화살표, [모듈 지도](module-map.md)의 "커넥터가 멈춘 것을 어떻게 아나"가 이 일이다.

## 단계

| 단계 | 할 것 | 검증 | 상태 |
|---|---|---|---|
| F-1 | 실험: 커넥터가 멈추는 모양 재현 | 실험 표 | 끝 |
| 화면 | 미리 보기: 목록의 실패 배지, 상세의 실패 상자 | `/preview/syncs-failed` | 끝. 사용자 확인 (2026-12-25), F-5 에서 진짜로 바꾸고 지움 |
| F-2 | 결정: 무엇을 실패로 보나, 언제 확인하나 | 이 문서 | |
| F-3 | 도메인 `Sync.fail(이유)`, 이유 컬럼 | 도메인 테스트 | 끝. F-3a 도메인 (값 객체 `Failure`: 원인·원문·언제부터), F-3b `V9` 컬럼 `failure_cause`·`failure_detail`(TEXT, trace 가 길다)·`failed_at`(TIMESTAMPTZ) |
| F-4 | 유스케이스와 스케줄러 | F-1 실험을 다시 해 앱 DB 가 `FAILED` | F-4a 판정 규칙(도메인 `CaptureFailureRule`) 끝. F-4b 유스케이스·스케줄러 끝 (잠금 없이). F-4c ShedLock 끝. F-4d Kafka 끄기 실험 끝 |
| F-5 | 화면에 실패 배지와 이유 | 목록, 동기화 하나 | 끝. F-5a `SyncDetail` 에 실패 세 칸, 화면에 `now` 끝. F-5b 목록 띠·이유·N분째, 동기화 하나 실패 상자(원문은 접어서)·빨간 배지 끝 (비밀번호 실험으로 24 를 실패로 만들어 확인). F-5c 미리 보기 지움. "할 일" 칸과 다시 시작 버튼은 F-6 에서 (다시 시작이 무엇을 하나에 따라 할 일이 달라서. 2026-12-25 사용자와 정함) |
| F-6 | `FAILED` 에서 다시 시작 | 다시 `RUNNING`, 변경이 흐름 | |

## F-1 실험 (2026-12-24)

동기화 20, 21, 24 가 `RUNNING` 인 채로 고장을 냈다. "커넥터 / task" 는 Connect REST `GET /connectors/{name}/status` 의 값이다.

| 실험 | 커넥터 / task | 변경이 흐르나 | 앱 DB `sync.status` | 화면 |
|---|---|---|---|---|
| ① Kafka 재시작 (몇 초 사라짐) | 90초 내내 `RUNNING` / `RUNNING` | 흐름 (1802 가 10초 안에 대상에) | `RUNNING` | 이상 없음 |
| ①-b Kafka 를 60초 끔 | 꺼진 동안 `RUNNING` / `RUNNING` (Connect 가 옛 값을 보인다) | 안 흐름 | `RUNNING` | |
| ①-b 다시 켠 뒤 | 10초 안에 `UNASSIGNED` / `RUNNING`, 90초 넘게 그대로 | 안 흐름 (1803 이 대상에 안 감) | `RUNNING` | 목록 "따라가는 중". 상세의 변경 잡기 카드만 `UNASSIGNED`, 슬롯 "쉬는 중" |
| ①-b 에서 REST 재시작 `POST /connectors/{name}/restart?includeTasks=true` | 202 를 주지만 30초 뒤에도 `UNASSIGNED` | 안 흐름 | `RUNNING` | |
| ①-b 에서 Connect 컨테이너 재시작 | `RUNNING` / `RUNNING` | 흐름. 멈춘 동안의 1803 도 들어옴 (슬롯이 쌓아 둠) | `RUNNING` | |
| ② 비밀번호 파일을 틀리게 하고 커넥터 24 재시작 | `RUNNING` / **`FAILED`** | 안 흐름 | `RUNNING` | 목록 "따라가는 중". 상세 카드만 task `FAILED` |
| ② 파일을 되돌리고 REST 재시작 | `RUNNING` / `RUNNING` | 흐름 | `RUNNING` | |

알게 된 것:

- **커넥터 상태만 보면 놓친다.** ②는 커넥터가 `RUNNING` 이고 task 만 `FAILED` 다. task 상태도 봐야 한다. task 의 `trace` 에 원인이 있다: `password authentication failed for user "tablelink"`.
- **`UNASSIGNED` 는 저절로 풀리지 않았다.** 90초 넘게 그대로였고, REST 재시작으로도 안 풀렸다. 이때 task 는 `RUNNING` 으로 보인다. Connect 로그에 `Offset reader closed while attempting to read offsets` 가 있어, 옛 task 가 멈추다 걸려 새로 배정되지 못한 것으로 짐작한다.
- **Kafka 가 꺼진 동안 Connect 는 `RUNNING` 을 보인다.** 상태 값이 늘 맞는 것은 아니다.
- **잃은 변경은 없다.** 슬롯이 멈춘 동안의 변경을 쌓아 두었다가, 커넥터가 돌아오자 보냈다.
- ②를 커넥터 20 으로 처음 했을 때는 아무 일도 없었다. 20, 21 은 B 단계 전에 만든 커넥터라 비밀번호를 파일이 아니라 Connect 의 환경 변수(`${env:SOURCE_DB_PASSWORD}`)에서 읽는다.

## F-2 결정 (2026-12-25, 사용자와 함께)

| 물음 | 정한 것 | 이유 | 감수한 것 |
|---|---|---|---|
| task `FAILED` 를 바로 실패로 보나 | 바로 본다. 한 번 보면 `FAILED` | Connect 는 `FAILED` task 를 스스로 다시 시작하지 않는다. 사람이 고칠 때까지 남는다(실험 ②). 기다려도 얻는 것이 없다 | 잠깐 떴다 풀리는 `FAILED` 가 있다면 실패 표시가 남는다. 운영자가 다시 시작으로 지운다 |
| `UNASSIGNED` 는 언제 실패로 보나 | 처음 본 뒤 20초가 되면. 10초마다 물으면 0초, 10초, 20초째 세 번 연달아 본 때다. "언제부터"는 처음 본 때다. 처음 본 때는 스케줄러 메모리에 둔다 | 운영자가 빨리 알아야 고친다. 정상인 다시 시작에서는 `UNASSIGNED` 가 아예 안 나왔고(아래 실험), 멈춤은 90초 넘게 안 풀렸다 | 멈춘 뒤 20초는 화면이 "따라가는 중"이다. 앱을 다시 켜면 20초를 처음부터 센다. 새 커넥터를 만들 때의 길이는 아직 재지 않았다 |
| Connect 가 대답하지 않으면 | 실패로 보지 않는다. 다음에 다시 묻는다 | Connect 가 다시 뜨는 동안 REST 가 9초쯤 안 됐다(아래 실험). 이것을 실패로 보면 모든 동기화가 한꺼번에 실패가 된다 | Connect 가 오래 죽어 있으면 그동안 아무것도 안 보인다. 따로 알릴지는 나중에 정한다 |

### 실험: 정상일 때 `UNASSIGNED` 는 몇 초 가나 (2026-12-25)

`UNASSIGNED` 는 한 번 봐서는 정상(담당을 정하는 중)인지 멈춤(F-1 ①-b)인지 모른다. 둘의 차이는 얼마나 오래 가나뿐이다. 그래서 정상일 때의 길이를 쟀다. 상태를 0.1초마다 찍었다.

| 실험 | 본 상태 (몇 초째) | `UNASSIGNED` |
|---|---|---|
| REST 재시작 `?includeTasks=true` (3번) | `RESTARTING / RUNNING` 0.5초 → `RUNNING / RUNNING` | 안 나옴 |
| REST 재시작, 커넥터만 | `RUNNING / RUNNING` 그대로 | 안 나옴 |
| Connect 컨테이너 재시작 (커넥터 20, 24) | REST 가 약 9초 안 됨(연결 끊김, 마지막에 HTTP 오류 한 번) → 바로 `RUNNING / RUNNING` | 안 나옴 |

알게 된 것:

- **정상인 다시 시작에서는 `UNASSIGNED` 가 보이지 않았다.** 지금까지 본 `UNASSIGNED` 는 F-1 ①-b 의 멈춤뿐이다. 새 커넥터를 만들 때(동기화 시작)는 아직 재지 않았다.
- **Connect 가 다시 뜨는 동안 REST 가 9초쯤 안 된다.** 스케줄러가 이것을 "실패"로 보면 안 된다. 커넥터가 아니라 Connect 가 잠깐 없는 것이다.
- 다시 뜬 직후의 `RUNNING` 은 상태 토픽의 옛 값일 수 있다(F-1 의 "Kafka 가 꺼진 동안 RUNNING"과 같은 짐작).

| 앱이 여러 대일 때 스케줄러는 | ShedLock 으로 한 대만 돈다. 잠금은 앱 DB 의 `shedlock` 테이블에 건다 | 파티션은 apply(Kafka 소비)만 나눈다. 스케줄러는 Kafka 를 거치지 않아 여러 대면 모두 돈다. 이중화를 해 본 적이 있는 흔한 방법을 직접 해 보고 싶었다(사용자) | 앱은 아직 한 대라 지금 얻는 것은 없다. 라이브러리 하나와 테이블 하나가 는다. 잠금을 쥔 앱이 죽으면 `lockAtMostFor` 가 지날 때까지 아무도 돌지 않는다 |

남은 물음 (F-6 에서): 다시 시작은 REST 재시작으로 안 풀리는 경우(`UNASSIGNED`)를 어떻게 할까. 원본에 쌓인 WAL 이 크면 더 센 경고를 줄까.

## F-4b 확인: 비밀번호 실험을 다시 (2026-12-25)

F-1 실험 ②와 같게, 비밀번호 파일을 틀리게 하고 커넥터 24 를 재시작했다. 스케줄러는 10초마다 묻는다.

| 때 | Connect | 앱 DB `sync` 24 |
|---|---|---|
| F-1 (스케줄러 전) | `RUNNING` / task `FAILED` | 계속 `RUNNING` |
| 재시작 2초 뒤 | `RUNNING` / task `FAILED` | `RUNNING` |
| 재시작 7초 뒤 | 같음 | **`FAILED`**, `failure_cause` "원본 DB 비밀번호가 맞지 않는다", `failed_at` 채워짐 |

- 앱을 켠 뒤 30초 동안 20, 21, 24 는 `RUNNING` 그대로였다. 잘못 잡지 않았다.
- `failure_detail` 은 2497자였다. 첫 줄은 `DebeziumException: Couldn't obtain encoding for database source` 이고 비밀번호 이야기는 안쪽 원인에 있다. 그래서 원인 고르기는 첫 줄이 아니라 원문 전체에서 찾는다(`contains`). 컬럼을 `TEXT` 로 둔 것이 맞았다.
- 되돌리기: 비밀번호 파일을 되돌리고 REST 재시작, 앱 DB 는 SQL 로 `RUNNING` 으로 (실패에서 다시 시작은 F-6).

## F-4c-1 잠금 없이 앱 두 대 (2026-12-25, 바꾸기 전)

8085(사용자가 켬)와 8086(jar)을 함께 띄우고 `CheckCapturesService` 의 DEBUG 로그를 켰다.

| | 8085 | 8086 |
|---|---|---|
| 10초마다 "커넥터 3개의 상태를 물었다" | 찍힘 | 찍힘 (15:13:16, :26, :36, :46, :56) |
| Kafka 파티션 | 받음 | `partitions assigned: []` (토픽 파티션이 1개라 논다) |

- 같은 일을 두 대가 함께 한다. Connect 에 두 배로 묻고, 실패로 바꾸는 일도 두 대가 함께 할 수 있다.
- apply 는 파티션이 1개라 한 대만 받는다. 파티션은 apply 만 나누고 스케줄러는 나누지 않는다는 짐작이 맞았다.

## F-4c-2 ShedLock 을 넣고 앱 두 대 (2026-12-25, 바꾼 뒤)

V10 으로 `shedlock` 테이블을 만들고 `@SchedulerLock(name = "checkCaptures", lockAtMostFor = 1분, lockAtLeastFor = 5초)` 을 붙였다. `locked_by` 는 "pid@호스트" 로 적어 같은 PC 의 두 앱을 가른다. 8085 는 pid 38368, 8086 은 47268.

| 때 | `shedlock` 의 `locked_by` | "커넥터 3개의 상태를 물었다" |
|---|---|---|
| 8085 만 | 38368 | 8085 |
| 8086 을 켬 (15:47:35) | 차례마다 47268 (15:47:35, :46, :56, 15:48:06, :16, :26, :36) | 8086 만. 8085 는 건너뜀 |
| 8086 을 끔 (15:48:40) | 15:48:49 부터 38368 | 8085 가 9초 뒤 이어받음 |

- 두 대가 다 떠 있어도 한 차례는 한 대만 돌았다. 바꾸기 전(F-4c-1)에는 둘 다 돌았다.
- 늘 8086 이 이긴 까닭: 두 앱의 10초 주기가 몇 초 어긋나 있고, 8086 이 먼저 잡은 잠금(5초)이 8085 차례 때 아직 남아 있다. 어느 앱이 이길지는 주기가 어긋난 정도에 달렸다.
- 8086 이 정상으로 꺼질 때는 이미 잠금을 풀어 둔 상태라 8085 가 다음 차례에 바로 잡았다. 일하는 도중에 죽으면 `lockAtMostFor`(1분)까지 아무도 못 잡는다(이번에는 재현하지 않았다).
- ShedLock 이 보낸 SQL (DEBUG 로그):
  - 잡기: `UPDATE shedlock SET lock_until = timezone('utc', CURRENT_TIMESTAMP) + make_interval(secs => ?), locked_at = ..., locked_by = ? WHERE name = ? AND lock_until <= timezone('utc', CURRENT_TIMESTAMP)`
  - 풀기: `UPDATE shedlock SET lock_until = CASE WHEN locked_at + 5초 > 지금 THEN locked_at + 5초 ELSE 지금 END WHERE name = ? AND locked_by = ?`
  - `usingDbTime()` 이라 시각은 DB 의 UTC 다. 테이블의 시각이 한국 시각보다 9시간 앞서 보이는 까닭이다.
  - 풀기에 `locked_by = ?` 조건이 있다. 그래서 `locked_by` 가 앱마다 달라야 늦게 끝난 앱이 남의 잠금을 풀지 않는다. 기본값(호스트 이름)이면 같은 호스트의 두 앱이 서로의 잠금을 풀 수 있다.

## F-4d Kafka 끄기 실험을 다시 (2026-12-25, 사용자가 직접)

F-1 실험 ①-b 와 같다. Kafka 를 1분쯤 끄고 다시 켰다.

| 때 (한국 시각) | Connect | 앱 DB `sync` 20, 21, 24 | 화면 |
|---|---|---|---|
| Kafka 끈 동안 | `RUNNING` / `RUNNING` (옛 값) | `RUNNING` | 동기화 하나의 "밀린 변경" 카드만 오류 |
| 15:55:01 Kafka 켬 | 10초 안에 `UNASSIGNED` / `RUNNING` | `RUNNING` | |
| 15:55:11 스케줄러가 처음 `UNASSIGNED` 를 봄 | 같음 | `RUNNING` (20초를 센다) | |
| 20초 뒤 | 같음 | **셋 다 `FAILED`**, `failure_cause` "Kafka Connect 가 커넥터를 맡지 않았다", `failure_detail` "커넥터 UNASSIGNED / task RUNNING", `failed_at` 15:55:11 | |
| Connect 컨테이너 재시작, SQL 로 `RUNNING` | `RUNNING` / `RUNNING`, 슬롯 셋 다 active | `RUNNING` | |

알게 된 것:

- `failed_at` 은 판정한 때가 아니라 처음 본 때(Kafka 를 켠 지 10초 뒤)다. 유스케이스가 메모리에 둔 "처음 본 때"가 맞게 이어졌다.
- **Kafka 가 꺼져 있는 동안은 알아채지 못한다.** Connect 가 옛 값 `RUNNING` 을 보이기 때문이다. 이 스케줄러가 잡는 것은 "Kafka 가 돌아왔는데 커넥터가 회복하지 못했다"이다. Kafka 가 죽은 것은 Kafka 에 직접 묻는 "밀린 변경" 카드가 먼저 드러냈다. Kafka 를 오래 끄면 Connect 프로듀서의 `delivery.timeout.ms`(기본 2분)를 넘겨 task 가 `FAILED` 가 될 수 있다는 것은 짐작이고 재 보지 않았다.
- `failed_at` 은 `TIMESTAMPTZ` 라 psql(세션 UTC)에서는 `06:55:11+00` 으로 보인다. 화면은 한국 시각으로 바꿔 보인다(F-5).
- 되돌릴 때 `status` 만 `RUNNING` 으로 바꾸면 이유 컬럼이 남는다. "따라가는 중인데 실패 이유가 있는" 상태는 도메인에 없다. F-6 의 다시 시작은 `Failure` 를 함께 지워야 한다.

## 화면 미리 보기 (2026-12-24)

서버보다 먼저 "다 되면 이렇게 보인다"를 샘플로 그렸다(`preview/CaptureFailurePreviewController`). 샘플은 F-1 실험 그대로다. F-5 에서 진짜 화면(`/syncs`, `/syncs/{id}`)으로 바꾸고 미리 보기는 지웠다(아래 주소는 지금은 없다). 진짜 화면에는 "할 일" 칸과 다시 시작 버튼이 아직 없다(F-6).

| 주소 | 보이는 것 |
|---|---|
| `/preview/syncs-failed` | 맨 위 빨간 띠 "동기화 2개가 실패했다". 줄마다 빨간 "실패" 배지, 이유 한 줄, 언제부터. 버튼은 상세 · 다시 시작 · 지우기 |
| `/preview/syncs-failed/24` | 비밀번호 틀림. 맨 위 실패 상자(원인, Connect 원문, 할 일, "변경은 잃지 않는다"), 변경 잡기 카드의 task `FAILED` 를 빨갛게 |
| `/preview/syncs-failed/20` | `UNASSIGNED`. 커넥터 배지를 빨갛게, "task 는 RUNNING 으로 보이지만 흐르지 않는다" |

정한 것:

- **실패는 목록에서 바로 보인다.** F-1 에서는 상세의 작은 글자로만 보였다. 운영자가 상세를 열지 않으면 몰랐다.
- **원인은 운영자의 말로, 원문은 그 아래에.** `password authentication failed` 를 "원본 DB 비밀번호가 맞지 않는다"로 바꿔 보인다. 어떤 원문을 어떤 말로 바꿀지는 서버를 만들 때 정한다.
- **"변경은 잃지 않는다"를 적는다.** 실패를 보면 먼저 "데이터가 사라졌나"를 걱정한다. 슬롯이 쌓아 두므로 잃지 않는다. 다만 오래 두면 원본 디스크가 찬다.
- 실패한 동기화는 지울 수 있다. 따라가는 중이 아니기 때문이다(불변식: 흐르는 중에는 지울 수 없다).

아직 그리지 않은 것: `UNASSIGNED` 를 실패로 보기 전 "확인 중" 같은 모양. F-2 에서 몇 초 뒤에 실패로 볼지 정한 뒤 그린다.
