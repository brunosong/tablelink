package com.brunosong.tablelink.database.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// 등록된 DB: 운영자가 접속 정보를 넣어 둔 원본 또는 대상 DB 하나 (애그리거트)
// 주소는 하나다. 앱도 Connect 도 같은 이름으로 붙는다 (로컬은 hosts 의 source-postgres, database.md 1장)
public class Database {

    private Long id;                  // 저장해야 생긴다
    private final String name;        // 운영자가 붙인 이름. 예: 운영 원본
    private final DatabaseRole role;
    private final DatabaseKind kind;
    private final String host;        // 예: db.example.com, 로컬은 source-postgres
    private final int port;
    private final String dbname;
    private final String username;
    private Long registeredBy;        // 등록한 운영자 번호. 로그인이 생기기 전에 등록한 DB 는 null
    private Instant registeredAt;     // 등록한 때. 위와 같다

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

    // 등록할 때 쓴다. 누가 등록했는지 빠지면 등록할 수 없다
    public static Database register(String name, DatabaseRole role, DatabaseKind kind,
                                    String host, int port, String dbname, String username,
                                    Long registeredBy, Instant registeredAt) {
        if (registeredBy == null) {
            throw new IllegalArgumentException("등록하는 운영자를 알 수 없다");
        }
        Database database = new Database(name, role, kind, host, port, dbname, username);
        database.registeredBy = registeredBy;
        database.registeredAt = registeredAt;
        return database;
    }

    // 저장소에서 다시 꺼낼 때 쓴다. 이미 있던 DB 라 id 를 그대로 받는다
    public static Database restore(Long id, String name, DatabaseRole role, DatabaseKind kind,
                                   String host, int port, String dbname, String username,
                                   Long registeredBy, Instant registeredAt) {
        Database database = new Database(name, role, kind, host, port, dbname, username);
        database.id = id;
        database.registeredBy = registeredBy;
        database.registeredAt = registeredAt;
        return database;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public DatabaseRole getRole() { return role; }
    public DatabaseKind getKind() { return kind; }
    public String getHost() { return host; }
    public int getPort() { return port; }
    public String getDbname() { return dbname; }
    public String getUsername() { return username; }
    public Long getRegisteredBy() { return registeredBy; }
    public Instant getRegisteredAt() { return registeredAt; }

    // 연결 시험 판단: 원본은 변경을 잡을 수 있어야 하고, 둘 다 읽을 수 있는 테이블이 있어야 한다 (database.md 4장)
    public ProbeResult judge(DatabaseFacts facts) {
        List<ProbeCheck> checks = new ArrayList<>();
        checks.add(ProbeCheck.pass(ProbeItem.CONNECT));   // 사실을 읽어 왔으면 접속은 된 것이다.

        if (role == DatabaseRole.SOURCE) {
            checks.add("logical".equals(facts.walLevel())
                    ? ProbeCheck.pass(ProbeItem.WAL_LEVEL)
                    : ProbeCheck.fail(ProbeItem.WAL_LEVEL,
                    "지금 " + facts.walLevel() + ". postgresql.conf 에서 logical 로 바꾸고 DB 를 다시 켜야 한다"));
            checks.add(facts.replication()
                    ? ProbeCheck.pass(ProbeItem.REPLICATION)
                    : ProbeCheck.fail(ProbeItem.REPLICATION,
                    "사용자에게 REPLICATION 권한이 없다. 복제 슬롯을 만들 수 없다"));
        }

        // 권한이 없으면 오류 없이 0개로 나온다 (D-2a 실험). 0개면 실패로 본다
        checks.add(facts.readableTables() > 0
                ? ProbeCheck.pass(ProbeItem.TABLES)
                : ProbeCheck.fail(ProbeItem.TABLES,
                "읽을 수 있는 테이블이 없다. 사용자에게 테이블 SELECT 권한을 주거나 테이블을 먼저 만든다"));

        return new ProbeResult(checks);
    }

    // 이름만 쓴 테이블이 들어가는 스키마. Postgres 는 public, MySQL 은 DB 하나가 스키마 하나다
    public String defaultSchema() {
        return kind == DatabaseKind.POSTGRESQL ? "public" : dbname;
    }
}
