package com.brunosong.tablelink.apply.listener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

// 거절 기준 대로 대상에 쓰다 난 에러를 처리한다.
@Configuration
public class ErrorHandlerConfig {

    private static final Logger log = LoggerFactory.getLogger(ErrorHandlerConfig.class);

    @Bean
    DefaultErrorHandler errorHandler() {
        DefaultErrorHandler handler = new DefaultErrorHandler(
                // 다시 하기를 그만둘 때 부른다. 아래 설정으로는 1 행의 값 문제일 때만 온다
                ((consumerRecord, exception) ->
                        log.warn("거절 key={}, cause={}", consumerRecord.key(), exception.getMessage())),
                // 2. 대상 접속 문제와 모르는 에러 : 5초 쉬고 끝없이 다시 한다. 버리지 않는다.
                new FixedBackOff(5_000L, FixedBackOff.UNLIMITED_ATTEMPTS));

        // 1. 행의 값 문제 : 다시 해도 안 되니 바로 그만두고 위의 로그로 보낸다.
        handler.addNotRetryableExceptions(DataIntegrityViolationException.class);
        return handler;
    }

}
