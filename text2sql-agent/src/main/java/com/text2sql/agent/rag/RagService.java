package com.text2sql.agent.rag;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.text2sql.agent.entity.ColumnSchema;
import com.text2sql.agent.entity.TableSchema;
import com.text2sql.agent.mapper.TableSchemaMapper;
import com.text2sql.agent.service.EmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * RAG服务 - 负责Schema检索
 * 
 * 使用Qdrant HTTP REST API
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagService {
    
    @Value("${qdrant.collection-name:text2sql-schema}")
    private String collectionName;
    
    @Value("${qdrant.vector-size:1152}")
    private int vectorSize;
    
    @Value("${app.rag.vector-weight:0.7}")
    private double vectorWeight;
    
    @Value("${app.rag.keyword-weight:0.3}")
    private double keywordWeight;
    
    @Value("${app.rag.similarity-threshold:0.6}")
    private double similarityThreshold;
    
    @Value("${app.rag.top-k:5}")
    private int topK;
    
    private final TableSchemaMapper tableSchemaMapper;
    private final JdbcTemplate jdbcTemplate;
    private final EmbeddingService embeddingService;
    private final OkHttpClient qdrantHttpClient;
    private final String qdrantBaseUrl;
    
    @PostConstruct
    public void init() {
        log.info("初始化RAG服务: qdrant={}, collection={}, vectorSize={}", qdrantBaseUrl, collectionName, vectorSize);
        createCollectionIfNotExists();
    }
    
    /**
     * 创建collection（如果不存在）
     */
    private void createCollectionIfNotExists() {
        try {
            // 检查collection是否存在
            Request request = new Request.Builder()
                    .url(qdrantBaseUrl + "/collections/" + collectionName)
                    .get()
                    .build();
            
            log.debug("检查Qdrant collection是否存在: {}/collections/{}", qdrantBaseUrl, collectionName);
            
            try (Response response = qdrantHttpClient.newCall(request).execute()) {
                log.debug("Qdrant响应状态码: {}", response.code());
                
                if (response.code() == 404) {
                    log.info("Collection {} 不存在，开始创建...", collectionName);
                    // 创建collection
                    String createBody = JSON.toJSONString(Map.of(
                            "vectors", Map.of(
                                    "size", vectorSize,
                                    "distance", "Cosine"
                            )
                    ));
                    
                    log.debug("创建collection请求体: {}", createBody);
                    
                    Request createRequest = new Request.Builder()
                            .url(qdrantBaseUrl + "/collections/" + collectionName)
                            .put(RequestBody.create(createBody, MediaType.parse("application/json")))
                            .build();
                    
                    try (Response createResponse = qdrantHttpClient.newCall(createRequest).execute()) {
                        String responseBody = createResponse.body().string();
                        log.debug("创建collection响应: code={}, body={}", createResponse.code(), responseBody);
                        
                        if (createResponse.isSuccessful()) {
                            log.info("成功创建Qdrant collection: {}, vectorSize={}", collectionName, vectorSize);
                        } else {
                            log.error("创建Qdrant collection失败: code={}, body={}", createResponse.code(), responseBody);
                        }
                    }
                } else if (response.isSuccessful()) {
                    String responseBody = response.body().string();
                    log.info("Qdrant collection已存在: {}, response={}", collectionName, responseBody);
                } else {
                    log.warn("检查Qdrant collection异常: code={}, body={}", response.code(), response.body().string());
                }
            }
        } catch (Exception e) {
            log.error("初始化Qdrant失败: {} - {}", e.getClass().getName(), e.getMessage(), e);
        }
    }
    
    /**
     * 索引Schema
     */
    public void indexSchema(TableSchema table, List<ColumnSchema> columns) {
        log.info("索引Schema: {}", table.getTableName());
        
        String description = buildSchemaDescription(table, columns);
        table.setSchemaDescription(description);
        table.setSyncStatus(1);
        tableSchemaMapper.updateById(table);
        
        // 向量化并存储到Qdrant
        if (embeddingService.isAvailable()) {
            float[] vector = embeddingService.embed(description);
            if (vector != null) {
                String vectorId = UUID.randomUUID().toString();
                storeToQdrant(vectorId, vector, table.getId(), table.getTableName(), 
                        table.getDatasourceId(), description);
                
                table.setVectorId(vectorId);
                tableSchemaMapper.updateById(table);
                
                log.info("Schema向量化完成: {}, vectorId={}", table.getTableName(), vectorId);
            }
        } else {
            log.warn("Embedding服务不可用，跳过向量化: {}", table.getTableName());
        }
    }
    
    /**
     * 检索相似Schema
     */
    public List<SchemaSearchResult> search(String query, Long datasourceId) {
        log.info("检索Schema: query={}, datasourceId={}", query, datasourceId);
        
        if (embeddingService.isAvailable()) {
            float[] queryVector = embeddingService.embed(query);
            if (queryVector != null) {
                List<SchemaSearchResult> vectorResults = searchFromQdrant(queryVector, datasourceId, topK);
                vectorResults.removeIf(r -> r.getScore() < similarityThreshold);
                
                if (!vectorResults.isEmpty()) {
                    return vectorResults;
                }
            }
        }
        
        return keywordSearch(query, datasourceId);
    }
    
    /**
     * 混合检索
     */
    public List<SchemaSearchResult> hybridSearch(String query, Long datasourceId) {
        log.info("混合检索: query={}", query);
        
        List<SchemaSearchResult> vectorResults = new ArrayList<>();
        List<SchemaSearchResult> keywordResults = keywordSearch(query, datasourceId);
        
        if (embeddingService.isAvailable()) {
            float[] queryVector = embeddingService.embed(query);
            if (queryVector != null) {
                vectorResults = searchFromQdrant(queryVector, datasourceId, topK);
            }
        }
        
        if (vectorResults.isEmpty()) {
            return keywordResults.subList(0, Math.min(topK, keywordResults.size()));
        }
        
        List<SchemaSearchResult> mergedResults = rrfFusion(vectorResults, keywordResults);
        
        List<SchemaSearchResult> filteredResults = mergedResults.stream()
                .filter(r -> r.getScore() >= similarityThreshold)
                .limit(topK)
                .collect(Collectors.toList());
        
        if (filteredResults.isEmpty()) {
            return mergedResults.subList(0, Math.min(topK, mergedResults.size()));
        }
        
        return filteredResults;
    }
    
    /**
     * Query改写
     */
    public List<String> rewriteQuery(String originalQuery) {
        List<String> result = new ArrayList<>();
        result.add(originalQuery);
        return result;
    }
    
    /**
     * 存储向量到Qdrant
     */
    private void storeToQdrant(String vectorId, float[] vector, Long tableId, String tableName, 
                                Long datasourceId, String description) {
        try {
            List<Float> vectorList = new ArrayList<>();
            for (float v : vector) {
                vectorList.add(v);
            }
            
            Map<String, Object> point = new HashMap<>();
            point.put("id", vectorId);
            point.put("vector", vectorList);
            point.put("payload", Map.of(
                    "table_id", tableId,
                    "table_name", tableName,
                    "datasource_id", datasourceId,
                    "description", description
            ));
            
            String body = JSON.toJSONString(Map.of("points", List.of(point)));
            
            Request request = new Request.Builder()
                    .url(qdrantBaseUrl + "/collections/" + collectionName + "/points")
                    .put(RequestBody.create(body, MediaType.parse("application/json")))
                    .build();
            
            try (Response response = qdrantHttpClient.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    log.debug("存储向量到Qdrant: id={}", vectorId);
                } else {
                    String errorBody = response.body().string();
                    log.error("存储向量失败: code={}, body={}", response.code(), errorBody);
                    
                    // 如果是collection不存在，尝试重新创建
                    if (errorBody.contains("doesn't exist")) {
                        log.info("尝试重新创建collection: {}", collectionName);
                        createCollectionIfNotExists();
                        
                        // 重试存储
                        try (Response retryResponse = qdrantHttpClient.newCall(request).execute()) {
                            if (retryResponse.isSuccessful()) {
                                log.info("重试存储向量成功: id={}", vectorId);
                            } else {
                                log.error("重试存储向量仍然失败: {}", retryResponse.body().string());
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("存储向量异常: {} - {}", e.getClass().getName(), e.getMessage(), e);
        }
    }
    
    /**
     * 从Qdrant检索向量
     */
    private List<SchemaSearchResult> searchFromQdrant(float[] queryVector, Long datasourceId, int limit) {
        List<SchemaSearchResult> results = new ArrayList<>();
        
        try {
            List<Float> vectorList = new ArrayList<>();
            for (float v : queryVector) {
                vectorList.add(v);
            }
            
            Map<String, Object> searchRequest = new HashMap<>();
            searchRequest.put("vector", vectorList);
            searchRequest.put("limit", limit);
            searchRequest.put("with_payload", true);
            searchRequest.put("filter", Map.of(
                    "must", List.of(
                            Map.of("key", "datasource_id",
                                    "match", Map.of("value", datasourceId))
                    )
            ));
            
            String body = JSON.toJSONString(searchRequest);
            
            Request request = new Request.Builder()
                    .url(qdrantBaseUrl + "/collections/" + collectionName + "/points/search")
                    .post(RequestBody.create(body, MediaType.parse("application/json")))
                    .build();
            
            try (Response response = qdrantHttpClient.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    String responseBody = response.body().string();
                    JSONObject jsonResponse = JSON.parseObject(responseBody);
                    JSONArray resultArray = jsonResponse.getJSONArray("result");
                    
                    for (int i = 0; i < resultArray.size(); i++) {
                        JSONObject item = resultArray.getJSONObject(i);
                        SchemaSearchResult result = new SchemaSearchResult();
                        
                        JSONObject payload = item.getJSONObject("payload");
                        result.setTableId(payload.getLong("table_id"));
                        result.setTableName(payload.getString("table_name"));
                        result.setDescription(payload.getString("description"));
                        result.setScore(item.getDouble("score"));
                        result.setSource("vector");
                        
                        results.add(result);
                    }
                    
                    log.info("Qdrant向量检索完成: 结果数量={}", results.size());
                } else {
                    log.error("Qdrant检索失败: {}", response.body().string());
                }
            }
        } catch (Exception e) {
            log.error("Qdrant检索失败: {}", e.getMessage());
        }
        
        return results;
    }
    
    /**
     * 关键词检索
     */
    private List<SchemaSearchResult> keywordSearch(String query, Long datasourceId) {
        List<SchemaSearchResult> results = new ArrayList<>();
        
        List<String> keywords = tokenize(query);
        if (keywords.isEmpty()) {
            return results;
        }
        
        StringBuilder sqlBuilder = new StringBuilder();
        sqlBuilder.append("SELECT id, table_name, table_comment, schema_description ");
        sqlBuilder.append("FROM table_schema ");
        sqlBuilder.append("WHERE datasource_id = ? AND sync_status = 1 AND (");
        
        List<Object> params = new ArrayList<>();
        params.add(datasourceId);
        
        List<String> conditions = new ArrayList<>();
        for (String keyword : keywords) {
            conditions.add("(table_name LIKE ? OR table_comment LIKE ? OR schema_description LIKE ?)");
            params.add("%" + keyword + "%");
            params.add("%" + keyword + "%");
            params.add("%" + keyword + "%");
        }
        
        sqlBuilder.append(String.join(" OR ", conditions));
        sqlBuilder.append(")");
        
        try {
            String sql = sqlBuilder.toString();
            Object[] paramArray = params.toArray(new Object[0]);
            
            jdbcTemplate.query(sql, paramArray, rs -> {
                SchemaSearchResult result = new SchemaSearchResult();
                result.setTableId(rs.getLong("id"));
                result.setTableName(rs.getString("table_name"));
                result.setDescription(rs.getString("schema_description"));
                
                String tableName = rs.getString("table_name");
                String tableComment = rs.getString("table_comment");
                String description = rs.getString("schema_description");
                double score = calculateScore(keywords, tableName, tableComment, description);
                result.setScore(score);
                result.setSource("keyword");
                
                results.add(result);
            });
        } catch (Exception e) {
            log.warn("关键词检索失败: {}", e.getMessage());
        }
        
        return results;
    }
    
    /**
     * RRF融合排序
     */
    private List<SchemaSearchResult> rrfFusion(List<SchemaSearchResult> vectorResults, List<SchemaSearchResult> keywordResults) {
        Map<Long, Double> scoreMap = new HashMap<>();
        Map<Long, SchemaSearchResult> resultMap = new HashMap<>();
        
        int k = 60;
        
        for (int i = 0; i < vectorResults.size(); i++) {
            SchemaSearchResult r = vectorResults.get(i);
            double rrfScore = 1.0 / (k + i + 1);
            scoreMap.merge(r.getTableId(), rrfScore * vectorWeight, Double::sum);
            resultMap.put(r.getTableId(), r);
        }
        
        for (int i = 0; i < keywordResults.size(); i++) {
            SchemaSearchResult r = keywordResults.get(i);
            double rrfScore = 1.0 / (k + i + 1);
            scoreMap.merge(r.getTableId(), rrfScore * keywordWeight, Double::sum);
            resultMap.putIfAbsent(r.getTableId(), r);
        }
        
        List<SchemaSearchResult> sorted = new ArrayList<>(resultMap.values());
        sorted.sort((a, b) -> Double.compare(scoreMap.get(b.getTableId()), scoreMap.get(a.getTableId())));
        sorted.forEach(r -> r.setScore(scoreMap.get(r.getTableId())));
        
        return sorted;
    }
    
    private List<String> tokenize(String text) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }
        
        Set<String> stopWords = new HashSet<>(Arrays.asList("的", "了", "是", "在", "我", "有", "和", "就",
                "不", "人", "都", "一", "一个", "上", "也", "很", "到", "说", "要", "去",
                "你", "会", "着", "没有", "看", "好", "自己", "这"));
        
        String[] tokens = text.split("[\\s\\p{Punct}]+");
        
        return Arrays.stream(tokens)
                .filter(t -> t.length() >= 2)
                .filter(t -> !stopWords.contains(t))
                .collect(Collectors.toList());
    }
    
    private double calculateScore(List<String> keywords, String tableName, String tableComment, String description) {
        double score = 0;
        
        for (String keyword : keywords) {
            String lowerKeyword = keyword.toLowerCase();
            
            if (tableName.toLowerCase().contains(lowerKeyword)) {
                score += 3.0;
            }
            
            if (tableComment != null && tableComment.toLowerCase().contains(lowerKeyword)) {
                score += 2.0;
            }
            
            if (description != null && description.toLowerCase().contains(lowerKeyword)) {
                score += 1.0;
            }
        }
        
        return Math.min(1.0, score / (keywords.size() * 3.0));
    }
    
    private String buildSchemaDescription(TableSchema table, List<ColumnSchema> columns) {
        StringBuilder sb = new StringBuilder();
        sb.append(table.getTableName()).append("表");
        
        if (table.getTableComment() != null && !table.getTableComment().isEmpty()) {
            sb.append("：").append(table.getTableComment());
        }
        
        sb.append("，包含字段：");
        
        List<String> columnDescs = new ArrayList<>();
        for (ColumnSchema column : columns) {
            StringBuilder colSb = new StringBuilder();
            colSb.append(column.getColumnName());
            
            if (column.getColumnComment() != null && !column.getColumnComment().isEmpty()) {
                colSb.append("(").append(column.getColumnComment()).append(")");
            }
            
            columnDescs.add(colSb.toString());
        }
        
        sb.append(String.join("、", columnDescs));
        
        return sb.toString();
    }
    
    @lombok.Data
    public static class SchemaSearchResult {
        private Long tableId;
        private String tableName;
        private String description;
        private double score;
        private String source;
    }
}
