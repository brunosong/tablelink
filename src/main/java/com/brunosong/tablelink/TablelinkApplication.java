package com.brunosong.tablelink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling   // @Scheduled 를 돌린다 (sync.scheduling)
public class TablelinkApplication {

    public static void main(String[] args) {
        SpringApplication.run(TablelinkApplication.class, args);
    }
}
