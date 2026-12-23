package com.brunosong.tablelink.database.application.port.out;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

// 비밀 저장소 (나가는 포트). 등록된 DB 의 비밀번호를 앱 DB 밖에 둔다 (database.md 7장)
// 로컬은 파일, 운영은 Vault 같은 저장소다. 어디인지는 어댑터가 정한다
@SecondaryPort
public interface SecretStore {

    void putPassword(Long databaseId, String password);   // 이미 있으면 덮어쓴다

    // 없으면 SecretNotFoundException. 빈 값으로 붙어 보면 "비밀번호가 틀렸다"로 보여 진짜 원인을 가린다
    String password(Long databaseId);

    // Kafka Connect 가 같은 비밀번호를 스스로 읽게 하는 글자. 커넥터 설정에 비밀번호 대신 넣는다
    String connectReference(Long databaseId);
}
