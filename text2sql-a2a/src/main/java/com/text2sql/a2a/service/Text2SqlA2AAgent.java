package com.text2sql.a2a.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.text2sql.a2a.model.*;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Text2SQL A2A Agent Service
 * 调用主模块的真实 API 执行查询
 */
@Slf4j
@Service
public class Text2SqlA2AAgent {
    
    @Value("${text2sql.api.url:http://localhost:8080/text2sql/api/v1}")
    private String apiUrl;
    
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .build();
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, Task> taskStore = new ConcurrentHashMap<>();
    
    // 缓存 Agent Card
    private AgentCard cachedAgentCard = null;
    private long lastCardRefresh = 0;
    private static final long CARD_CACHE_TTL = 300000; // 5分钟
    
    /**
     * 获取 Agent Card - 动态获取数据源信息
     */
    public AgentCard getAgentCard() {
        // 检查缓存
        if (cachedAgentCard != null && System.currentTimeMillis() - lastCardRefresh < CARD_CACHE_TTL) {
            return cachedAgentCard;
        }
        
        try {
            // 从主模块获取数据源列表
            List<String> datasources = fetchDatasources();
            
            // 构建能力列表
            List<String> capabilities = new ArrayList<>();
            capabilities.add("text-to-sql");
            capabilities.add("query-execution");
            if (!datasources.isEmpty()) {
                capabilities.add("schema-retrieval");
                capabilities.add("multi-datasource");
            }
            
            // 构建技能列表
            List<AgentCard.Skill> skills = new ArrayList<>();
            skills.add(AgentCard.Skill.builder()
                    .id("text2sql")
                    .name("Text2SQL")
                    .description("将自然语言查询转换为SQL并执行")
                    .examples(List.of(
                            "张三负责哪些项目？",
                            "查询所有员工信息",
                            "统计各部门人数",
                            "查看考勤记录"
                    ))
                    .build());
            
            // 如果有多个数据源，添加数据源切换技能
            if (datasources.size() > 1) {
                skills.add(AgentCard.Skill.builder()
                        .id("datasource-switch")
                        .name("数据源切换")
                        .description("支持查询不同数据源: " + String.join(", ", datasources))
                        .examples(datasources.stream()
                                .map(ds -> "查询" + ds + "的数据")
                                .collect(Collectors.toList()))
                        .build());
            }
            
            cachedAgentCard = AgentCard.builder()
                    .name("Text2SQL Agent")
                    .description("将自然语言转换为SQL查询的智能Agent，支持 " + datasources.size() + " 个数据源")
                    .version("1.0.0")
                    .capabilities(capabilities)
                    .skills(skills)
                    .build();
            
            lastCardRefresh = System.currentTimeMillis();
            
        } catch (Exception e) {
            log.warn("获取数据源信息失败，使用默认AgentCard", e);
            
            // 返回默认值
            cachedAgentCard = AgentCard.builder()
                    .name("Text2SQL Agent")
                    .description("将自然语言转换为SQL查询的智能Agent")
                    .version("1.0.0")
                    .capabilities(List.of("text-to-sql", "query-execution"))
                    .skills(List.of(
                            AgentCard.Skill.builder()
                                    .id("text2sql")
                                    .name("Text2SQL")
                                    .description("将自然语言查询转换为SQL并执行")
                                    .examples(List.of("张三负责哪些项目？", "查询所有员工信息"))
                                    .build()
                    ))
                    .build();
        }
        
        return cachedAgentCard;
    }
    
