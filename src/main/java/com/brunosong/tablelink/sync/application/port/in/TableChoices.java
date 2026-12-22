package com.brunosong.tablelink.sync.application.port.in;

import com.brunosong.tablelink.database.DatabaseInfo;
import com.brunosong.tablelink.database.TableInfo;

import java.util.List;

// 고르는 화면에 필요한 것: 원본·대상 DB 목록과, 고른 DB 의 테이블 목록
public record TableChoices(List<DatabaseInfo> sourceDatabases, List<DatabaseInfo> targetDatabases,
                           TableList sourceTables, TableList targetTables) {

    // 한 DB 의 테이블 목록. 읽지 못하면 error 에 이유가 있고 tables 는 비어 있다
    public record TableList(List<TableChoice> tables, String error) {
        public static final TableList NOT_PICKED = new TableList(List.of(), null);   // DB 를 아직 고르지 않음
    }

    // 테이블 하나. reason 이 있으면 고를 수 없다 (화면은 꺼서 이유를 보인다)
    public record TableChoice(TableInfo table, String reason) {
    }
}
