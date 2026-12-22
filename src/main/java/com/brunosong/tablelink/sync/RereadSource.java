package com.brunosong.tablelink.sync;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Map;

// sync 가 다른 모듈에 공개하는 것 (들어오는 포트): 원본의 지금 값을 다시 읽게 한다 (다시 넣기, retry.md 6장)
// 키는 컬럼 이름 → 숫자 값이다. 숫자 키만 다시 넣는다 (retry.md 7장)
@PrimaryPort
public interface RereadSource {

    // 원본에 그 행이 있으면 다시 읽기를 요청하고 true, 없으면 false
    boolean reread(String sourceTable, Map<String, Long> key);
}
