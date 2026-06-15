package com.text2sql.agent.service;

import com.alibaba.dashscope.embeddings.MultiModalEmbedding;
import com.alibaba.dashscope.embeddings.MultiModalEmbeddingItemBase;
import com.alibaba.dashscope.embeddings.MultiModalEmbeddingItemText;
import com.alibaba.dashscope.embeddings.MultiModalEmbeddingParam;
import com.alibaba.dashscope.embeddings.MultiModalEmbeddingResult;
import com.alibaba.dashscope.embeddings.MultiModalEmbeddingResultItem;
import com.alibaba.dashscope.exception.ApiException;
import com.alibaba.dashscope.exception.NoApiKeyException;
import com.alibaba.dashscope.exception.UploadFileException;
import com.alibaba.dashscope.utils.Constants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Embedding服务
 * 
 * 支持两种模式：
 * 1. DashScope原生API - 用于多模态模型（如tongyi-embedding-vision-plus）
 * 2. OpenAI兼容API - 用于普通模型（如text-embedding-v3）
 */
@Slf4j
@Service
public class EmbeddingService {
    
    @Value("${embedding.api-key:}")
    private String apiKey;
    
    @Value("${embedding.base-url:https://dashscope.aliyuncs.com/compatible-mode/v1}")
    private String baseUrl;
    
    @Value("${embedding.model:tongyi-embedding-vision-plus-2026-03-06}")
    private String modelName;
    
    @Value("${embedding.dimensions:1152}")
    private int dimensions;
    
    private boolean available = false;
    private boolean useDashScopeNativeApi = false;
    
    @PostConstruct
    public void init() {
        log.info("初始化Embedding服务: model={}, baseUrl={}, dimensions={}", modelName, baseUrl, dimensions);
        
        if (apiKey == null || apiKey.isEmpty()) {
            log.warn("Embedding API Key未配置，向量化功能将不可用");
            return;
        }
        
        // 设置DashScope API Key
        Constants.apiKey = apiKey;
        
        // 判断是否需要使用DashScope原生API
        if (modelName.contains("vision") || modelName.contains("multi")) {
            useDashScopeNativeApi = true;
            log.info("检测到多模态模型，使用DashScope原生API");
        } else {
            log.info("使用OpenAI兼容API");
        }
        
        available = true;
        log.info("Embedding服务初始化成功");
    }
    
    /**
     * 单文本向量化
     */
    public float[] embed(String text) {
        if (!available) {
            log.warn("Embedding服务不可用");
            return null;
        }
        
        try {
            if (useDashScopeNativeApi) {
                return embedWithDashScopeNative(text);
            } else {
                return embedWithDashScopeNative(text); // 统一使用DashScope原生API
            }
        } catch (Exception e) {
            log.error("文本向量化失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 批量文本向量化
     */
    public List<float[]> embedBatch(List<String> texts) {
        if (!available) {
            log.warn("Embedding服务不可用");
            return null;
        }
        
        try {
            List<float[]> vectors = new ArrayList<>();
            for (String text : texts) {
                float[] vector = embed(text);
                if (vector != null) {
                    vectors.add(vector);
                }
            }
            
            log.debug("批量向量化成功: batchSize={}, resultCount={}", texts.size(), vectors.size());
            return vectors;
            
        } catch (Exception e) {
            log.error("批量向量化失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 使用DashScope原生API进行向量化
     */
    private float[] embedWithDashScopeNative(String text) throws ApiException, NoApiKeyException, UploadFileException {
        MultiModalEmbeddingItemText textContent = new MultiModalEmbeddingItemText(text);
        List<MultiModalEmbeddingItemBase> contents = Arrays.asList(textContent);
        
        MultiModalEmbeddingParam param = MultiModalEmbeddingParam.builder()
                .model(modelName)
                .contents(contents)
                .build();
        
        MultiModalEmbedding multiModalEmbedding = new MultiModalEmbedding();
        MultiModalEmbeddingResult result = multiModalEmbedding.call(param);
        
        List<MultiModalEmbeddingResultItem> embeddings = result.getOutput().getEmbeddings();
        if (embeddings != null && !embeddings.isEmpty()) {
            List<Double> embedding = embeddings.get(0).getEmbedding();
            float[] vector = new float[embedding.size()];
            for (int i = 0; i < embedding.size(); i++) {
                vector[i] = embedding.get(i).floatValue();
            }
            
            log.debug("DashScope原生API向量化成功: vectorSize={}", vector.length);
            return vector;
        }
        
        return null;
    }
    
    /**
     * 检查服务是否可用
     */
    public boolean isAvailable() {
        return available;
    }
}
