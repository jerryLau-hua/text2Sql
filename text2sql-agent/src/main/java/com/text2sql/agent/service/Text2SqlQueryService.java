package com.text2sql.agent.service;

import com.text2sql.agent.dto.QueryRequest;
import com.text2sql.agent.dto.QueryResponse;
import com.text2sql.agent.entity.ColumnSchema;
import com.text2sql.agent.entity.DatasourceConfig;
import com.text2sql.agent.entity.QueryHistory;
import com.text2sql.agent.entity.SkillRepository;
import com.text2sql.agent.mapper.QueryHistoryMapper;
import com.text2sql.agent.rag.RagService;
import com.text2sql.agent.rag.RagService.SchemaSearchResult;
import com.text2sql.agent.service.QueryRewriteService.QueryRewriteResult;
import com.text2sql.agent.service.SqlExecutionService.SqlExecutionResult;
import com.text2sql.agent.service.SqlGenerationService.SqlGenerationResult;
import com.text2sql.agent.safety.SqlSafetyGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 查询服务 - 完整的Text2SQL查询流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Text2SqlQueryService {
    
    private final DatasourceService datasourceService;
    private final SchemaService schemaService;
    private final RagService ragService;
    private final SqlGenerationService sqlGenerationService;
    private final SqlExecutionService sqlExecutionService;
    private final SqlSafetyGuard sqlSafetyGuard;
    private final QueryRewriteService queryRewriteService;
    private final Skill沉淀Service skillService;
    private final UnifiedMemoryService unifiedMemoryService;
    private final QueryHistoryMapper queryHistoryMapper;
    
    /**
     * 执行自然语言查询
     */
    @Transactional
    public QueryResponse executeQuery(QueryRequest request) {
        log.info("执行查询: query={}, datasourceId={}", request.getQuery(), request.getDatasourceId());
        long startTime = System.currentTimeMillis();
        
        // 1. 先验证数据源是否存在
        DatasourceConfig config = datasourceService.getDatasourceById(request.getDatasourceId());
        if (config == null) {
            QueryResponse response = new QueryResponse();
            response.setSuccess(false);
            response.setErrorMessage("数据源不存在: datasourceId=" + request.getDatasourceId());
            return response;
        }
        
        // 获取用户ID
        Long userId = getCurrentUserId();
        
        // 2. 创建查询历史记录
        QueryHistory history = new QueryHistory();
        history.setUserId(userId);
        history.setDatasourceId(request.getDatasourceId());
        history.setQueryText(request.getQuery());
        history.setExecutionStatus(0);
        history.setRetryCount(0);
        history.setCreatedAt(LocalDateTime.now());
        queryHistoryMapper.insert(history);
        
        try {
            // 3. Query改写
            QueryRewriteResult rewriteResult = queryRewriteService.rewrite(request.getQuery());
            String mainQuery = rewriteResult.getMainQuery();
            
            // 3. 检查是否有高成功率的技能
            SkillRepository skill = skillService.findSimilarSkill(mainQuery, request.getDatasourceId());
            if (skill != null && skill.getSuccessRate().doubleValue() >= 0.8) {
                log.info("使用历史成功SQL模式: skillId={}", skill.getId());
                
                // 直接使用存储的SQL
                String skillSql = skill.getGeneratedSql();
                if (skillSql != null && !skillSql.isEmpty()) {
                    SqlExecutionResult execResult = sqlExecutionService.execute(skillSql, config, request.getMaxRows());
                    if (execResult.isSuccess()) {
                        skillService.recordSuccess(mainQuery, skillSql, request.getDatasourceId(), List.of());
                        long totalTime = System.currentTimeMillis() - startTime;
                        return updateHistoryAndReturn(history, true, skillSql, execResult.getData(), null, totalTime, null);
                    }
                }
            }
            
            // 4. Schema检索
            List<SchemaSearchResult> schemas = ragService.hybridSearch(mainQuery, request.getDatasourceId());
            if (schemas.isEmpty()) {
                return updateHistoryAndReturn(history, false, null, null, "未找到相关的表结构", 0, null);
            }
            
            // 5. 获取字段信息
            List<Long> tableIds = schemas.stream()
                    .map(SchemaSearchResult::getTableId)
                    .collect(Collectors.toList());
            List<ColumnSchema> allColumns = schemaService.listColumnSchemasByTableIds(tableIds);
            
            // 6. SQL生成
            SqlGenerationResult genResult = sqlGenerationService.generateSql(mainQuery, schemas, allColumns);
            String sql = genResult.getSql();
            
            // 7. SQL安全检查
            SqlSafetyGuard.SafetyCheckResult safetyResult = sqlSafetyGuard.check(sql);
            if (!safetyResult.isPassed()) {
                log.warn("SQL安全检查失败: {}", safetyResult.getMessage());
                // 安全检查失败时不返回SQL，只返回错误信息
                return updateHistoryAndReturn(history, false, null, null, 
                        "安全检查失败: " + safetyResult.getMessage(), 0, null);
            }
            
            // 8. SQL执行（支持重试）
            SqlExecutionResult execResult = null;
            int retryCount = 0;
            int maxRetries = 2;
            
            while (retryCount <= maxRetries) {
                execResult = sqlExecutionService.execute(sql, config, request.getMaxRows());
                
                if (execResult.isSuccess()) {
                    // 记录成功 - 使用统一记忆管理
                    unifiedMemoryService.saveSuccessfulPattern(mainQuery, sql, request.getDatasourceId(), genResult.getTablesUsed());
                    break;
                }
                
                // 如果执行失败，尝试纠错
                if (retryCount < maxRetries) {
                    log.info("SQL执行失败，尝试纠错: retry={}", retryCount + 1);
                    sql = sqlGenerationService.fixSql(sql, execResult.getErrorMessage(), mainQuery, schemas, allColumns);
                    retryCount++;
                    history.setRetryCount(retryCount);
                } else {
                    // 记录失败
                    skillService.recordFailure(mainQuery, sql, request.getDatasourceId(), execResult.getErrorMessage());
                    break;
                }
            }
            
            // 8. 构建响应
            long totalTime = System.currentTimeMillis() - startTime;
            
            if (execResult.isSuccess()) {
                return updateHistoryAndReturn(history, true, sql, execResult.getData(), null, totalTime, genResult.getTablesUsed());
            } else {
                return updateHistoryAndReturn(history, false, sql, null, execResult.getErrorMessage(), totalTime, null);
            }
            
        } catch (Exception e) {
            log.error("查询执行异常: {}", e.getMessage(), e);
            long totalTime = System.currentTimeMillis() - startTime;
            return updateHistoryAndReturn(history, false, null, null, "系统异常: " + e.getMessage(), totalTime, null);
        }
    }
    
    /**
     * 获取当前用户ID（从JWT过滤器设置的请求属性中获取）
     */
    private Long getCurrentUserId() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                // 从JWT过滤器设置的属性中获取
                Object userId = attributes.getRequest().getAttribute("currentUserId");
                if (userId instanceof Long) {
                    return (Long) userId;
                }
            }
        } catch (Exception e) {
            log.warn("获取用户ID失败: {}", e.getMessage());
        }
        
        // 未登录时返回null
        return null;
    }
    
    
    /**
     * 更新历史记录并返回响应
     */
    private QueryResponse updateHistoryAndReturn(QueryHistory history, boolean success, String sql, 
                                                  List<java.util.Map<String, Object>> data, 
                                                  String errorMessage, long totalTime,
                                                  List<String> schemaUsed) {
        // 更新历史记录
        history.setGeneratedSql(sql);
        history.setExecutionStatus(success ? 1 : 2);
        history.setErrorMessage(errorMessage);
        history.setExecutionTime((int) totalTime);
        if (data != null) {
            history.setResultRowCount(data.size());
        }
        if (schemaUsed != null) {
            history.setSchemaUsed(String.join(",", schemaUsed));
        }
        queryHistoryMapper.updateById(history);
        
        // 构建响应
        QueryResponse response = new QueryResponse();
        response.setSuccess(success);
        response.setSql(sql);
        response.setData(data);
        response.setRowCount(data != null ? data.size() : 0);
        response.setExecutionTime((int) totalTime);
        response.setErrorMessage(errorMessage);
        response.setSchemaUsed(schemaUsed);
        
        return response;
    }
}