    /**
     * 从主模块获取数据源列表
     */
    private List<String> fetchDatasources() {
        try {
            Request request = new Request.Builder()
                    .url(apiUrl + "/datasource")
                    .get()
                    .build();
            
            try (Response response = httpClient.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String body = response.body().string();
                    List<Map<String, Object>> datasources = objectMapper.readValue(body, List.class);
                    return datasources.stream()
                            .map(ds -> (String) ds.get("name"))
                            .filter(name -> name != null)
                            .collect(Collectors.toList());
                }
            }
        } catch (Exception e) {
            log.debug("获取数据源列表失败: {}", e.getMessage());
        }
        return List.of();
    }
    
    /**
     * 处理任务
     */
    public Task sendTask(TaskSendParams params) {
        String taskId = params.getId() != null ? params.getId() : UUID.randomUUID().toString();
        String query = extractQuery(params.getMessage());
        
        log.info("A2A 收到任务: taskId={}, query={}", taskId, query);
        
        Task task = Task.builder()
                .id(taskId)
                .status(Task.TaskStatus.builder()
                        .state("working")
                        .message("正在处理查询...")
                        .timestamp(LocalDateTime.now().toString())
                        .build())
                .build();
        
        taskStore.put(taskId, task);
        
        // 异步处理
        new Thread(() -> processTask(task, query)).start();
        
        return task;
    }
    
    /**
     * 获取任务
     */
    public Task getTask(String taskId) {
        return taskStore.get(taskId);
    }
    
    /**
     * 处理任务 - 调用主模块 API
     */
    private void processTask(Task task, String query) {
        try {
            // 调用主模块的查询接口
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("query", query);
            requestBody.put("datasourceId", 1); // 默认数据源
            
            String jsonBody = objectMapper.writeValueAsString(requestBody);
            String requestUrl = apiUrl + "/query/react";
            
            log.info("A2A 准备调用主模块: url={}, body={}", requestUrl, jsonBody);
            
            Request request = new Request.Builder()
                    .url(requestUrl)
                    .post(RequestBody.create(jsonBody, MediaType.parse("application/json")))
                    .build();
            
            try (Response response = httpClient.newCall(request).execute()) {
                log.info("A2A 主模块响应状态: code={}", response.code());
                
                if (response.body() != null) {
                    String responseBody = response.body().string();
                    log.info("A2A 主模块响应内容: {}", responseBody);
                    
                    if (response.isSuccessful()) {
                        Map<String, Object> result = objectMapper.readValue(responseBody, Map.class);
                        
                        // 构建响应消息
                        String responseText = buildResponseFromResult(query, result);
                        
                        Message message = Message.builder()
                                .role("agent")
                                .parts(List.of(Message.Part.builder()
                                        .type("text")
                                        .text(responseText)
                                        .build()))
                                .build();
                        
                        task.setMessages(List.of(message));
                        
                        // 构建产物
                        String sql = (String) result.get("sql");
                        if (sql != null) {
                            task.setArtifacts(List.of(
                                    Artifact.builder()
                                            .name("sql")
                                            .description("生成的SQL")
                                            .parts(List.of(Artifact.Part.builder()
                                                    .type("text")
                                                    .text(sql)
                                                    .build()))
                                            .build()
                            ));
                        }
                        
                        task.setStatus(Task.TaskStatus.builder()
                                .state("completed")
                                .message("查询完成")
                                .timestamp(LocalDateTime.now().toString())
                                .build());
                        
                        log.info("A2A 任务完成: taskId={}", task.getId());
                    } else {
                        log.error("A2A 主模块返回错误: code={}, body={}", response.code(), responseBody);
                        throw new RuntimeException("API调用失败: " + response.code() + " - " + responseBody);
                    }
                }
            }
        } catch (Exception e) {
            log.error("A2A 任务失败: taskId={}", task.getId(), e);
            task.setStatus(Task.TaskStatus.builder()
                    .state("failed")
                    .message("处理失败: " + e.getMessage())
                    .timestamp(LocalDateTime.now().toString())
                    .build());
        }
    }
    
    /**
     * 提取查询文本
     */
    private String extractQuery(Message message) {
        if (message != null && message.getParts() != null) {
            for (Message.Part part : message.getParts()) {
                if ("text".equals(part.getType()) && part.getText() != null) {
                    return part.getText();
                }
            }
        }
        return "";
    }
    
    /**
     * 从 API 响应构建结果
     */
    @SuppressWarnings("unchecked")
    private String buildResponseFromResult(String query, Map<String, Object> result) {
        StringBuilder sb = new StringBuilder();
        
        Boolean success = (Boolean) result.get("success");
        String sql = (String) result.get("sql");
        Integer rowCount = (Integer) result.get("rowCount");
        Integer executionTime = (Integer) result.get("executionTime");
        String errorMessage = (String) result.get("errorMessage");
        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        
        if (Boolean.TRUE.equals(success)) {
            sb.append("## 查询成功\n\n");
            sb.append("**查询**: ").append(query).append("\n\n");
            
            if (sql != null) {
                sb.append("**SQL**:\n```sql\n").append(sql).append("\n```\n\n");
            }
            
            if (rowCount != null) {
                sb.append("**结果**: ").append(rowCount).append(" 行");
            }
            
            if (executionTime != null) {
                sb.append("，耗时 ").append(executionTime).append("ms");
            }
            
            // 显示数据
            if (data != null && !data.isEmpty()) {
                sb.append("\n\n**数据**:\n\n");
                List<String> headers = new ArrayList<>(data.get(0).keySet());
                sb.append("| ").append(String.join(" | ", headers)).append(" |\n");
                sb.append("| ").append(headers.stream().map(h -> "---").reduce((a, b) -> a + " | " + b).orElse("")).append(" |\n");
                
                for (Map<String, Object> row : data) {
                    List<String> values = new ArrayList<>();
                    for (String header : headers) {
                        Object val = row.get(header);
                        values.add(val != null ? val.toString() : "-");
                    }
                    sb.append("| ").append(String.join(" | ", values)).append(" |\n");
                }
            }
        } else {
            sb.append("## 查询失败\n\n");
            sb.append("**查询**: ").append(query).append("\n\n");
            
            if (sql != null) {
                sb.append("**SQL**:\n```sql\n").append(sql).append("\n```\n\n");
            }
            
            if (errorMessage != null) {
                sb.append("**错误**: ").append(errorMessage).append("\n");
            }
        }
        
        return sb.toString();
    }
}
