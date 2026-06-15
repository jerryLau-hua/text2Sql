package com.text2sql.agent.config;

import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Qdrant配置 - 使用HTTP REST API
 */
@Slf4j
@Configuration
public class QdrantConfig {
    
    @Value("${qdrant.host:localhost}")
    private String qdrantHost;
    
    @Value("${qdrant.port:6333}")
    private int qdrantPort;
    
    @Bean
    public OkHttpClient qdrantHttpClient() {
        log.info("初始化Qdrant HTTP客户端: {}:{}", qdrantHost, qdrantPort);
        
        return new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(10))
                .readTimeout(Duration.ofSeconds(30))
                .writeTimeout(Duration.ofSeconds(30))
                .build();
    }
    
    @Bean
    public String qdrantBaseUrl() {
        return String.format("http://%s:%d", qdrantHost, qdrantPort);
    }
}
