package com.brunosong.tablelink.operator.application.service;

import com.brunosong.tablelink.operator.application.port.out.OperatorRepository;
import com.brunosong.tablelink.operator.application.port.out.PasswordHasher;
import com.brunosong.tablelink.operator.domain.Operator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RegisterOperatorServiceTest {

    // 확인하는 것: 저장소에는 비밀번호 원문이 아니라 해시가 간다
    // 원문이 저장돼도 화면은 멀쩡해 보여서, 눈으로는 알아채기 어렵다
    @Test
    void 비밀번호는_해시로_저장한다() {
        // 준비 : 진짜 DB 와 bcrypt 대신 가짜 둘을 끼운다
        FakeOperatorRepository repository = new FakeOperatorRepository();
        RegisterOperatorService service = new RegisterOperatorService(repository, new FakePasswordHasher());

        // 실행
        service.register("김운영", "kim", "password1");

        // 확인 : 저장소가 받은 것은 가짜 해시다
        assertEquals("해시(password1)", repository.saved.getFirst().getPasswordHash());
    }

    // 가짜 해시: 바뀐 것을 알아볼 수 있게 감싸기만 한다
    static class FakePasswordHasher implements PasswordHasher {
        @Override
        public String hash(String password) {
            return "해시(" + password + ")";
        }
    }

    // 가짜 저장소: 저장하라고 받은 운영자를 목록에 담기만 한다
    static class FakeOperatorRepository implements OperatorRepository {
        final List<Operator> saved = new ArrayList<>();

        @Override
        public Operator save(Operator operator) {
            saved.add(operator);
            return operator;
        }

        @Override
        public boolean existsByLoginId(String loginId) {
            return false;   // 겹치는 아이디가 없다
        }

        @Override
        public Optional<Operator> findByLoginId(String loginId) {
            return Optional.empty();   // 이 테스트에서는 쓰지 않는다
        }

        @Override
        public boolean existsAny() {
            return false;   // 이 테스트에서는 쓰지 않는다
        }

        @Override
        public List<Operator> findAll() {
            return saved;   // 이 테스트에서는 쓰지 않는다
        }
    }
}
