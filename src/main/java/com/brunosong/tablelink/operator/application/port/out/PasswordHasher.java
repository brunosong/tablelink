package com.brunosong.tablelink.operator.application.port.out;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

// 비밀번호를 되돌릴 수 없는 해시로 바꾼다 (나가는 포트). 어떤 방식인지는 어댑터가 정한다
@SecondaryPort
public interface PasswordHasher {

    String hash(String password);
}
