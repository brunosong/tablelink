# tablelink

원본 DB의 표를 골라, 대상 표의 칸에 화면에서 짝지어 두면, 원본이 바뀔 때마다 계속 따라가게 하는 **DB 동기화 제품**이다. AWS DMS의 "한 번 옮긴 뒤 CDC로 계속 따라가기"를, 운영자가 화면에서 칸 매핑까지 정하는 제품으로 만든다.

- 변경 잡기: Debezium(Kafka Connect)
- 앱: Spring Boot 모듈러 모놀리식(Spring Modulith), Gradle (예정)

앞 프로젝트 [transfersystem](../transfersystem)(커리큘럼 배포, MSA)에서 갈라져 나왔다.

## 문서

- [동기화 도메인](docs/domain/sync-model.md): 핵심·지원·일반 하위 도메인, 생애, 불변식
- [모듈 지도](docs/system/module-map.md): 모듈 넷과 부르는 방향
- [용어집](docs/domain/glossary.md)
- [ADR 0001](docs/adr/0001-modular-monolith-debezium.md): 앱 하나에 모듈로 나누고, 원본 변경은 Kafka Connect 위의 Debezium으로 잡는다
- [ROADMAP](docs/ROADMAP.md)
