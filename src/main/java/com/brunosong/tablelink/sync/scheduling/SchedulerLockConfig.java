package com.brunosong.tablelink.sync.scheduling;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;

// @SchedulerLock 을 켜고, 잠금을 앱 DB 의 shedlock 테이블(V10)에 건다
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT1M")
class SchedulerLockConfig {

    @Bean
    LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .usingDbTime()   // 앱마다 시계가 조금씩 달라도, DB 의 시계 하나로 잰다
                // 기본은 호스트 이름이다. 같은 PC 에 띄운 두 앱을 가르려고 "pid@호스트" 로 적는다
                .withLockedByValue(ManagementFactory.getRuntimeMXBean().getName())
                .build());
    }

}
