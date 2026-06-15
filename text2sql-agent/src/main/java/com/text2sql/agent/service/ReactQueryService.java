package com.text2sql.agent.service;

import com.text2sql.agent.dto.QueryRequest;
import com.text2sql.agent.dto.QueryResponse;
import com.text2sql.agent.entity.QueryHistory;
import com.text2sql.agent.mapper.QueryHistoryMapper;
import io.agentscope.core.message.UserMessage;
import io.agentscope.harness.agent.HarnessAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * ReAct查询服务 - 使用AgentScope Agent执行查询
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReactQueryService {
    
    private final HarnessAgent text2sqlAgent;
    private final QueryHistoryMapper queryHistoryMapper;
    private final UnifiedMemoryService unifiedMemoryService;
    
    /**
     * 执行自然语言查询（ReAct流程）
     */
    @Transactional
    public QueryResponse executeQuery(QueryRequest request) {
        log.info("ReAct查询: query={}, datasourceId={}", request.getQuery(), request.getDatasourceId());
        long startTime = System.currentTimeMillis();
        
        // 创建查询历史
        QueryHistory history = new QueryHistory();
        history.setUserId(request.getUserId() != null ? request.getUserId() : 1L);
        history.setDatasourceId(request.getDatasourceId());
        history.setQueryText(request.getQuery());
        history.setExecutionStatus(0);
        history.setRetryCount(0);
        history.setCreatedAt(LocalDateTime.now());
        queryHistoryMapper.insert(history);
        
        try {
            // 参数验证
            String validationError = validateRequest(request);
            if (validationError != null) {
                return updateHistoryAndReturn(history, false, null, null, validationError, 0);
            }
            
            // 构建用户消息
            String userMessage = buildUserMessage(request);
            
            // 调用Agent执行ReAct流程
            var response = text2sqlAgent.call(new UserMessage(userMessage)).block();
            
            long totalTime = System.currentTimeMillis() - startTime;
            
            if (response != null) {
                String agentResponse = response.getTextContent();
                log.info("Agent响应长度: {}", agentResponse != null ? agentResponse.length() : 0);
                
                // 解析Agent响应
                QueryResponse result = parseAgentResponse(agentResponse, totalTime);
                
                // 如果查询成功，保存到统一记忆系统
                if (result.isSuccess() && result.getSql() != null) {
                    try {
                        List<String> tablesUsed = extractTablesFromResponse(agentResponse);
                        unifiedMemoryService.saveSuccessfulPattern(
                            request.getQuery(), 
                            result.getSql(), 
                            request.getDatasourceId(), 
                            tablesUsed
                        );
                        log.info("SQL模式已保存到统一记忆系统");
                    } catch (Exception e) {
                        log.warn("保存SQL模式失败: {}", e.getMessage());
                    }
                }
                
                // 更新历史记录
                history.setGeneratedSql(result.getSql());
                history.setExecutionStatus(result.isSuccess() ? 1 : 2);
                history.setErrorMessage(result.getErrorMessage());
                history.setExecutionTime((int) totalTime);
                history.setResultRowCount(result.getRowCount());
                queryHistoryMapper.updateById(history);
                
                return result;
            } else {
                log.warn("Agent返回null响应");
                return updateHistoryAndReturn(history, false, null, null, 
                        "Agent未返回结果，请稍后重试", totalTime);
            }
            
        } catch (Exception e) {
            log.error("ReAct查询异常: {}", e.getMessage(), e);
            long totalTime = System.currentTimeMillis() - startTime;
            
            // 根据异常类型返回不同的错误信息
            String errorMessage = getErrorMessage(e);
            return updateHistoryAndReturn(history, false, null, null, errorMessage, totalTime);
        }
    }
    
    /**
     * 参数验证
     */
    private String validateRequest(QueryRequest request) {
        if (request.getQuery() == null || request.getQuery().trim().isEmpty()) {
            return "查询内容不能为空";
        }
        
        if (request.getDatasourceId() == null || request.getDatasourceId() <= 0) {
            return "数据源ID无效";
        }
        
        if (request.getMaxRows() != null && (request.getMaxRows() <= 0 || request.getMaxRows() > 10000)) {
            return "最大返回行数必须在1-10000之间";
        }
        
        return null;
    }
    
    /**
     * 根据异常类型返回错误信息
     */
    private String getErrorMessage(Exception e) {
        if (e instanceof TimeoutException) {
            return "查询超时，请稍后重试";
        } else if (e instanceof IllegalArgumentException) {
            return "参数错误: " + e.getMessage();
        } else if (e.getMessage() != null && e.getMessage().contains("connection")) {
            return "数据库连接失败，请检查数据源配置";
        } else if (e.getMessage() != null && e.getMessage().contains("timeout")) {
            return "查询超时，请稍后重试";
        } else {
            return "系统异常: " + e.getMessage();
        }
    }
    
    /**
     * 构建用户消息
     */
    private String buildUserMessage(QueryRequest request) {
        StringBuilder sb = new StringBuilder();
        sb.append("请帮我执行以下查询：\n\n");
        sb.append("查询需求：").append(request.getQuery()).append("\n");
        sb.append("数据源ID：").append(request.getDatasourceId()).append("\n");
        sb.append("最大返回行数：").append(request.getMaxRows() != null ? request.getMaxRows() : 100).append("\n");
        sb.append("\n请按照工作流程执行：先检索表结构，然后生成SQL，验证安全性，最后执行查询。");
        return sb.toString();
    }
    
    /**
     * 解析Agent响应
     */
    private QueryResponse parseAgentResponse(String agentResponse, long totalTime) {
        QueryResponse response = new QueryResponse();
        response.setExecutionTime((int) totalTime);
        
        if (agentResponse == null || agentResponse.trim().isEmpty()) {
            response.setSuccess(false);
            response.setErrorMessage("Agent未返回结果");
            return response;
        }
        
        // 检查是否有安全验证失败
        boolean safetyFailed = agentResponse.contains("验证失败") || 
                               agentResponse.contains("不允许执行") ||
                               agentResponse.contains("无法执行") ||
                               agentResponse.contains("安全检查失败");
        
        if (safetyFailed) {
            response.setSuccess(false);
            response.setSql(null);
            response.setData(null);
            response.setRowCount(0);
            response.setErrorMessage("安全检查失败：只允许执行SELECT查询");
            return response;
        }
        
        // 提取SQL语句
        String sql = extractSqlFromResponse(agentResponse);
        response.setSql(sql);
        
        // 提取使用的表名
        List<String> tablesUsed = extractTablesFromResponse(agentResponse);
        if (!tablesUsed.isEmpty()) {
            response.setSchemaUsed(tablesUsed);
        }
        
        // 提取数据来源信息
        String sourceInfo = extractSourceInfo(agentResponse);
        
        // 提取查询结果数据
        List<Map<String, Object>> data = extractTableData(agentResponse);
        
        // 判断是否成功
        boolean hasTableData = data.size() > 0;
        boolean hasSuccessKeyword = agentResponse.contains("查询执行成功") || 
                                    agentResponse.contains("执行成功") ||
                                    agentResponse.contains("返回") && agentResponse.contains("行");
        
        if (hasTableData || hasSuccessKeyword) {
            response.setSuccess(true);
            response.setErrorMessage(null);
            response.setData(data);
            response.setRowCount(data.size());
            
            // 如果没有表格数据但有文本响应，尝试提取关键信息
            if (!hasTableData && hasSuccessKeyword) {
                // 尝试从Agent的文本响应中提取结果摘要
                String summary = extractResultSummary(agentResponse);
                if (summary != null) {
                    Map<String, Object> textResult = new HashMap<>();
                    textResult.put("结果", summary);
                    if (sourceInfo != null) {
                        textResult.put("来源", sourceInfo);
                    }
                    response.setData(List.of(textResult));
                    response.setRowCount(1);
                }
            }
        } else {
            response.setSuccess(false);
            response.setData(data);
            response.setRowCount(data.size());
            response.setErrorMessage("查询执行失败");
        }
        
        return response;
    }
    
    /**
     * 从Agent响应中提取SQL语句
     */
    private String extractSqlFromResponse(String response) {
        try {
            // 查找 ```sql ... ``` 代码块
            java.util.regex.Pattern sqlBlockPattern = java.util.regex.Pattern.compile(
                "```sql\\s*\\n?(.*?)\\n?```", java.util.regex.Pattern.DOTALL);
            java.util.regex.Matcher matcher = sqlBlockPattern.matcher(response);
            if (matcher.find()) {
                return matcher.group(1).trim();
            }
            
            // 查找 SELECT ... FROM ... 语句
            java.util.regex.Pattern selectPattern = java.util.regex.Pattern.compile(
                "(SELECT\\s+.+?FROM\\s+.+?)(?:\\n|$|;)", 
                java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.DOTALL);
            matcher = selectPattern.matcher(response);
            if (matcher.find()) {
                return matcher.group(1).trim();
            }
        } catch (Exception e) {
            log.warn("提取SQL失败: {}", e.getMessage());
        }
        return null;
    }
    
    /**
     * 从Agent响应中提取结果摘要
     */
    private String extractResultSummary(String response) {
        try {
            // 查找包含 "结果" 或 "返回" 的段落
            String[] lines = response.split("\n");
            StringBuilder summary = new StringBuilder();
            boolean inResult = false;
            
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.contains("查询结果") || trimmed.contains("返回") || 
                    trimmed.contains("共有") || trimmed.contains("项目")) {
                    inResult = true;
                }
                if (inResult && !trimmed.isEmpty() && !trimmed.startsWith("#")) {
                    summary.append(trimmed).append("\n");
                }
                if (inResult && trimmed.isEmpty() && summary.length() > 0) {
                    break;
                }
            }
            
            return summary.length() > 0 ? summary.toString().trim() : null;
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 从Agent响应中提取数据来源信息
     */
    private String extractSourceInfo(String response) {
        try {
            StringBuilder source = new StringBuilder();
            
            // 提取使用的表
            List<String> tables = extractTablesFromResponse(response);
            if (!tables.isEmpty()) {
                source.append("表: ").append(String.join(", ", tables));
            }
            
            // 查找 schema_retrieve 相关信息
            if (response.contains("schema_retrieve") || response.contains("检索表结构")) {
                if (source.length() > 0) source.append("; ");
                source.append("来源: Schema检索");
            }
            
            // 查找 memory 相关信息
            if (response.contains("sql_memory_search") || response.contains("记忆")) {
                if (source.length() > 0) source.append("; ");
                source.append("来源: 记忆检索");
            }
            
            return source.length() > 0 ? source.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 从Agent响应中提取表格数据
     */
    private List<Map<String, Object>> extractTableData(String response) {
        List<Map<String, Object>> data = new ArrayList<>();
        
        try {
            String[] lines = response.split("\n");
            List<String> headers = null;
            boolean inTable = false;
            
            for (String line : lines) {
                line = line.trim();
                
                // 跳过分隔行 (|---|---|---|)
                if (line.matches("\\|[-\\s|]+\\|")) {
                    continue;
                }
                
                // 检测表格开始（包含|的行）
                if (line.contains("|")) {
                    String[] cells = line.split("\\|");
                    List<String> values = new ArrayList<>();
                    for (String cell : cells) {
                        String trimmed = cell.trim();
                        if (!trimmed.isEmpty()) {
                            values.add(trimmed);
                        }
                    }
                    
                    if (!inTable && values.size() > 0) {
                        // 第一行作为表头
                        headers = values;
                        inTable = true;
                    } else if (headers != null && values.size() == headers.size()) {
                        // 数据行 - 检查是否是垃圾数据
                        boolean isJunk = false;
                        for (String value : values) {
                            // 过滤掉全是特殊字符的行
                            if (value.matches("^[-=|\\s]+$") || value.matches("^[._]+$")) {
                                isJunk = true;
                                break;
                            }
                        }
                        
                        if (!isJunk) {
                            Map<String, Object> row = new HashMap<>();
                            for (int i = 0; i < headers.size(); i++) {
                                String value = values.get(i);
                                // 处理null值
                                if ("null".equalsIgnoreCase(value) || "NULL".equals(value)) {
                                    row.put(headers.get(i), null);
                                } else {
                                    row.put(headers.get(i), value);
                                }
                            }
                            data.add(row);
                        }
                    }
                } else if (inTable) {
                    // 表格结束
                    break;
                }
            }
        } catch (Exception e) {
            log.warn("解析表格数据失败: {}", e.getMessage());
        }
        
        return data;
    }
    
    /**
     * 从Agent响应中提取使用的表名
     */
    private List<String> extractTablesFromResponse(String response) {
        List<String> tables = new ArrayList<>();
        
        try {
            // 查找表名模式：FROM table, JOIN table, UPDATE table, INSERT INTO table
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "(?i)(?:FROM|JOIN|UPDATE|INTO)\\s+(\\w+)");
            java.util.regex.Matcher matcher = pattern.matcher(response);
            
            while (matcher.find()) {
                String table = matcher.group(1);
                if (!tables.contains(table)) {
                    tables.add(table);
                }
            }
        } catch (Exception e) {
            log.warn("提取表名失败: {}", e.getMessage());
        }
        
        return tables;
    }
    
    /**
     * 更新历史记录并返回响应
     */
    private QueryResponse updateHistoryAndReturn(QueryHistory history, boolean success, 
                                                  String sql, List<Map<String, Object>> data, 
                                                  String errorMessage, long totalTime) {
        history.setGeneratedSql(sql);
        history.setExecutionStatus(success ? 1 : 2);
        history.setErrorMessage(errorMessage);
        history.setExecutionTime((int) totalTime);
        queryHistoryMapper.updateById(history);
        
        QueryResponse response = new QueryResponse();
        response.setSuccess(success);
        response.setSql(sql);
        response.setData(data);
        response.setRowCount(data != null ? data.size() : 0);
        response.setExecutionTime((int) totalTime);
        response.setErrorMessage(errorMessage);
        
        return response;
    }
}
