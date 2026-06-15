package com.text2sql.agent.service;

import com.text2sql.agent.entity.SkillRepository;
import com.text2sql.agent.rag.RagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统一记忆管理服务
 * 
 * 整合三种持久化方式：
 * 1. 数据库表（skill_repository）- 结构化数据
 * 2. 向量存储（Qdrant）- 语义检索
 * 3. Agent记忆（MEMORY.md）- 非结构化知识
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UnifiedMemoryService {
    
    private final Skill沉淀Service skillService;
    private final RagService ragService;
    
    @Value("${agentscope.workspace:.agentscope/workspace}")
    private String workspace;
    
    /**
     * 保存成功的SQL模式（统一入口）
     */
    public void saveSuccessfulPattern(String query, String sql, Long datasourceId, List<String> tablesUsed) {
        log.info("保存成功SQL模式: query={}", query);
        
        try {
            // 1. 保存到数据库（结构化）
            skillService.recordSuccess(query, sql, datasourceId, tablesUsed);
            log.info("已保存到数据库: skill_repository");
            
            // 2. 保存到向量存储（语义检索）
            // 注意：这里需要Embedding服务，暂时跳过
            // ragService.indexSkill(skill);
            log.info("向量存储待实现");
            
            // 3. 保存到Agent记忆（非结构化）
            saveToMemory(query, sql, tablesUsed);
            log.info("已保存到Agent记忆: MEMORY.md");
            
            log.info("SQL模式保存完成: query={}", query);
            
        } catch (Exception e) {
            log.error("保存SQL模式失败: {}", e.getMessage(), e);
        }
    }
    
    /**
     * 搜索相似的SQL模式（统一入口）
     */
    public SearchResult searchSimilarPattern(String query, Long datasourceId) {
        log.info("搜索相似SQL模式: query={}", query);
        
        SearchResult result = new SearchResult();
        
        try {
            // 1. 从数据库搜索（精确匹配）
            SkillRepository dbResult = skillService.findSimilarSkill(query, datasourceId);
            if (dbResult != null && dbResult.getSuccessRate().doubleValue() >= 0.7) {
                result.setFound(true);
                result.setSql(dbResult.getGeneratedSql());
                result.setSource("database");
                result.setSuccessRate(dbResult.getSuccessRate().doubleValue());
                log.info("从数据库找到匹配: skillId={}", dbResult.getId());
                return result;
            }
            
            // 2. 从向量存储搜索（语义匹配）
            // 注意：这里需要向量检索，暂时跳过
            log.info("向量检索待实现");
            
            // 3. 从Agent记忆搜索（文本匹配）
            String memoryResult = searchMemory(query);
            if (memoryResult != null) {
                result.setFound(true);
                result.setSql(memoryResult);
                result.setSource("memory");
                result.setSuccessRate(0.8);
                log.info("从Agent记忆找到匹配");
                return result;
            }
            
            result.setFound(false);
            log.info("未找到匹配的SQL模式");
            return result;
            
        } catch (Exception e) {
            log.error("搜索SQL模式失败: {}", e.getMessage(), e);
            result.setFound(false);
            return result;
        }
    }
    
    /**
     * 保存到Agent记忆
     */
    private void saveToMemory(String query, String sql, List<String> tablesUsed) {
        try {
            String memoryEntry = buildMemoryEntry(query, sql, tablesUsed);
            
            // 保存到MEMORY.md
            java.nio.file.Path memoryPath = Paths.get(workspace, "MEMORY.md");
            Files.write(memoryPath, memoryEntry.getBytes(), StandardOpenOption.APPEND, StandardOpenOption.CREATE);
            
            // 保存到每日记忆
            String dailyMemory = buildDailyMemory(query, sql, tablesUsed);
            java.nio.file.Path dailyPath = Paths.get(workspace, "memory", 
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) + ".md");
            Files.createDirectories(dailyPath.getParent());
            Files.write(dailyPath, dailyMemory.getBytes(), StandardOpenOption.APPEND, StandardOpenOption.CREATE);
            
            log.info("已保存到Agent记忆");
            
        } catch (Exception e) {
            log.warn("保存到Agent记忆失败: {}", e.getMessage());
        }
    }
    
    /**
     * 从Agent记忆搜索
     */
    private String searchMemory(String query) {
        try {
            java.nio.file.Path memoryPath = Paths.get(workspace, "MEMORY.md");
            if (!Files.exists(memoryPath)) {
                return null;
            }
            
            String content = Files.readString(memoryPath);
            
            // 简单的文本匹配
            String[] lines = content.split("\n");
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].contains("查询") && lines[i].contains(query)) {
                    // 找到匹配的SQL
                    for (int j = i; j < Math.min(i + 10, lines.length); j++) {
                        if (lines[j].contains("sql") || lines[j].contains("SELECT")) {
                            return lines[j].trim();
                        }
                    }
                }
            }
            
            return null;
            
        } catch (Exception e) {
            log.warn("搜索Agent记忆失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 构建记忆条目
     */
    private String buildMemoryEntry(String query, String sql, List<String> tablesUsed) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n### ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("- **查询**：").append(query).append("\n");
        sb.append("- **SQL**：```sql\n").append(sql).append("\n```\n");
        sb.append("- **使用的表**：").append(String.join(", ", tablesUsed)).append("\n");
        return sb.toString();
    }
    
    /**
     * 构建每日记忆条目
     */
    private String buildDailyMemory(String query, String sql, List<String> tablesUsed) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n## ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))).append("\n");
        sb.append("- **查询**：").append(query).append("\n");
        sb.append("- **SQL**：```sql\n").append(sql).append("\n```\n");
        sb.append("- **使用的表**：").append(String.join(", ", tablesUsed)).append("\n");
        return sb.toString();
    }
    
    /**
     * 搜索结果
     */
    @lombok.Data
    public static class SearchResult {
        private boolean found;
        private String sql;
        private String source;  // database, vector, memory
        private double successRate;
    }
}
