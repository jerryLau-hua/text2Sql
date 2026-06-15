package com.text2sql.agent.tools;

import com.text2sql.agent.entity.ColumnSchema;
import com.text2sql.agent.entity.DatasourceConfig;
import com.text2sql.agent.entity.TableSchema;
import com.text2sql.agent.rag.RagService;
import com.text2sql.agent.rag.RagService.SchemaSearchResult;
import com.text2sql.agent.service.DatasourceService;
import com.text2sql.agent.service.SchemaService;
import com.text2sql.agent.service.SqlExecutionService;
import com.text2sql.agent.service.SqlExecutionService.SqlExecutionResult;
import com.text2sql.agent.service.Skill沉淀Service;
import com.text2sql.agent.safety.SqlSafetyGuard;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Text2SQL工具集 - 供Agent调用
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Text2SqlTools {
    
    private final RagService ragService;
    private final SchemaService schemaService;
    private final DatasourceService datasourceService;
    private final SqlExecutionService sqlExecutionService;
    private final SqlSafetyGuard sqlSafetyGuard;
    private final Skill沉淀Service skillService;
    
    @Value("${agentscope.workspace:.agentscope/workspace}")
    private String workspace;
    
    @Tool(name = "schema_retrieve", description = "根据用户查询检索相关的数据库表结构。返回相关的表名、字段名、字段类型、注释等信息。", readOnly = true)
    public String schemaRetrieve(
            @ToolParam(name = "query", description = "用户的自然语言查询，用于检索相关的表结构") String query,
            @ToolParam(name = "datasource_id", description = "数据源ID") long datasourceId) {
        
        log.info("工具调用: schema_retrieve, query={}, datasourceId={}", query, datasourceId);
        
        try {
            // 参数验证
            if (query == null || query.trim().isEmpty()) {
                return "错误：查询内容不能为空";
            }
            
            if (datasourceId <= 0) {
                return "错误：数据源ID无效";
            }
            
            // 检查数据源是否存在
            DatasourceConfig config = datasourceService.getDatasourceById(datasourceId);
            if (config == null) {
                return "错误：数据源不存在 (ID=" + datasourceId + ")";
            }
            
            // 执行检索
            List<SchemaSearchResult> results = ragService.hybridSearch(query, datasourceId);
            
            if (results.isEmpty()) {
                return "未找到相关的表结构。请尝试使用不同的关键词，或者检查数据源是否已同步Schema。";
            }
            
            // 构建返回结果
            StringBuilder sb = new StringBuilder();
            sb.append("找到以下相关表：\n\n");
            
            for (SchemaSearchResult result : results) {
                sb.append("表名：").append(result.getTableName()).append("\n");
                sb.append("描述：").append(result.getDescription()).append("\n");
                sb.append("相关度：").append(String.format("%.2f", result.getScore())).append("\n");
                
                // 获取字段信息
                List<ColumnSchema> columns = schemaService.listColumnSchemas(result.getTableId());
                if (!columns.isEmpty()) {
                    sb.append("字段：\n");
                    for (ColumnSchema col : columns) {
                        sb.append("  - ").append(col.getColumnName())
                          .append(" (").append(col.getColumnType()).append(")");
                        if (col.getColumnComment() != null && !col.getColumnComment().isEmpty()) {
                            sb.append(" - ").append(col.getColumnComment());
                        }
                        if (col.getIsPrimaryKey() != null && col.getIsPrimaryKey() == 1) {
                            sb.append(" [主键]");
                        }
                        sb.append("\n");
                    }
                }
                sb.append("\n");
            }
            
            return sb.toString();
            
        } catch (Exception e) {
            log.error("Schema检索失败: {}", e.getMessage(), e);
            return "Schema检索失败: " + e.getMessage() + "。请稍后重试。";
        }
    }
    
    @Tool(name = "sql_validate", description = "验证SQL语句的安全性和语法。检查是否包含危险操作（如DELETE、DROP等）。", readOnly = true)
    public String sqlValidate(
            @ToolParam(name = "sql", description = "要验证的SQL语句") String sql) {
        
        log.info("工具调用: sql_validate, sql={}", sql);
        
        try {
            // 参数验证
            if (sql == null || sql.trim().isEmpty()) {
                return "错误：SQL语句不能为空";
            }
            
            // 安全检查
            SqlSafetyGuard.SafetyCheckResult result = sqlSafetyGuard.check(sql);
            
            if (result.isPassed()) {
                return "SQL验证通过，语句安全可执行。";
            } else {
                return "SQL验证失败: " + result.getMessage() + "\n请修改SQL语句，确保只包含SELECT查询。";
            }
            
        } catch (Exception e) {
            log.error("SQL验证失败: {}", e.getMessage(), e);
            return "SQL验证失败: " + e.getMessage();
        }
    }
    
    // 敏感字段列表
    private static final java.util.Set<String> SENSITIVE_FIELDS = java.util.Set.of(
            "salary", "wage", "bonus", "budget", "cost", "price", "amount",
            "password", "passwd", "secret", "token", "key",
            "id_card", "identity", "ssn", "bank_account", "credit_card",
            "薪资", "工资", "奖金", "预算", "成本", "价格", "密码"
    );
    
    @Tool(name = "sql_execute", description = "执行SQL查询并返回结果。只允许执行SELECT查询。", readOnly = false)
    public String sqlExecute(
            @ToolParam(name = "sql", description = "要执行的SQL查询语句（必须是SELECT语句）") String sql,
            @ToolParam(name = "datasource_id", description = "数据源ID") long datasourceId,
            @ToolParam(name = "max_rows", description = "最大返回行数") int maxRows) {
        
        log.info("工具调用: sql_execute, sql={}, datasourceId={}, maxRows={}", sql, datasourceId, maxRows);
        
        try {
            // 参数验证
            if (sql == null || sql.trim().isEmpty()) {
                return "错误：SQL语句不能为空";
            }
            
            if (datasourceId <= 0) {
                return "错误：数据源ID无效";
            }
            
            if (maxRows <= 0 || maxRows > 10000) {
                maxRows = 100; // 默认值
            }
            
            // 安全检查
            SqlSafetyGuard.SafetyCheckResult safetyResult = sqlSafetyGuard.check(sql);
            if (!safetyResult.isPassed()) {
                return "执行失败: " + safetyResult.getMessage();
            }
            
            // 获取数据源配置
            DatasourceConfig config = datasourceService.getDatasourceById(datasourceId);
            if (config == null) {
                return "执行失败: 数据源不存在 (ID=" + datasourceId + ")";
            }
            
            // 执行SQL
            SqlExecutionResult execResult = sqlExecutionService.execute(sql, config, maxRows);
            
            if (execResult.isSuccess()) {
                StringBuilder sb = new StringBuilder();
                sb.append("查询执行成功\n");
                sb.append("返回行数：").append(execResult.getRowCount()).append("\n");
                sb.append("执行时间：").append(execResult.getExecutionTime()).append("ms\n\n");
                
                if (execResult.getData() != null && !execResult.getData().isEmpty()) {
                    // 过滤敏感字段
                    List<Map<String, Object>> filteredData = filterSensitiveFields(execResult.getData());
                    sb.append("查询结果：\n");
                    sb.append(formatResult(filteredData));
                } else {
                    sb.append("查询结果：无数据\n");
                }
                
                return sb.toString();
            } else {
                return "执行失败: " + execResult.getErrorMessage();
            }
            
        } catch (Exception e) {
            log.error("SQL执行失败: {}", e.getMessage(), e);
            return "执行失败: " + e.getMessage();
        }
    }
    
    /**
     * 过滤敏感字段
     */
    private List<Map<String, Object>> filterSensitiveFields(List<Map<String, Object>> data) {
        if (data == null || data.isEmpty()) {
            return data;
        }
        
        return data.stream()
                .map(row -> {
                    Map<String, Object> filtered = new java.util.LinkedHashMap<>();
                    row.forEach((key, value) -> {
                        String lowerKey = key.toLowerCase();
                        boolean isSensitive = SENSITIVE_FIELDS.stream()
                                .anyMatch(field -> lowerKey.contains(field.toLowerCase()));
                        
                        if (isSensitive) {
                            filtered.put(key, "***");
                        } else {
                            filtered.put(key, value);
                        }
                    });
                    return filtered;
                })
                .collect(Collectors.toList());
    }
    
    @Tool(name = "get_all_datasources", description = "获取所有可用的数据源列表。", readOnly = true)
    public String getAllDatasources() {
        log.info("工具调用: get_all_datasources");
        
        try {
            List<DatasourceConfig> datasources = datasourceService.listAvailableDatasources();
            
            if (datasources.isEmpty()) {
                return "没有可用的数据源。请先配置数据源。";
            }
            
            StringBuilder sb = new StringBuilder();
            sb.append("可用数据源：\n\n");
            
            for (DatasourceConfig ds : datasources) {
                sb.append("ID: ").append(ds.getId()).append("\n");
                sb.append("名称: ").append(ds.getName()).append("\n");
                sb.append("类型: ").append(ds.getDbType()).append("\n");
                sb.append("数据库: ").append(ds.getDatabaseName()).append("\n\n");
            }
            
            return sb.toString();
            
        } catch (Exception e) {
            log.error("获取数据源列表失败: {}", e.getMessage(), e);
            return "获取数据源列表失败: " + e.getMessage();
        }
    }
    
    @Tool(name = "get_table_schema", description = "获取指定表的完整结构信息，包括所有字段。", readOnly = true)
    public String getTableSchema(
            @ToolParam(name = "table_name", description = "表名") String tableName,
            @ToolParam(name = "datasource_id", description = "数据源ID") long datasourceId) {
        
        log.info("工具调用: get_table_schema, tableName={}, datasourceId={}", tableName, datasourceId);
        
        try {
            // 参数验证
            if (tableName == null || tableName.trim().isEmpty()) {
                return "错误：表名不能为空";
            }
            
            // 获取表结构
            TableSchema table = schemaService.getTableSchemaByName(datasourceId, tableName);
            
            if (table == null) {
                return "未找到表: " + tableName + "。请检查表名是否正确，或是否已同步Schema。";
            }
            
            // 获取字段信息
            List<ColumnSchema> columns = schemaService.listColumnSchemas(table.getId());
            
            // 构建返回结果
            StringBuilder sb = new StringBuilder();
            sb.append("表名：").append(table.getTableName()).append("\n");
            sb.append("描述：").append(table.getTableComment() != null ? table.getTableComment() : "无").append("\n");
            sb.append("类型：").append(table.getTableType()).append("\n\n");
            
            sb.append("字段列表：\n");
            for (ColumnSchema col : columns) {
                sb.append("  - ").append(col.getColumnName())
                  .append(" (").append(col.getColumnType()).append(")");
                if (col.getColumnLength() != null) {
                    sb.append("[").append(col.getColumnLength()).append("]");
                }
                if (col.getColumnComment() != null && !col.getColumnComment().isEmpty()) {
                    sb.append(" - ").append(col.getColumnComment());
                }
                if (col.getIsPrimaryKey() != null && col.getIsPrimaryKey() == 1) {
                    sb.append(" [主键]");
                }
                if (col.getIsForeignKey() != null && col.getIsForeignKey() == 1) {
                    sb.append(" [外键->").append(col.getForeignKeyTable()).append(".").append(col.getForeignKeyColumn()).append("]");
                }
                if (col.getIsNullable() != null && col.getIsNullable() == 0) {
                    sb.append(" [非空]");
                }
                sb.append("\n");
            }
            
            return sb.toString();
            
        } catch (Exception e) {
            log.error("获取表结构失败: {}", e.getMessage(), e);
            return "获取表结构失败: " + e.getMessage();
        }
    }
    
    @Tool(name = "sql_memory_save", description = "将成功的SQL查询模式保存到长期记忆中，以便后续复用。", readOnly = false)
    public String sqlMemorySave(
            @ToolParam(name = "query", description = "用户的自然语言查询") String query,
            @ToolParam(name = "sql", description = "成功执行的SQL语句") String sql,
            @ToolParam(name = "datasource_id", description = "数据源ID") long datasourceId,
            @ToolParam(name = "tables_used", description = "使用的表名，逗号分隔") String tablesUsed) {
        
        log.info("工具调用: sql_memory_save, query={}, sql={}", query, sql);
        
        try {
            // 1. 保存到数据库技能仓库
            List<String> tables = List.of(tablesUsed.split(","));
            skillService.recordSuccess(query, sql, datasourceId, tables);
            
            // 2. 保存到MEMORY.md文件
            String memoryEntry = buildMemoryEntry(query, sql, tablesUsed);
            appendToMemory(memoryEntry);
            
            return "SQL模式已保存到记忆中，后续相似查询可直接复用。";
            
        } catch (Exception e) {
            log.error("保存记忆失败: {}", e.getMessage(), e);
            return "保存记忆失败: " + e.getMessage();
        }
    }
    
    @Tool(name = "sql_memory_search", description = "搜索历史SQL模式，查找相似的查询。如果找到相似查询，可以直接复用其SQL。", readOnly = true)
    public String sqlMemorySearch(
            @ToolParam(name = "query", description = "用户的查询内容") String query,
            @ToolParam(name = "datasource_id", description = "数据源ID") long datasourceId) {
        
        log.info(">>> sql_memory_search 开始: query={}, datasourceId={}", query, datasourceId);
        
        try {
            // 搜索技能仓库
            var skill = skillService.findSimilarSkill(query, datasourceId);
            
            if (skill != null) {
                log.info(">>> sql_memory_search 找到技能: id={}, query={}, successRate={}, vectorId={}", 
                        skill.getId(), skill.getQuery(), skill.getSuccessRate(), skill.getVectorId());
                
                if (skill.getSuccessRate().doubleValue() >= 0.7) {
                    StringBuilder sb = new StringBuilder();
                    sb.append("找到相似的历史查询，可以直接复用SQL：\n\n");
                    sb.append("查询：").append(skill.getQuery()).append("\n");
                    sb.append("SQL：").append(skill.getGeneratedSql()).append("\n");
                    sb.append("成功率：").append(skill.getSuccessRate()).append("\n");
                    sb.append("使用次数：").append(skill.getSuccessCount()).append("\n");
                    sb.append("\n建议：直接使用此SQL执行，无需重新生成。");
                    
                    String result = sb.toString();
                    log.info(">>> sql_memory_search 返回结果: {}", result);
                    return result;
                } else {
                    log.info(">>> sql_memory_search 技能成功率过低: {}", skill.getSuccessRate());
                    return "未找到相似的历史查询。";
                }
            } else {
                log.info(">>> sql_memory_search 未找到相似查询");
                return "未找到相似的历史查询。";
            }
            
        } catch (Exception e) {
            log.error(">>> sql_memory_search 异常: {}", e.getMessage(), e);
            return "搜索记忆失败: " + e.getMessage();
        }
    }
    
    /**
     * 构建记忆条目
     */
    private String buildMemoryEntry(String query, String sql, String tablesUsed) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n### ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("- **查询**：").append(query).append("\n");
        sb.append("- **SQL**：```sql\n").append(sql).append("\n```\n");
        sb.append("- **使用的表**：").append(tablesUsed).append("\n");
        return sb.toString();
    }
    
    /**
     * 追加到MEMORY.md文件
     */
    private void appendToMemory(String content) {
        try {
            java.nio.file.Path memoryPath = Paths.get(workspace, "MEMORY.md");
            Files.write(memoryPath, content.getBytes(), StandardOpenOption.APPEND, StandardOpenOption.CREATE);
            log.info("记忆已保存到: {}", memoryPath.toAbsolutePath());
        } catch (Exception e) {
            log.warn("保存到MEMORY.md失败: {}", e.getMessage());
        }
    }
    
    /**
     * 格式化查询结果
     */
    private String formatResult(List<java.util.Map<String, Object>> data) {
        if (data == null || data.isEmpty()) {
            return "无数据";
        }
        
        StringBuilder sb = new StringBuilder();
        
        // 表头
        java.util.Map<String, Object> firstRow = data.get(0);
        List<String> columns = new java.util.ArrayList<>(firstRow.keySet());
        sb.append(String.join(" | ", columns)).append("\n");
        sb.append("-".repeat(columns.size() * 15)).append("\n");
        
        // 数据行
        for (java.util.Map<String, Object> row : data) {
            List<String> values = columns.stream()
                    .map(col -> String.valueOf(row.getOrDefault(col, "NULL")))
                    .collect(Collectors.toList());
            sb.append(String.join(" | ", values)).append("\n");
        }
        
        return sb.toString();
    }
}
