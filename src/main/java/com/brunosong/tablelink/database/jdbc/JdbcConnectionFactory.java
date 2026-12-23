package com.brunosong.tablelink.database.jdbc;

import com.brunosong.tablelink.database.application.port.out.ConnectionFactory;
import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

@Component
class JdbcConnectionFactory implements ConnectionFactory {

    @Override
    public DataSource create(Database database, String password) {
        String address = database.getHost() + ":" + database.getPort() + "/" + database.getDbname();
        String url = database.getKind() == DatabaseKind.MYSQL ? "jdbc:mysql://" + address : "jdbc:postgresql://" + address;
        return DataSourceBuilder.create().url(url).username(database.getUsername()).password(password).build();
    }
}
