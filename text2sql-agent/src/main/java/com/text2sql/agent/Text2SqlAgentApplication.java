package com.text2sql.agent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Text2SQL Agent 应用入口
 */
@SpringBootApplication
@MapperScan("com.text2sql.agent.mapper")
@EnableTransactionManagement
public class Text2SqlAgentApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(Text2SqlAgentApplication.class, args);
    }
}
