package com.text2sql.agent.service;

import com.text2sql.agent.entity.ColumnSchema;
import com.text2sql.agent.entity.TableSchema;
import com.text2sql.agent.rag.RagService.SchemaSearchResult;
import io.agentscope.core.message.UserMessage;
import io.agentscope.harness.agent.HarnessAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * SQL生成服务 - 基于Schema和用户查询生成SQL
 * 
 * 使用AgentScope 2.0 HarnessAgent调用LLM
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SqlGenerationService {
    
    private final HarnessAgent text2sqlAgent;
    
    /**
     * 生成SQL
     */
    public SqlGenerationResult generateSql(String query, List<SchemaSearchResult> schemas, List<ColumnSchema> allColumns) {
        log.info("生成SQL: query={}", query);
        
        // 1. 构建Prompt
        String prompt = buildPrompt(query, schemas, allColumns);
        
        // 2. 调用AgentScope Agent生成SQL
        String sql = callAgent(prompt);
        
        // 3. 清理SQL（去除可能的markdown标记）
        sql = cleanSql(sql);
        
        // 4. 构建结果
        SqlGenerationResult result = new SqlGenerationResult();
        result.setSql(sql);
        result.setTablesUsed(schemas.stream().map(SchemaSearchResult::getTableName).collect(Collectors.toList()));
        result.setPrompt(prompt);
        
        log.info("SQL生成完成: sql={}", sql);
        return result;
    }
    
    /**
     * SQL纠错
     */
    public String fixSql(String sql, String error, String query, List<SchemaSearchResult> schemas, List<ColumnSchema> allColumns) {
        log.info("SQL纠错: sql={}, error={}", sql, error);
        
        // 构建纠错Prompt
        String prompt = buildFixPrompt(sql, error, query, schemas, allColumns);
        
        // 调用AgentScope Agent修复SQL
        String fixedSql = callAgent(prompt);
        
        // 清理SQL
        fixedSql = cleanSql(fixedSql);
        
        log.info("SQL纠错完成: fixedSql={}", fixedSql);
        return fixedSql;
    }
    
    /**
     * 调用AgentScope Agent
     */
    private String callAgent(String prompt) {
        try {
            // 使用AgentScope Agent生成响应
            var response = text2sqlAgent.call(new UserMessage(prompt)).block();
            
            if (response != null) {
                // 获取文本内容
                String content = response.getTextContent();
                if (content != null && !content.isEmpty()) {
                    return content;
                }
            }
            
            return "";
        } catch (Exception e) {
            log.error("Agent调用失败: {}", e.getMessage());
            throw new RuntimeException("Agent调用失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 构建Prompt
     */
    private String buildPrompt(String query, List<SchemaSearchResult> schemas, List<ColumnSchema> allColumns) {
        StringBuilder sb = new StringBuilder();
        
        sb.append("你是一个SQL专家。根据以下表结构和用户查询，生成正确的SQL语句。\n\n");
        
        sb.append("## 表结构\n\n");
        for (SchemaSearchResult schema : schemas) {
            sb.append("表名：").append(schema.getTableName()).append("\n");
            sb.append("描述：").append(schema.getDescription()).append("\n");
            
            // 添加字段信息
            List<ColumnSchema> tableColumns = allColumns.stream()
                    .filter(c -> c.getTableSchemaId().equals(schema.getTableId()))
                    .collect(Collectors.toList());
            
            if (!tableColumns.isEmpty()) {
                sb.append("字段：\n");
                for (ColumnSchema col : tableColumns) {
                    sb.append("  - ").append(col.getColumnName())
                            .append(" (").append(col.getColumnType()).append(")");
                    if (col.getColumnComment() != null && !col.getColumnComment().isEmpty()) {
                        sb.append(" - ").append(col.getColumnComment());
                    }
                    if (col.getIsPrimaryKey() == 1) {
                        sb.append(" [主键]");
                    }
                    if (col.getIsForeignKey() == 1) {
                        sb.append(" [外键]");
                    }
                    sb.append("\n");
                }
            }
            sb.append("\n");
        }
        
        sb.append("## 用户查询\n\n");
        sb.append(query).append("\n\n");
        
        sb.append("## 要求\n\n");
        sb.append("1. 只返回SQL语句，不要其他解释\n");
        sb.append("2. 使用标准SQL语法\n");
        sb.append("3. 如果需要关联查询，使用正确的JOIN条件\n");
        sb.append("4. 字段名和表名使用实际值，不要使用占位符\n");
        
        return sb.toString();
    }
    
    /**
     * 构建纠错Prompt
     */
    private String buildFixPrompt(String sql, String error, String query, List<SchemaSearchResult> schemas, List<ColumnSchema> allColumns) {
        StringBuilder sb = new StringBuilder();
        
        sb.append("你是一个SQL专家。以下SQL语句执行出错，请修复它。\n\n");
        
        sb.append("## 原始SQL\n\n");
        sb.append(sql).append("\n\n");
        
        sb.append("## 错误信息\n\n");
        sb.append(error).append("\n\n");
        
        sb.append("## 用户查询\n\n");
        sb.append(query).append("\n\n");
        
        sb.append("## 表结构\n\n");
        for (SchemaSearchResult schema : schemas) {
            sb.append("表名：").append(schema.getTableName()).append("\n");
            sb.append("描述：").append(schema.getDescription()).append("\n\n");
        }
        
        sb.append("## 要求\n\n");
        sb.append("1. 分析错误原因\n");
        sb.append("2. 修复SQL语句\n");
        sb.append("3. 只返回修复后的SQL，不要其他解释\n");
        
        return sb.toString();
    }
    
    /**
     * 清理SQL（去除markdown标记等）
     */
    private String cleanSql(String sql) {
        if (sql == null) {
            return "";
        }
        
        // 去除markdown代码块标记
        sql = sql.replaceAll("```sql\\s*", "").replaceAll("```\\s*", "");
        
        // 去除多余空白
        sql = sql.trim();
        
        // 如果有多条SQL，只取第一条
        if (sql.contains(";")) {
            sql = sql.substring(0, sql.indexOf(";")).trim();
        }
        
        return sql;
    }
    
    /**
     * SQL生成结果
     */
    @lombok.Data
    public static class SqlGenerationResult {
        private String sql;
        private List<String> tablesUsed;
        private String prompt;
    }
}
