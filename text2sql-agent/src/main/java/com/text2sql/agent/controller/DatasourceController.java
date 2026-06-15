package com.text2sql.agent.controller;

import com.text2sql.agent.annotation.RequireRole;
import com.text2sql.agent.entity.DatasourceConfig;
import com.text2sql.agent.service.DatasourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 数据源控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/datasource")
@RequiredArgsConstructor
public class DatasourceController {
    
    private final DatasourceService datasourceService;
    
    // 输入验证正则
    private static final Pattern HOST_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]+$");
    private static final Pattern DB_NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+$");
    
    /**
     * 获取所有可用数据源
     */
    @GetMapping
    public ResponseEntity<List<DatasourceConfig>> listDatasources() {
        List<DatasourceConfig> datasources = datasourceService.listAvailableDatasources();
        datasources.forEach(this::maskSensitiveFields);
        return ResponseEntity.ok(datasources);
    }
    
    /**
     * 获取数据源详情
     */
    @GetMapping("/{id}")
    public ResponseEntity<DatasourceConfig> getDatasource(@PathVariable Long id) {
        DatasourceConfig config = datasourceService.getDatasourceById(id);
        if (config == null) {
            return ResponseEntity.notFound().build();
        }
        maskSensitiveFields(config);
        return ResponseEntity.ok(config);
    }
    
    /**
     * 创建数据源（需要管理员权限）
     */
    @PostMapping
    @RequireRole("ADMIN")
    public ResponseEntity<?> createDatasource(@RequestBody DatasourceConfig config) {
        // 输入验证
        String validationError = validateInput(config);
        if (validationError != null) {
            return ResponseEntity.badRequest().body(validationError);
        }
        
        // 自动生成 JDBC URL
        if (config.getJdbcUrl() == null || config.getJdbcUrl().isEmpty()) {
            config.setJdbcUrl(buildJdbcUrl(config));
        }
        
        // 设置默认状态
        if (config.getStatus() == null) {
            config.setStatus(1);
        }
        
        datasourceService.save(config);
        maskSensitiveFields(config);
        return ResponseEntity.ok(config);
    }
    
    /**
     * 更新数据源（需要管理员权限）
     */
    @PutMapping("/{id}")
    @RequireRole("ADMIN")
    public ResponseEntity<?> updateDatasource(
            @PathVariable Long id, 
            @RequestBody DatasourceConfig config) {
        
        // 输入验证
        String validationError = validateInput(config);
        if (validationError != null) {
            return ResponseEntity.badRequest().body(validationError);
        }
        
        config.setId(id);
        
        // 自动生成 JDBC URL
        if (config.getJdbcUrl() == null || config.getJdbcUrl().isEmpty()) {
            config.setJdbcUrl(buildJdbcUrl(config));
        }
        
        datasourceService.updateById(config);
        maskSensitiveFields(config);
        return ResponseEntity.ok(config);
    }
    
    /**
     * 删除数据源（需要管理员权限）
     */
    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public ResponseEntity<Void> deleteDatasource(@PathVariable Long id) {
        datasourceService.removeById(id);
        return ResponseEntity.ok().build();
    }
    
    /**
     * 测试数据源连接
     */
    @PostMapping("/{id}/test")
    public ResponseEntity<Boolean> testConnection(@PathVariable Long id) {
        boolean result = datasourceService.testConnection(id);
        return ResponseEntity.ok(result);
    }
    
    /**
     * 输入验证
     */
    private String validateInput(DatasourceConfig config) {
        if (config.getName() == null || config.getName().trim().isEmpty()) {
            return "名称不能为空";
        }
        if (config.getName().length() > 100) {
            return "名称长度不能超过100";
        }
        if (config.getDbType() == null || config.getDbType().trim().isEmpty()) {
            return "数据库类型不能为空";
        }
        if (config.getHost() == null || config.getHost().trim().isEmpty()) {
            return "主机不能为空";
        }
        if (!HOST_PATTERN.matcher(config.getHost()).matches()) {
            return "主机格式不合法";
        }
        if (config.getPort() == null || config.getPort() < 1 || config.getPort() > 65535) {
            return "端口必须在1-65535之间";
        }
        if (config.getDatabaseName() == null || config.getDatabaseName().trim().isEmpty()) {
            return "数据库名不能为空";
        }
        if (!DB_NAME_PATTERN.matcher(config.getDatabaseName()).matches()) {
            return "数据库名格式不合法，只允许字母、数字、下划线、横线";
        }
        if (config.getUsername() == null || config.getUsername().trim().isEmpty()) {
            return "用户名不能为空";
        }
        if (!USERNAME_PATTERN.matcher(config.getUsername()).matches()) {
            return "用户名格式不合法";
        }
        if (config.getPassword() == null || config.getPassword().trim().isEmpty()) {
            return "密码不能为空";
        }
        return null;
    }
    
    /**
     * 构建 JDBC URL
     */
    private String buildJdbcUrl(DatasourceConfig config) {
        String dbType = config.getDbType();
        String host = config.getHost();
        Integer port = config.getPort();
        String dbName = config.getDatabaseName();
        
        if (dbType == null || host == null || port == null || dbName == null) {
            return null;
        }
        
        // 已通过验证，直接构建URL
        return switch (dbType.toUpperCase()) {
            case "MYSQL" -> String.format(
                "jdbc:mysql://%s:%d/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai", 
                host, port, dbName);
            case "POSTGRESQL" -> String.format(
                "jdbc:postgresql://%s:%d/%s", 
                host, port, dbName);
            case "ORACLE" -> String.format(
                "jdbc:oracle:thin:@%s:%d:%s", 
                host, port, dbName);
            case "SQLSERVER" -> String.format(
                "jdbc:sqlserver://%s:%d;databaseName=%s", 
                host, port, dbName);
            default -> null;
        };
    }
    
    /**
     * 脱敏敏感字段
     */
    private void maskSensitiveFields(DatasourceConfig config) {
        if (config.getPassword() != null && !config.getPassword().isEmpty()) {
            config.setPassword("***");
        }
        // JDBC URL 中也可能包含敏感信息，脱敏处理
        if (config.getJdbcUrl() != null && config.getJdbcUrl().contains("password=")) {
            config.setJdbcUrl(config.getJdbcUrl().replaceAll("password=[^&]*", "password=***"));
        }
    }
}
