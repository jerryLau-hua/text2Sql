package com.text2sql.agent.safety;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * SQL安全检查组件
 */
@Slf4j
@Component
public class SqlSafetyGuard {
    
    @Value("${app.sql.safety.read-only:true}")
    private boolean readOnly;
    
    @Value("${app.sql.safety.blocked-keywords:INSERT,UPDATE,DELETE,DROP,ALTER,CREATE,TRUNCATE,GRANT,REVOKE}")
    private String blockedKeywords;
    
    @Value("${app.sql.safety.timeout:30}")
    private int timeout;
    
    @Value("${app.sql.safety.max-rows:1000}")
    private int maxRows;
    
    // 危险操作关键词列表
    private static final List<String> DANGEROUS_KEYWORDS = Arrays.asList(
        "DROP TABLE", "DROP DATABASE", "TRUNCATE TABLE", "ALTER TABLE",
        "DROP INDEX", "DROP VIEW", "DROP PROCEDURE", "DROP FUNCTION",
        "CREATE TABLE", "CREATE DATABASE", "CREATE INDEX", "CREATE USER",
        "GRANT ", "REVOKE ", "ALTER USER", "DROP USER"
    );
    
    // SQL注入检测关键词列表
    private static final List<String> INJECTION_KEYWORDS = Arrays.asList(
        "UNION SELECT", "UNION ALL SELECT",
        " OR 1=1", " AND 1=1", " OR '1'='1", " AND '1'='1",
        "SLEEP(", "BENCHMARK(", "WAITFOR DELAY",
        "EXTRACTVALUE(", "UPDATEXML(", "LOAD_FILE(",
        "INTO OUTFILE", "INTO DUMPFILE",
        "EXEC(", "EXECUTE(", "xp_cmdshell",
        "INFORMATION_SCHEMA", "SYSOBJECTS", "SYSCOLUMNS",
        "CONCAT(", "GROUP_CONCAT(", "CHAR("
    );
    
    // 危险函数列表
    private static final List<String> DANGEROUS_FUNCTIONS = Arrays.asList(
        "SLEEP", "BENCHMARK", "WAITFOR", "DELAY", "LOAD_FILE",
        "INTO OUTFILE", "EXEC", "EXECUTE", "xp_cmdshell",
        "DBMS_PIPE", "UTL_HTTP", "HTTP_REQUEST"
    );
    
    /**
     * SQL安全检查
     */
    public SafetyCheckResult check(String sql) {
        if (sql == null || sql.trim().isEmpty()) {
            return SafetyCheckResult.fail("SQL不能为空");
        }
        
        // 预处理：移除注释、标准化空白
        String cleanSql = preprocessSql(sql);
        String upperSql = cleanSql.toUpperCase();
        
        // 1. 只读模式检查
        if (readOnly) {
            SafetyCheckResult writeCheck = checkWriteOperations(upperSql);
            if (!writeCheck.isPassed()) {
                return writeCheck;
            }
        }
        
        // 2. 危险操作检查
        for (String keyword : DANGEROUS_KEYWORDS) {
            if (upperSql.contains(keyword)) {
                log.warn("检测到危险操作: {} in SQL: {}", keyword, sql);
                return SafetyCheckResult.fail("检测到危险操作");
            }
        }
        
        // 3. SQL注入检查
        for (String keyword : INJECTION_KEYWORDS) {
            if (upperSql.contains(keyword.toUpperCase())) {
                log.warn("检测到SQL注入风险: {} in SQL: {}", keyword, sql);
                return SafetyCheckResult.fail("检测到潜在的SQL注入风险");
            }
        }
        
        // 4. 危险函数检查
        for (String func : DANGEROUS_FUNCTIONS) {
            if (upperSql.contains(func + "(") || upperSql.contains(func + " (")) {
                log.warn("检测到危险函数: {} in SQL: {}", func, sql);
                return SafetyCheckResult.fail("检测到危险函数调用");
            }
        }
        
        // 5. 语法基本检查 - 只允许 SELECT 和 WITH...SELECT
        if (!upperSql.startsWith("SELECT") && !upperSql.startsWith("WITH")) {
            return SafetyCheckResult.fail("只允许SELECT查询");
        }
        
        // 6. 检查是否包含子查询中的写操作
        if (containsWriteInSubquery(upperSql)) {
            return SafetyCheckResult.fail("子查询中不允许包含写操作");
        }
        
        return SafetyCheckResult.pass();
    }
    
    /**
     * 检查写操作
     */
    private SafetyCheckResult checkWriteOperations(String upperSql) {
        List<String> writeKeywords = Arrays.asList(
            "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE", 
            "TRUNCATE", "GRANT", "REVOKE", "REPLACE", "MERGE"
        );
        
        for (String keyword : writeKeywords) {
            // 检查开头
            if (upperSql.startsWith(keyword + " ") || upperSql.equals(keyword)) {
                return SafetyCheckResult.fail("只读模式下不允许执行写操作");
            }
            // 检查中间位置（避免误匹配，如 "DESCRIPTION" 中的 "DELETE"）
            if (upperSql.contains(" " + keyword + " ") || 
                upperSql.contains(";" + keyword + " ") ||
                upperSql.contains(";" + keyword + ";")) {
                return SafetyCheckResult.fail("只读模式下不允许执行写操作");
            }
        }
        
        return SafetyCheckResult.pass();
    }
    
    /**
     * 检查子查询中是否包含写操作
     */
    private boolean containsWriteInSubquery(String upperSql) {
        List<String> writeKeywords = Arrays.asList(
            "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE", "TRUNCATE"
        );
        
        for (String keyword : writeKeywords) {
            if (upperSql.contains("(" + keyword + " ") || 
                upperSql.contains("(" + keyword + "(")) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * SQL预处理：移除注释、标准化空白
     */
    private String preprocessSql(String sql) {
        // 移除单行注释 (-- 和 #)
        String result = sql.replaceAll("--[^\n]*", "");
        result = result.replaceAll("#[^\n]*", "");
        
        // 移除多行注释 (/* ... */)
        result = result.replaceAll("/\\*[\\s\\S]*?\\*/", " ");
        
        // 移除MySQL条件注释 /*!...*/
        result = result.replaceAll("/\\*![\\s\\S]*?\\*/", " ");
        
        // 标准化空白字符（将换行、制表符等替换为空格）
        result = result.replaceAll("[\\s]+", " ");
        
        // 移除十六进制前缀（防止 0x44454C455445 绕过）
        result = result.replaceAll("0x[0-9a-fA-F]+", "?");
        
        return result.trim();
    }
    
    /**
     * 获取查询超时时间
     */
    public int getTimeout() {
        return timeout;
    }
    
    /**
     * 获取最大返回行数
     */
    public int getMaxRows() {
        return maxRows;
    }
    
    /**
     * 安全检查结果
     */
    public static class SafetyCheckResult {
        private boolean passed;
        private String message;
        
        public static SafetyCheckResult pass() {
            SafetyCheckResult result = new SafetyCheckResult();
            result.passed = true;
            result.message = "安全检查通过";
            return result;
        }
        
        public static SafetyCheckResult fail(String message) {
            SafetyCheckResult result = new SafetyCheckResult();
            result.passed = false;
            result.message = message;
            return result;
        }
        
        public boolean isPassed() {
            return passed;
        }
        
        public String getMessage() {
            return message;
        }
    }
}
