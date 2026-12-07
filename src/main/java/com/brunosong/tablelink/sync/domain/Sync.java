package com.brunosong.tablelink.sync.domain;

import java.util.List;

// 동기화: 원본 표 하나를, 칸 매핑대로, 대상 표 하나에 계속 따라가게 하는 것
public class Sync {

    private Long id;
    private String sourceTable;        // 예: public.product
    private String targetTable;        // 예: item
    private String targetKeyColumn;    // 대상 기본 키 칸. DB 등록을 만들면 대상 표에서 읽어 온다
    private List<ColumnMapping> columnMappings;
    private SyncStatus status;

    public Sync(String sourceTable, String targetTable, String targetKeyColumn,
                List<ColumnMapping> columnMappings) {
        // 불변식 2: 칸 매핑은 대상 기본 키를 반드시 채운다. 없으면 대상에서 고치고 지울 행을 찾을 수 없다
        boolean fillsKey = columnMappings.stream()
                .anyMatch(mapping -> mapping.targetColumn().equals(targetKeyColumn));
        if (!fillsKey) {
            throw new IllegalArgumentException("칸 매핑이 대상 기본 키 칸을 채우지 않는다: " + targetKeyColumn);
        }

        this.sourceTable = sourceTable;
        this.targetTable = targetTable;
        this.targetKeyColumn = targetKeyColumn;
        this.columnMappings = List.copyOf(columnMappings);   // 밖에서 받은 목록을 나중에 고쳐도 영향받지 않게 복사한다
        this.status = SyncStatus.DRAFT;                      // 만들면 시작 전이다
    }
}
