# tablelink

원본 DB의 표를 골라, 대상 표의 칸에 화면에서 짝지어 두면, 원본이 바뀔 때마다 계속 따라가게 하는 **DB 동기화 제품**이다. AWS DMS의 "한 번 옮긴 뒤 CDC로 계속 따라가기"를, 운영자가 화면에서 칸 매핑까지 정하는 제품으로 만든다.

- 변경 잡기: Debezium(Kafka Connect)
- 앱: Spring Boot 4.2 모듈러 모놀리식(Spring Modulith 2.2), Gradle, Java 21

앞 프로젝트 [transfersystem](https://github.com/brunosong/transfersystem)(커리큘럼 배포, MSA)에서 갈라져 나왔다.

## 문서

- [동기화 도메인](docs/domain/sync-model.md): 핵심·지원·일반 하위 도메인, 생애, 불변식
- [모듈 지도](docs/system/module-map.md): 모듈 넷과 부르는 방향
- [Debezium 따라 하기](docs/system/debezium-walkthrough.md): WAL, 복제 슬롯, publication, 커넥터, 메시지 모양을 한 단계씩
- [용어집](docs/domain/glossary.md)
- [ADR 0001](docs/adr/0001-modular-monolith-debezium.md): 앱 하나에 모듈로 나누고, 원본 변경은 Kafka Connect 위의 Debezium으로 잡는다
- [ROADMAP](docs/ROADMAP.md)

## 로컬에서 돌려 보기

지금은 원본 Postgres의 변경을 Kafka까지 보내 보는 데까지다. 앱은 아직 없다.

```bash
cd infrastructure/docker-compose
cp .env.example .env          # DB 비밀번호 넷을 정한다. .env 는 커밋하지 않는다
docker compose up -d          # 원본 Postgres(15432), 앱 DB(25432), 대상 Postgres(35432)·MySQL(23306), Kafka(29092), Kafka Connect + Debezium(8083)

# 커넥터 만들기. 원본 표 public.product 를 따라간다
curl -X POST -H "Content-Type: application/json" \
  --data @source-connector.json localhost:8083/connectors

# 원본을 바꾸고
docker exec tablelink-source-postgres psql -U tablelink -d source \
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
| 수정 | `u` | `after` 에 행 전체. `before` 는 비어 있다(원본 표가 `REPLICA IDENTITY DEFAULT` 라서) |
| 삭제 | `d` 다음에 값이 빈 메시지 하나 | `d` 의 `before` 에는 기본 키만 있다. 빈 메시지(tombstone)는 Kafka 압축용이다 |

반영은 `after`(넣기·고치기)와 기본 키(지우기)만 있으면 된다. 그래서 원본 표의 설정을 바꾸지 않아도 된다.

### 앱

```bash
cp src/main/resources/application-local-secret.yml.example src/main/resources/application-local-secret.yml
# APP_DB_PASSWORD 를 .env 의 값과 맞춘다. 이 파일은 커밋하지 않는다

./gradlew test       # 모듈 경계 검사 (DB, Kafka 없이 돈다)
./gradlew bootRun    # 8085. compose 의 app-postgres, kafka 가 떠 있어야 한다
```

모듈은 `com.brunosong.tablelink` 아래 패키지 넷(`database`, `sync`, `apply`, `operation`)이다. 누가 누구를 부를 수 있는지는 [모듈 지도](docs/system/module-map.md)를 따른다.
