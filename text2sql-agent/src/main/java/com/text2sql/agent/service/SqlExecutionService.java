package com.text2sql.agent.service;

import com.text2sql.agent.entity.DatasourceConfig;
import com.text2sql.agent.safety.SqlSafetyGuard;
import com.text2sql.agent.safety.SqlSafetyGuard.SafetyCheckResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SQL执行服务 - 安全执行SQL并返回结果
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SqlExecutionService {
    
    private final SqlSafetyGuard sqlSafetyGuard;
    
    /**
     * 执行SQL
     */
    public SqlExecutionResult execute(String sql, DatasourceConfig config, int maxRows) {
        log.info("执行SQL: sql={}", sql);
        long startTime = System.currentTimeMillis();
        
        // 1. 安全检查
        SafetyCheckResult safetyResult = sqlSafetyGuard.check(sql);
        if (!safetyResult.isPassed()) {
            return SqlExecutionResult.fail("安全检查失败: " + safetyResult.getMessage());
        }
        
        // 2. 获取连接
        try (Connection conn = getConnection(config)) {
            // 3. 设置超时
            conn.setReadOnly(true);
            try (Statement stmt = conn.createStatement()) {
                stmt.setQueryTimeout(sqlSafetyGuard.getTimeout());
                stmt.setMaxRows(maxRows);
                
                // 4. 执行查询
                try (ResultSet rs = stmt.executeQuery(sql)) {
                    // 5. 获取结果
                    List<Map<String, Object>> data = new ArrayList<>();
                    ResultSetMetaData metaData = rs.getMetaData();
                    int columnCount = metaData.getColumnCount();
                    
                    while (rs.next()) {
                        Map<String, Object> row = new HashMap<>();
                        for (int i = 1; i <= columnCount; i++) {
                            row.put(metaData.getColumnLabel(i), rs.getObject(i));
                        }
                        data.add(row);
                    }
                    
                    // 6. 构建结果
                    long executionTime = System.currentTimeMillis() - startTime;
                    SqlExecutionResult result = SqlExecutionResult.success(data, executionTime);
                    
                    log.info("SQL执行完成: rows={}, time={}ms", data.size(), executionTime);
                    return result;
                }
            }
            
        } catch (SQLException e) {
            log.error("SQL执行失败: {}", e.getMessage());
            return SqlExecutionResult.fail("SQL执行失败: " + e.getMessage());
        }
    }
    
    /**
     * 获取数据库连接
     */
    private Connection getConnection(DatasourceConfig config) throws SQLException {
        String jdbcUrl = config.getJdbcUrl();
        if (jdbcUrl == null || jdbcUrl.isEmpty()) {
            jdbcUrl = buildJdbcUrl(config);
        }
        return DriverManager.getConnection(jdbcUrl, config.getUsername(), config.getPassword());
    }
    
    /**
     * 构建JDBC URL
     */
    private String buildJdbcUrl(DatasourceConfig config) {
        String dbType = config.getDbType().toLowerCase();
        switch (dbType) {
            case "mysql":
                return String.format("jdbc:mysql://%s:%d/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                        config.getHost(), config.getPort(), config.getDatabaseName());
            case "postgresql":
                return String.format("jdbc:postgresql://%s:%d/%s",
                        config.getHost(), config.getPort(), config.getDatabaseName());
            default:
                throw new RuntimeException("不支持的数据库类型: " + dbType);
        }
    }
    
    /**
     * SQL执行结果
     */
    @lombok.Data
    public static class SqlExecutionResult {
        private boolean success;
        private List<Map<String, Object>> data;
        private int rowCount;
        private long executionTime;
        private String errorMessage;
        
        public static SqlExecutionResult success(List<Map<String, Object>> data, long executionTime) {
            SqlExecutionResult result = new SqlExecutionResult();
            result.setSuccess(true);
            result.setData(data);
            result.setRowCount(data.size());
            result.setExecutionTime(executionTime);
            return result;
        }
        
        public static SqlExecutionResult fail(String errorMessage) {
            SqlExecutionResult result = new SqlExecutionResult();
            result.setSuccess(false);
            result.setErrorMessage(errorMessage);
            return result;
        }
    }
}
