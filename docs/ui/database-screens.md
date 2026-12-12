# 등록된 DB 화면

> 화면 설계. 운영자가 원본·대상 DB 의 접속 정보를 넣어 두는 화면이다.
> 상태: 샘플 데이터로 미리 보기만 만들었다 (2026-12-12, `/preview/databases`, `/preview/databases/new`). 서버(`database` 모듈)는 아직 없다. 용어는 [용어집](../domain/glossary.md)의 "등록된 DB"를 따른다. 접속 정보를 "연결(Connection)"이라 부르지 않는다.

## 한 줄로

**DB 를 한 번 등록해 두면, 동기화를 만들 때 표와 칸을 입력하지 않고 고른다.** 등록은 연결 시험을 통과해야 된다.

```mermaid
flowchart LR
    DBS["등록된 DB 목록<br/>/preview/databases"]
    NEW["DB 등록<br/>/preview/databases/new"]
    PICK["동기화 만들기에서 표 고르기<br/>/preview/syncs/new"]

    DBS -- "+ DB 등록" --> NEW
    NEW -- "등록, 취소" --> DBS
    DBS -- "등록된 DB 의 표와 칸을 읽는다" --> PICK
```

등록된 DB 는 그 자체로 끝이 아니다. 동기화 만들기의 표 고르기([동기화 화면](sync-screens.md) 4장)가 여기서 표와 칸을 읽는다.

## 1. 목록 (`/preview/databases`)

| 칸 | 보이는 것 | 왜 |
|---|---|---|
| 이름 | 운영자가 붙인 이름 (운영 원본) | 주소보다 알아보기 쉽다 |
| 역할 | 파란 원본 / 보라 대상 배지 | 원본과 대상은 필요한 것이 다르다(아래) |
| 종류 | PostgreSQL 16, MySQL 8.4 | 원본으로 쓸 수 있는지가 종류에 달렸다 |
| 주소 | `host:port/db` 칩 | 같은 이름의 DB 를 구별한다 |
| 연결 | 연결됨 / 연결 안 됨 배지, 마지막으로 확인한 때 | 비밀번호가 바뀌면 동기화가 멈춘다. 먼저 여기서 보인다 |
| 동기화 | 이 DB 를 쓰는 동기화 수 | 0 이 아니면 지우기를 막는다 |
| 버튼 | 연결 시험, 지우기 | 지우기는 쓰는 동기화가 있으면 꺼진다 |

## 2. 등록 (`/preview/databases/new`)

화면은 카드 셋이다. 무엇으로 쓰나(역할, 이름, 종류) → 접속 정보(호스트, 포트, DB 이름, 사용자, 비밀번호) → 연결 시험 결과.

```mermaid
flowchart TD
    ROLE["역할 고르기<br/>원본 또는 대상"]
    INFO["접속 정보 넣기<br/>호스트, 포트, DB 이름, 사용자, 비밀번호"]
    TEST["연결 시험을 누른다"]
    CONNECT{"접속되나"}
    IS_SOURCE{"원본인가"}
    WAL{"wal_level 이<br/>logical 인가"}
    REPL{"복제 권한<br/>REPLICATION 이 있나"}
    TABLES{"표 목록을 읽나"}
    PASS["모두 통과<br/>등록 버튼이 켜진다"]
    SAVE["등록<br/>목록으로"]
    FAIL["실패한 줄에 ✕ 와 이유<br/>등록 버튼은 꺼진 채"]

    ROLE --> INFO --> TEST --> CONNECT
    CONNECT -- "아니오" --> FAIL
    CONNECT -- "예" --> IS_SOURCE
    IS_SOURCE -- "예" --> WAL
    IS_SOURCE -- "아니오, 대상" --> TABLES
    WAL -- "아니오" --> FAIL
    WAL -- "예" --> REPL
    REPL -- "아니오" --> FAIL
    REPL -- "예" --> TABLES
    TABLES -- "아니오" --> FAIL
    TABLES -- "예" --> PASS --> SAVE
    FAIL -- "고쳐서 다시 시험" --> INFO
```

원본은 변경을 잡을 수 있는지(`wal_level`, 복제 권한)까지 보고, 대상은 접속과 표 읽기만 본다. 시험을 통과해야 등록 버튼이 켜진다.

- **역할을 먼저 고른다.** 원본은 변경을 잡을 수 있어야 하고, 대상은 쓸 수 있으면 된다. 연결 시험이 보는 것이 다르다.
- **원본은 지금 PostgreSQL 만.** Debezium 커넥터 설정이 DB 마다 다르다. 대상은 PostgreSQL, MySQL.
- **시험 결과는 줄마다 ✓ / ✕ 로 보인다.** 실패한 줄 아래에 지금 값과 고치는 법을 적는다(예: "지금 `replica`. postgresql.conf 를 바꾸고 DB 를 다시 켜야 한다").

| 시험 | 누구 | 실패하면 |
|---|---|---|
| 접속 | 원본, 대상 | 주소, 사용자, 비밀번호를 고친다 |
| `wal_level = logical` | 원본 | 원본 DB 설정을 바꾸고 다시 켜야 한다. tablelink 가 고칠 수 없어 이유를 그대로 보인다 |
| 복제 권한(`REPLICATION`) | 원본 | 슬롯을 만들 수 없다 |
| 표 목록 읽기 | 원본, 대상 | 표 고르기를 할 수 없다 |

- **비밀번호는 등록한 뒤 다시 보이지 않는다.** 어디에 어떻게 둘지는 서버를 만들 때 정한다. 지금 원본 비밀번호는 Connect 의 환경 변수(`${env:SOURCE_DB_PASSWORD}`)로 넘긴다([시작·멈춤·지우기](../system/sync-lifecycle.md)).

## 정하지 않은 것

- 비밀번호를 앱 DB 에 암호화해 둘지, Connect 처럼 바깥(환경 변수, 비밀 저장소)에 둘지
- 연결 상태를 언제 다시 확인할지 (주기적으로, 또는 화면을 열 때)
- 같은 DB 를 원본과 대상 둘 다로 쓸 때 두 번 등록할지, 역할을 둘 다 줄지 (미리 보기는 두 번 등록으로 그렸다)
