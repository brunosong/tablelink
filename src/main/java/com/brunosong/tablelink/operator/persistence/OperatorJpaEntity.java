package com.brunosong.tablelink.operator.persistence;

import com.brunosong.tablelink.operator.domain.Operator;
import jakarta.persistence.*;

import java.time.Instant;

// 운영자를 앱 DB 테이블(operator) 모양으로 옮긴 것. 도메인 Operator 와 옮겨 담는다
// 테이블 모양: V11__create_operator.sql
@Entity
@Table(name = "operator")
class OperatorJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id 는 DB 가 매긴다
    private Long id;
    private String name;
    private String loginId;
    private String passwordHash;
    private Instant registeredAt;

    protected OperatorJpaEntity() {
        // JPA 가 DB 에서 읽어 올 때 쓴다
    }

    static OperatorJpaEntity from(Operator operator) {
        OperatorJpaEntity entity = new OperatorJpaEntity();
        entity.id = operator.getId();
        entity.name = operator.getName();
        entity.loginId = operator.getLoginId();
        entity.passwordHash = operator.getPasswordHash();
        entity.registeredAt = operator.getRegisteredAt();
        return entity;
    }

    Operator toDomain() {
        return Operator.restore(id, name, loginId, passwordHash, registeredAt);
    }
}
