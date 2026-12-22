package com.brunosong.tablelink.database.jdbc;

import com.brunosong.tablelink.database.application.port.out.DatabaseProbe;
import com.brunosong.tablelink.database.domain.CannotConnectException;
import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseFacts;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

@Component
class JdbcDatabaseProbe implements DatabaseProbe {

    // 권한이 있는 테이블만 보인다. 권한이 없으면 오류 없이 0 이다 (D-2a)
    private static final String POSTGRES_TABLES = """
            SELECT count(*) FROM information_schema.tables
            WHERE table_schema NOT IN ('pg_catalog', 'information_schema') AND table_type = 'BASE TABLE'""";
    private static final String MYSQL_TABLES = """
            SELECT count(*) FROM information_schema.tables
            WHERE table_schema = ? AND table_type = 'BASE TABLE'""";

    @Override
    public DatabaseFacts read(Database database, String password) {
        // 시험은 가끔 한 번이라 풀 없이 열고 닫는다. 붙는 데서 난 오류만 "접속 실패"다
        Connection connection;
        try {
            connection = DriverManager.getConnection(url(database), database.getUsername(), password);
        } catch (SQLException e) {
            throw new CannotConnectException(e.getMessage(), e);
        }

        try (connection) {
            if (database.getKind() == DatabaseKind.MYSQL) {
                return new DatabaseFacts(null, false, count(connection, MYSQL_TABLES, database.getDbname()));
            }
            return new DatabaseFacts(
                    text(connection, "SHOW wal_level"),
                    // 슈퍼유저는 REPLICATION 표시가 없어도 슬롯을 만들 수 있다
                    bool(connection, "SELECT rolsuper OR rolreplication FROM pg_roles WHERE rolname = current_user"),
                    count(connection, POSTGRES_TABLES));
        } catch (SQLException e) {
            // 붙은 뒤 질의가 실패한 것은 시험 결과가 아니라 고장이다
            throw new IllegalStateException("연결 시험 질의가 실패했다", e);
        }
    }

    // 주소가 틀렸을 때 오래 기다리지 않게 5초에서 끊는다 (단위가 드라이버마다 다르다)
    // JdbcCatalogReader 도 같은 주소를 쓴다
    static String url(Database database) {
        String address = database.getHost() + ":" + database.getPort() + "/" + database.getDbname();
        return database.getKind() == DatabaseKind.MYSQL
                ? "jdbc:mysql://" + address + "?connectTimeout=5000"
                : "jdbc:postgresql://" + address + "?connectTimeout=5";
    }

    private static String text(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            rs.next();
            return rs.getString(1);
        }
    }

    private static boolean bool(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            rs.next();
            return rs.getBoolean(1);
        }
    }

    private static int count(Connection connection, String sql, String... params) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                statement.setString(i + 1, params[i]);
            }
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
