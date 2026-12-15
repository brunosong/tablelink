package com.brunosong.tablelink.apply.kafka;

import com.brunosong.tablelink.apply.ChangeRejected;
import com.brunosong.tablelink.apply.domain.NoSyncException;
import com.brunosong.tablelink.apply.domain.RejectedByTargetException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

// 거절 기준 대로 대상에 쓰다 난 에러를 처리한다.
@Configuration
class ErrorHandlerConfig {

    private static final Logger log = LoggerFactory.getLogger(ErrorHandlerConfig.class);

    @Bean
    DefaultErrorHandler errorHandler(ApplicationEventPublisher events, TransactionTemplate tx, JsonMapper jsonMapper) {
        DefaultErrorHandler handler = new DefaultErrorHandler(
                // 다시 하기를 그만둘 때 부른다. 아래 설정으로는 1 의 경우에만 온다
                ((record, exception) -> {
                    String reason = NestedExceptionUtils.getMostSpecificCause(exception).getMessage();

                    // 반영할 때처럼 메시지를 풀어 사람이 읽을 것을 꺼낸다. 여기 오는 메시지는 이미 한 번 풀린 것이다
                    DebeziumMessage message = DebeziumMessage.parse(jsonMapper,
                            String.valueOf(record.key()), String.valueOf(record.value()));
                    log.warn("거절 {} op={} key={}, cause={}", message.sourceTable(), message.op(), message.key(), reason);

                    // 모듈 사이 이벤트는 커밋된 뒤에 전달한다. 트랜잭션 안에서 내보내야 받는 쪽이 불린다.
                    tx.executeWithoutResult(status -> events.publishEvent(new ChangeRejected(
                            record.topic(), record.partition(), record.offset(),
                            String.valueOf(record.key()), String.valueOf(record.value()),
                            message.sourceTable(), message.op(), jsonMapper.writeValueAsString(message.key()),
                            reason, Instant.now())));
                }),
                // 2. 대상 접속 문제와 모르는 에러 : 5초 쉬고 끝없이 다시 한다. 버리지 않는다.
                new FixedBackOff(5_000L, FixedBackOff.UNLIMITED_ATTEMPTS));

        // 1. 다시 해도 안 되는 것 : 행의 값 문제, 동기화가 없음. 바로 그만두고 위의 거절로 보낸다
        handler.addNotRetryableExceptions(RejectedByTargetException.class, NoSyncException.class);
        return handler;
    }

}
