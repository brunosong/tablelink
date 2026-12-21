package com.brunosong.tablelink.database.application.port.out;

import com.brunosong.tablelink.database.domain.Database;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.Optional;

// 등록된 DB 저장소 (나가는 포트). JPA 인지 무엇인지는 persistence 어댑터가 정한다
@SecondaryPort
public interface DatabaseRepository {

    Database save(Database database);   // 저장하고, id 가 매겨진 DB 를 돌려준다

    Optional<Database> findById(Long id);

    List<Database> findAll();   // id 순
}
