package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.application.port.in.DatabaseOverview;
import com.brunosong.tablelink.database.application.port.in.FindDatabases;
import com.brunosong.tablelink.database.application.port.out.DatabaseRepository;
import com.brunosong.tablelink.operator.OperatorNames;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
class FindDatabasesService implements FindDatabases {

    private final DatabaseRepository databaseRepository;
    private final OperatorNames operatorNames;

    FindDatabasesService(DatabaseRepository databaseRepository, OperatorNames operatorNames) {
        this.databaseRepository = databaseRepository;
        this.operatorNames = operatorNames;
    }

    @Override
    public List<DatabaseOverview> findAll() {
        Map<Long, String> names = operatorNames.findAll();
        return databaseRepository.findAll().stream()
                .map(database -> new DatabaseOverview(database, names.get(database.getRegisteredBy())))
                .toList();
    }
}
