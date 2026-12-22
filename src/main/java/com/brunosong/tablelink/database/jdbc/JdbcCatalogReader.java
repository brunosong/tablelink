package com.brunosong.tablelink.database.jdbc;

import com.brunosong.tablelink.database.ColumnInfo;
import com.brunosong.tablelink.database.TableInfo;
import com.brunosong.tablelink.database.application.port.out.CatalogReader;
import com.brunosong.tablelink.database.domain.CannotConnectException;
import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import org.springframework.stereotype.Component;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// information_schema 로 테이블·컬럼·기본 키를 읽는다. 권한이 있는 테이블만 보인다 (D-2a)
@Component
class JdbcCatalogReader implements CatalogReader {

    // 컬럼 목록. 테이블마다 컬럼 순서대로 나온다
    private static final String COLUMNS = """
            SELECT c.table_schema, c.table_name, c.column_name, c.data_type, c.is_nullable
            FROM information_schema.columns c
            JOIN information_schema.tables t ON t.table_schema = c.table_schema AND t.table_name = c.table_name
            WHERE t.table_type = 'BASE TABLE' AND %s
            ORDER BY c.table_schema, c.table_name, c.ordinal_position""";

    // 기본 키 컬럼. 여기서도 스키마를 거른다. 거르지 않으면 시스템 테이블이 섞인다 (D-4a)
    private static final String PRIMARY_KEYS = """
            SELECT k.table_schema, k.table_name, k.column_name
            FROM information_schema.table_constraints tc
            JOIN information_schema.key_column_usage k
              ON k.constraint_name = tc.constraint_name AND k.table_schema = tc.table_schema
             AND k.table_name = tc.table_name
            WHERE tc.constraint_type = 'PRIMARY KEY' AND %s
            ORDER BY k.table_schema, k.table_name, k.ordinal_position""";

    @Override
    public List<TableInfo> read(Database database, String password) {
        Connection connection;
        try {
            connection = DriverManager.getConnection(
                    JdbcDatabaseProbe.url(database), database.getUsername(), password);
        } catch (SQLException e) {
            throw new CannotConnectException(e.getMessage(), e);
        }

        try (connection) {
            // PostgreSQL 은 시스템 스키마만 빼고, MySQL 은 등록한 DB(스키마) 하나만 본다
            boolean mysql = database.getKind() == DatabaseKind.MYSQL;
            String schemaFilter = mysql ? "%s = ?" : "%s NOT IN ('pg_catalog', 'information_schema')";

            Map<String, List<ColumnInfo>> columns = new LinkedHashMap<>();
            Map<String, List<String>> keys = new LinkedHashMap<>();
            Map<String, String[]> names = new LinkedHashMap<>();   // 키 "schema.table" → [schema, table]

            try (PreparedStatement statement = connection.prepareStatement(
                    COLUMNS.formatted(schemaFilter.formatted("t.table_schema")))) {
                if (mysql) statement.setString(1, database.getDbname());
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        String key = rs.getString(1) + "." + rs.getString(2);
                        names.putIfAbsent(key, new String[]{rs.getString(1), rs.getString(2)});
                        columns.computeIfAbsent(key, k -> new ArrayList<>())
                                .add(new ColumnInfo(rs.getString(3), rs.getString(4), "YES".equals(rs.getString(5))));
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    PRIMARY_KEYS.formatted(schemaFilter.formatted("tc.table_schema")))) {
                if (mysql) statement.setString(1, database.getDbname());
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        keys.computeIfAbsent(rs.getString(1) + "." + rs.getString(2), k -> new ArrayList<>())
                                .add(rs.getString(3));
                    }
                }
            }

            return names.entrySet().stream()
                    .map(entry -> new TableInfo(entry.getValue()[0], entry.getValue()[1],
                            columns.get(entry.getKey()), keys.getOrDefault(entry.getKey(), List.of())))
                    .toList();
        } catch (SQLException e) {
            throw new IllegalStateException("테이블 목록 질의가 실패했다", e);
        }
    }
}
