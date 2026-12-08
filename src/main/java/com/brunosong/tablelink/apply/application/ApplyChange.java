package com.brunosong.tablelink.apply.application;

import com.brunosong.tablelink.apply.domain.Change;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 변경 하나를 대상에 반영한다 (들어오는 포트)
@PrimaryPort
public interface ApplyChange {

    void apply(Change change);
}
