package com.brunosong.tablelink.sync.domain;

import com.brunosong.tablelink.sync.ColumnMapping;
import jakarta.persistence.*;

import java.util.List;

// 동기화: 원본 표 하나를, 칸 매핑대로, 대상 표 하나에 계속 따라가게 하는 것
@Entity
@Table(name = "sync")
public class Sync {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id 는 DB 가 매긴다
    private Long id;
    private String sourceTable;
    private String targetTable;
    private String targetKeyColumn;

    // 칸 매핑은 따로 id가 없는 값 목록이다. sync_column_mapping 표에 sync_id 로 묶어 둔다.
    @ElementCollection
    @CollectionTable(name = "sync_column_mapping", joinColumns = @JoinColumn(name = "sync_id"))
    private List<ColumnMapping> columnMappings;

    @Enumerated(EnumType.STRING)   // 표에는 DRAFT 같은 이름으로 적는다. 순서 번호로 적으면 상태를 끼워 넣을 때 뜻이 바뀐다
    private SyncStatus status;

    protected Sync() {
        // JPA 가 DB 에서 읽어 올 때 쓴다
    }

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

    public Long getId() {
        return id;
    }

    public String getTargetTable() {
        return targetTable;
    }

    public String getTargetKeyColumn() {
        return targetKeyColumn;
    }

    public List<ColumnMapping> getColumnMappings() {
        return columnMappings;
    }
}
