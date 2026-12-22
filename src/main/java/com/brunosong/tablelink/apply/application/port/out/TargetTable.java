package com.brunosong.tablelink.apply.application.port.out;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Map;

// 대상 테이블 (나가는 포트). 두 번 불려도 결과가 같아야 한다
// 행의 값 때문에 대상이 받지 않으면 RejectedByTargetException 을 던진다
@SecondaryPort
public interface TargetTable {

    // key, row 는 대상 컬럼 이름 → 값이다
    void upsert(String table, Map<String, Object> key, Map<String, Object> row);   // 없으면 넣고 있으면 고친다

    void delete(String table, Map<String, Object> key);   // 없는 행을 지워도 성공이다
}
