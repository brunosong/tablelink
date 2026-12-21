package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.application.port.in.FindDatabases;
import com.brunosong.tablelink.database.application.port.out.DatabaseRepository;
import com.brunosong.tablelink.database.domain.Database;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
class FindDatabasesService implements FindDatabases {

    private final DatabaseRepository databaseRepository;

    FindDatabasesService(DatabaseRepository databaseRepository) {
        this.databaseRepository = databaseRepository;
    }

    @Override
    public List<Database> findAll() {
        return databaseRepository.findAll();
    }
}
