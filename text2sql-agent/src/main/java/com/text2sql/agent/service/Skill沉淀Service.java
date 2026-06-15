package com.text2sql.agent.service;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.text2sql.agent.entity.SkillRepository;
import com.text2sql.agent.mapper.SkillRepositoryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 技能沉淀服务 - 成功SQL模式的存储和复用
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Skill沉淀Service extends ServiceImpl<SkillRepositoryMapper, SkillRepository> {
    
    @Value("${qdrant.host:localhost}")
    private String qdrantHost;
    
    @Value("${qdrant.port:6333}")
    private int qdrantPort;
    
    @Value("${embedding.dimensions:1152}")
    private int vectorSize;
    
    private static final String SKILL_COLLECTION_NAME = "text2sql-skills";
    
    private final EmbeddingService embeddingService;
    private final OkHttpClient qdrantHttpClient;
    
    private String qdrantBaseUrl;
    
    @PostConstruct
    public void init() {
        qdrantBaseUrl = String.format("http://%s:%d", qdrantHost, qdrantPort);
        createSkillCollectionIfNotExists();
    }
    
    /**
     * 创建技能collection
     */
    private void createSkillCollectionIfNotExists() {
        try {
            log.info("检查技能collection: {}/collections/{}", qdrantBaseUrl, SKILL_COLLECTION_NAME);
            
            Request request = new Request.Builder()
                    .url(qdrantBaseUrl + "/collections/" + SKILL_COLLECTION_NAME)
                    .get()
                    .build();
            
            try (Response response = qdrantHttpClient.newCall(request).execute()) {
                log.debug("Qdrant响应状态码: {}", response.code());
                
                if (response.code() == 404) {
                    log.info("技能collection不存在，开始创建...");
                    
                    String createBody = JSON.toJSONString(Map.of(
                            "vectors", Map.of(
                                    "size", vectorSize,
                                    "distance", "Cosine"
                            )
                    ));
                    
                    Request createRequest = new Request.Builder()
                            .url(qdrantBaseUrl + "/collections/" + SKILL_COLLECTION_NAME)
                            .put(RequestBody.create(createBody, MediaType.parse("application/json")))
                            .build();
                    
                    try (Response createResponse = qdrantHttpClient.newCall(createRequest).execute()) {
                        String responseBody = createResponse.body().string();
                        log.debug("创建响应: code={}, body={}", createResponse.code(), responseBody);
                        
                        if (createResponse.isSuccessful()) {
                            log.info("成功创建技能collection: {}, vectorSize={}", SKILL_COLLECTION_NAME, vectorSize);
                        } else {
                            log.error("创建技能collection失败: code={}, body={}", createResponse.code(), responseBody);
                        }
                    }
                } else if (response.isSuccessful()) {
                    log.info("技能collection已存在: {}", SKILL_COLLECTION_NAME);
                } else {
                    log.warn("检查技能collection异常: code={}", response.code());
                }
            }
        } catch (Exception e) {
            log.error("创建技能collection失败: {} - {}", e.getClass().getName(), e.getMessage(), e);
        }
    }
    
    /**
     * 记录成功的SQL模式
     */
    public void recordSuccess(String query, String sql, Long datasourceId, List<String> tablesUsed) {
        log.info("记录成功SQL模式: query={}", query);
        
        SkillRepository existing = findSimilarSkill(query, datasourceId);
        
        if (existing != null) {
            existing.setSuccessCount(existing.getSuccessCount() + 1);
            existing.setSuccessRate(calculateSuccessRate(
                    existing.getSuccessCount() + 1, existing.getFailureCount()));
            existing.setGeneratedSql(sql);
            existing.setUpdatedAt(LocalDateTime.now());
            
            // 如果没有向量化ID或者向量化失败，重新尝试向量化
            if (existing.getVectorId() == null && embeddingService.isAvailable()) {
                float[] vector = embeddingService.embed(query);
                if (vector != null) {
                    String vectorId = UUID.randomUUID().toString();
                    boolean stored = storeSkillToQdrant(vectorId, vector, existing.getId(), query, datasourceId);
                    if (stored) {
                        existing.setVectorId(vectorId);
                        log.info("技能向量化成功: vectorId={}", vectorId);
                    } else {
                        log.warn("技能向量化失败，不设置vectorId");
                    }
                }
            }
            
            updateById(existing);
        } else {
            SkillRepository skill = new SkillRepository();
            skill.setSkillName("SQL模式: " + query.substring(0, Math.min(50, query.length())));
            skill.setSkillType("SQL_PATTERN");
            skill.setDescription("用户查询: " + query);
            skill.setQuery(query);
            skill.setGeneratedSql(sql);
            skill.setSkillContent(buildSkillContent(query, sql, tablesUsed));
            skill.setDatasourceId(datasourceId);
            skill.setSuccessCount(1);
            skill.setFailureCount(0);
            skill.setSuccessRate(BigDecimal.ONE);
            skill.setStatus(1);
            skill.setCreatedBy(1L);
            skill.setCreatedAt(LocalDateTime.now());
            skill.setUpdatedAt(LocalDateTime.now());
            save(skill);
            
            if (embeddingService.isAvailable()) {
                float[] vector = embeddingService.embed(query);
                if (vector != null) {
                    String vectorId = UUID.randomUUID().toString();
                    boolean stored = storeSkillToQdrant(vectorId, vector, skill.getId(), query, datasourceId);
                    if (stored) {
                        skill.setVectorId(vectorId);
                        updateById(skill);
                        log.info("技能向量化成功: vectorId={}", vectorId);
                    } else {
                        log.warn("技能向量化失败，不设置vectorId，下次查询时会重试");
                    }
                }
            }
        }
        
        log.info("SQL模式记录完成");
    }
    
    /**
     * 记录失败的SQL模式
     */
    public void recordFailure(String query, String sql, Long datasourceId, String error) {
        log.info("记录失败SQL模式: query={}, error={}", query, error);
        
        SkillRepository existing = findSimilarSkill(query, datasourceId);
        
        if (existing != null) {
            existing.setFailureCount(existing.getFailureCount() + 1);
            existing.setSuccessRate(calculateSuccessRate(
                    existing.getSuccessCount(), existing.getFailureCount() + 1));
            existing.setUpdatedAt(LocalDateTime.now());
            updateById(existing);
        }
    }
    
    /**
     * 查找相似技能
     */
    public SkillRepository findSimilarSkill(String query, Long datasourceId) {
        log.info(">>> findSimilarSkill: query={}, datasourceId={}", query, datasourceId);
        
        // 精确匹配
        SkillRepository exact = getOne(new LambdaQueryWrapper<SkillRepository>()
                .eq(SkillRepository::getDatasourceId, datasourceId)
                .eq(SkillRepository::getQuery, query)
                .eq(SkillRepository::getStatus, 1));
        
        if (exact != null) {
            log.info(">>> findSimilarSkill 精确匹配成功: id={}, query={}, vectorId={}", 
                    exact.getId(), exact.getQuery(), exact.getVectorId());
            return exact;
        }
        
        log.info(">>> findSimilarSkill 精确匹配失败，尝试语义搜索");
        
        // 语义匹配（向量检索）
        if (embeddingService.isAvailable()) {
            float[] queryVector = embeddingService.embed(query);
            if (queryVector != null) {
                SkillRepository semantic = semanticSearch(queryVector, datasourceId);
                if (semantic != null) {
                    log.info(">>> findSimilarSkill 语义搜索成功: id={}", semantic.getId());
                    return semantic;
                }
            }
        }
        
        log.info(">>> findSimilarSkill 未找到相似技能");
        return null;
    }
    
    /**
     * 语义搜索
     */
    private SkillRepository semanticSearch(float[] queryVector, Long datasourceId) {
        try {
            List<Float> vectorList = new ArrayList<>();
            for (float v : queryVector) {
                vectorList.add(v);
            }
            
            Map<String, Object> searchRequest = new HashMap<>();
            searchRequest.put("vector", vectorList);
            searchRequest.put("limit", 1);
            searchRequest.put("with_payload", true);
            searchRequest.put("filter", Map.of(
                    "must", List.of(
                            Map.of("key", "datasource_id",
                                    "match", Map.of("value", datasourceId))
                    )
            ));
            
            String body = JSON.toJSONString(searchRequest);
            
            Request request = new Request.Builder()
                    .url(qdrantBaseUrl + "/collections/" + SKILL_COLLECTION_NAME + "/points/search")
                    .post(RequestBody.create(body, MediaType.parse("application/json")))
                    .build();
            
            try (Response response = qdrantHttpClient.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    String responseBody = response.body().string();
                    Map<String, Object> jsonResponse = JSON.parseObject(responseBody, Map.class);
                    List<Map<String, Object>> resultArray = (List<Map<String, Object>>) jsonResponse.get("result");
                    
                    if (!resultArray.isEmpty()) {
                        Map<String, Object> item = resultArray.get(0);
                        double score = (Double) item.get("score");
                        
                        if (score >= 0.8) {
                            Map<String, Object> payload = (Map<String, Object>) item.get("payload");
                            Long skillId = ((Number) payload.get("skill_id")).longValue();
                            return getById(skillId);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("技能语义搜索失败: {}", e.getMessage());
        }
        
        return null;
    }
    
    /**
     * 存储技能向量到Qdrant
     * @return 是否存储成功
     */
    private boolean storeSkillToQdrant(String vectorId, float[] vector, Long skillId, String query, Long datasourceId) {
        try {
            List<Float> vectorList = new ArrayList<>();
            for (float v : vector) {
                vectorList.add(v);
            }
            
            Map<String, Object> point = new HashMap<>();
            point.put("id", vectorId);
            point.put("vector", vectorList);
            point.put("payload", Map.of(
                    "skill_id", skillId,
                    "query", query,
                    "datasource_id", datasourceId
            ));
            
            String body = JSON.toJSONString(Map.of("points", List.of(point)));
            
            Request request = new Request.Builder()
                    .url(qdrantBaseUrl + "/collections/" + SKILL_COLLECTION_NAME + "/points")
                    .put(RequestBody.create(body, MediaType.parse("application/json")))
                    .build();
            
            try (Response response = qdrantHttpClient.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    log.debug("存储技能向量到Qdrant: vectorId={}", vectorId);
                    return true;
                } else {
                    String errorBody = response.body().string();
                    log.error("存储技能向量失败: code={}, body={}", response.code(), errorBody);
                    
                    // 如果是collection不存在，尝试重新创建
                    if (errorBody.contains("doesn't exist")) {
                        log.info("尝试重新创建技能collection: {}", SKILL_COLLECTION_NAME);
                        createSkillCollectionIfNotExists();
                        
                        // 重试存储
                        try (Response retryResponse = qdrantHttpClient.newCall(request).execute()) {
                            if (retryResponse.isSuccessful()) {
                                log.info("重试存储技能向量成功: vectorId={}", vectorId);
                                return true;
                            } else {
                                log.error("重试存储技能向量仍然失败: {}", retryResponse.body().string());
                            }
                        }
                    }
                    return false;
                }
            }
        } catch (Exception e) {
            log.error("存储技能向量异常: {} - {}", e.getClass().getName(), e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 获取高成功率的技能
     */
    public List<SkillRepository> getHighSuccessRateSkills(Long datasourceId, double minSuccessRate) {
        return list(new LambdaQueryWrapper<SkillRepository>()
                .eq(SkillRepository::getDatasourceId, datasourceId)
                .eq(SkillRepository::getStatus, 1)
                .ge(SkillRepository::getSuccessRate, minSuccessRate)
                .orderByDesc(SkillRepository::getSuccessRate));
    }
    
    /**
     * 构建技能内容
     */
    private String buildSkillContent(String query, String sql, List<String> tablesUsed) {
        StringBuilder sb = new StringBuilder();
        sb.append("# SQL模式\n\n");
        sb.append("## 用户查询\n");
        sb.append(query).append("\n\n");
        sb.append("## 生成的SQL\n");
        sb.append("```sql\n").append(sql).append("\n```\n\n");
        sb.append("## 使用的表\n");
        for (String table : tablesUsed) {
            sb.append("- ").append(table).append("\n");
        }
        return sb.toString();
    }
    
    /**
     * 计算成功率
     */
    private BigDecimal calculateSuccessRate(int success, int failure) {
        int total = success + failure;
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(success)
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }
}
