package com.card.learn;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 考研知识点学习卡片系统启动类
 */
@SpringBootApplication
@MapperScan({"com.card.learn.module.*.mapper", "com.card.learn.module.*.*.mapper"})
@EnableAsync
@EnableScheduling
public class CardLearnApplication {

    public static void main(String[] args) {
        SpringApplication.run(CardLearnApplication.class, args);
    }

}