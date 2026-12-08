package com.brunosong.tablelink.apply.application;

import com.brunosong.tablelink.apply.domain.Change;
import com.brunosong.tablelink.apply.domain.TargetTable;
import org.springframework.stereotype.Service;

@Service
class ApplyChangeService implements ApplyChange {

    private final TargetTable targetTable;

    ApplyChangeService(TargetTable targetTable) {
        this.targetTable = targetTable;
    }

    @Override
    public void apply(Change change) {
        switch (change.kind()) {
            case UPSERT -> targetTable.upsert(change.row());
            case DELETE -> targetTable.delete(change.key());
        }
    }
}
