package com.brunosong.tablelink.sync.domain;

import com.brunosong.tablelink.sync.ColumnMapping;

import java.util.List;
import java.util.Optional;

// 테이블 하나만 보고 동기화에 쓸 수 있는지 정한다 (docs/system/table-pick.md 6장)
// 다른 동기화를 봐야 하는 불변식 3(이미 쓰는 대상 테이블)은 유스케이스가 본다
public final class TableRules {

    // tablelink 가 원본에 만드는 다시 읽기 신호 테이블의 이름 앞부분
    public static final String SIGNAL_TABLE_PREFIX = "tablelink_signal_";

    private TableRules() {
    }

    // 운영자의 테이블이 아니라서 고르기 목록에서 숨긴다 (T-2d)
    public static boolean isSignalTable(String table) {
        return table.startsWith(SIGNAL_TABLE_PREFIX);
    }

    // 원본으로 쓸 수 없는 이유. 쓸 수 있으면 비어 있다
    public static Optional<String> whyNotSource(List<String> primaryKey) {
        return keyProblem(primaryKey);
    }

    // 대상으로 쓸 수 없는 이유. 이름만 저장하니 기본 스키마의 테이블만 받는다 (T-2b)
    public static Optional<String> whyNotTarget(String schema, String defaultSchema, List<String> primaryKey) {
        if (!schema.equals(defaultSchema)) {
            return Optional.of("지금은 " + defaultSchema + " 스키마의 테이블만 받는다");
        }
        return keyProblem(primaryKey);
    }

    // 원본은 기본 키가 없으면 원본의 고치기·지우기가 막히고(T-2a), 대상은 ON CONFLICT 가 거절된다(T-2c)
    private static Optional<String> keyProblem(List<String> primaryKey) {
        if (primaryKey.isEmpty()) {
            return Optional.of("기본 키가 없어 동기화할 수 없다");
        }
        if (primaryKey.size() > 1) {
            return Optional.of("기본 키가 두 컬럼 이상인 테이블은 아직 동기화할 수 없다");
        }
        return Optional.empty();
    }

    // 컬럼 매핑이 두 테이블에 맞는지 (T-4d-1). 만들 때만 본다. 저장한 뒤에는 테이블의 컬럼 목록이 없다
    // 원본에 없는 컬럼은 apply 가 조용히 건너뛰어 값이 사라진다. 대상에 없거나 NOT NULL 을 못 채우면 모두 거절된다
    public static Optional<String> whyMappingsDoNotFit(List<String> sourceColumns, List<String> targetColumns,
                                                       List<String> targetNotNullColumns,
                                                       List<ColumnMapping> columnMappings) {
        for (ColumnMapping mapping : columnMappings) {
            if (!sourceColumns.contains(mapping.sourceColumn())) {
                return Optional.of("원본 테이블에 없는 컬럼이다: " + mapping.sourceColumn());
            }
            if (!targetColumns.contains(mapping.targetColumn())) {
                return Optional.of("대상 테이블에 없는 컬럼이다: " + mapping.targetColumn());
            }
        }
        List<String> filled = columnMappings.stream().map(ColumnMapping::targetColumn).toList();
        return targetNotNullColumns.stream()
                .filter(column -> !filled.contains(column))
                .findFirst()
                .map(column -> "대상의 NOT NULL 컬럼을 받는 매핑이 없다: " + column);
    }
}
