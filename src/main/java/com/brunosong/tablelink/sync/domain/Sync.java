package com.brunosong.tablelink.sync.domain;

import com.brunosong.tablelink.sync.ColumnMapping;

import java.util.List;
import java.util.regex.Pattern;

// 동기화: 원본 표 하나를, 칸 매핑대로, 대상 표 하나에 계속 따라가게 하는 것 (애그리거트)
// 저장 방식을 모른다. 저장은 유스케이스가 SyncRepository 포트로 한다
public class Sync {

    // 대상 표·칸 이름은 반영할 때 SQL 에 붙는다. 소문자 영문, 숫자, _ 만 받는다 (B2-4)
    private static final Pattern NAME = Pattern.compile("[a-z_][a-z0-9_]*");

    private Long id;                     // 저장해야 생긴다
    private final String sourceTable;    // 예: public.product
    private final String targetTable;    // 예: item
    private final String targetKeyColumn;
    private final List<ColumnMapping> columnMappings;
    private SyncStatus status;

    public Sync(String sourceTable, String targetTable, String targetKeyColumn,
                List<ColumnMapping> columnMappings) {
        checkName(targetTable);
        columnMappings.forEach(mapping -> checkName(mapping.targetColumn()));   // 기본 키 칸도 여기 들어 있다

        // 불변식 2: 칸 매핑은 대상 기본 키를 반드시 채운다. 없으면 대상에서 고치고 지울 행을 찾을 수 없다
        boolean fillsKey = columnMappings.stream()
                .anyMatch(mapping -> mapping.targetColumn().equals(targetKeyColumn));
        if (!fillsKey) {
            throw new IllegalArgumentException("칸 매핑이 대상 기본 키 칸을 채우지 않는다: " + targetKeyColumn);
        }

        this.sourceTable = sourceTable;
        this.targetTable = targetTable;
        this.targetKeyColumn = targetKeyColumn;
        this.columnMappings = List.copyOf(columnMappings);
        this.status = SyncStatus.DRAFT;   // 만들면 시작 전이다
    }

    // 저장소에서 다시 꺼낼 때 쓴다. 이미 있던 동기화라 id 와 상태를 그대로 받는다
    public static Sync restore(Long id, String sourceTable, String targetTable, String targetKeyColumn,
                               List<ColumnMapping> columnMappings, SyncStatus status) {
        Sync sync = new Sync(sourceTable, targetTable, targetKeyColumn, columnMappings);
        sync.id = id;
        sync.status = status;
        return sync;
    }

    private static void checkName(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("대상 이름은 소문자 영문, 숫자, _ 만 쓸 수 있다: " + name);
        }
    }

    public Long getId() { return id; }
    public String getSourceTable() { return sourceTable; }
    public String getTargetTable() { return targetTable; }
    public String getTargetKeyColumn() { return targetKeyColumn; }
    public List<ColumnMapping> getColumnMappings() { return columnMappings; }
    public SyncStatus getStatus() { return status; }
}
