package com.brunosong.tablelink.database.persistence;

import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import jakarta.persistence.*;

import java.time.Instant;

// 등록된 DB 를 앱 DB 테이블(registered_database) 모양으로 옮긴 것. 도메인 Database 와 옮겨 담는다
// 테이블 모양: V7__create_registered_database.sql
@Entity
@Table(name = "registered_database")
class DatabaseJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id 는 DB 가 매긴다
    private Long id;
    private String name;

    @Enumerated(EnumType.STRING)   // 테이블에는 SOURCE 같은 이름으로 적는다
    private DatabaseRole role;

    @Enumerated(EnumType.STRING)
    private DatabaseKind kind;

    private String host;
    private int port;
    private String dbname;
    private String username;
    private Long registeredBy;      // V12. 로그인이 생기기 전에 등록한 DB 는 null
    private Instant registeredAt;

    protected DatabaseJpaEntity() {
        // JPA 가 DB 에서 읽어 올 때 쓴다
    }

    static DatabaseJpaEntity from(Database database) {
        DatabaseJpaEntity entity = new DatabaseJpaEntity();
        entity.id = database.getId();
        entity.name = database.getName();
        entity.role = database.getRole();
        entity.kind = database.getKind();
        entity.host = database.getHost();
        entity.port = database.getPort();
        entity.dbname = database.getDbname();
        entity.username = database.getUsername();
        entity.registeredBy = database.getRegisteredBy();
        entity.registeredAt = database.getRegisteredAt();
        return entity;
    }

    Database toDomain() {
        return Database.restore(id, name, role, kind, host, port, dbname, username,
                registeredBy, registeredAt);
    }
}