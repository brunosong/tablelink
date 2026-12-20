package com.brunosong.tablelink.database.domain;

// 등록된 DB: 운영자가 접속 정보를 넣어 둔 원본 또는 대상 DB 하나 (애그리거트)
// 주소는 하나다. 앱도 Connect 도 같은 이름으로 붙는다 (로컬은 host.docker.internal)
public class Database {

    private final String name;        // 운영자가 붙인 이름. 예: 운영 원본
    private final DatabaseRole role;
    private final DatabaseKind kind;
    private final String host;        // 예: db.example.com, 로컬은 host.docker.internal
    private final int port;
    private final String dbname;
    private final String username;

    public Database(String name, DatabaseRole role, DatabaseKind kind,
                    String host, int port, String dbname, String username) {
        // 원본은 지금 PostgreSQL 만 받는다. Debezium 커넥터 설정이 DB 종류마다 다르다
        if (role == DatabaseRole.SOURCE && kind != DatabaseKind.POSTGRESQL) {
            throw new IllegalArgumentException("원본은 지금 PostgreSQL 만 등록할 수 있다: " + kind);
        }

        this.name = name;
        this.role = role;
        this.kind = kind;
        this.host = host;
        this.port = port;
        this.dbname = dbname;
        this.username = username;
    }

    public String getName() { return name; }
    public DatabaseRole getRole() { return role; }
    public DatabaseKind getKind() { return kind; }
    public String getHost() { return host; }
    public int getPort() { return port; }
    public String getDbname() { return dbname; }
    public String getUsername() { return username; }
}
