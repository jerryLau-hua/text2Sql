package com.text2sql.agent.service;

import com.text2sql.agent.entity.ColumnSchema;
import com.text2sql.agent.entity.DatasourceConfig;
import com.text2sql.agent.entity.TableSchema;
import com.text2sql.agent.mapper.ColumnSchemaMapper;
import com.text2sql.agent.mapper.TableSchemaMapper;
import com.text2sql.agent.rag.RagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Schema同步服务 - 从目标数据库抽取表结构
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SchemaSyncService {
    
    private final TableSchemaMapper tableSchemaMapper;
    private final ColumnSchemaMapper columnSchemaMapper;
    private final RagService ragService;
    
    /**
     * 同步数据源的Schema
     */
    @Transactional
    public void syncSchema(Long datasourceId, DatasourceConfig config) {
        log.info("开始同步Schema: datasourceId={}, db={}", datasourceId, config.getDatabaseName());
        
        try (Connection conn = getConnection(config)) {
            // 1. 获取所有表
            List<TableSchema> tables = fetchTables(conn, datasourceId, config.getDatabaseName());
            log.info("获取到 {} 张表", tables.size());
            
            // 2. 保存表结构
            for (TableSchema table : tables) {
                // 检查是否已存在
                TableSchema existing = tableSchemaMapper.selectOne(
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TableSchema>()
                                .eq(TableSchema::getDatasourceId, datasourceId)
                                .eq(TableSchema::getTableName, table.getTableName()));
                
                if (existing != null) {
                    // 更新
                    table.setId(existing.getId());
                    table.setUpdatedAt(LocalDateTime.now());
                    tableSchemaMapper.updateById(table);
                } else {
                    // 新增
                    table.setCreatedAt(LocalDateTime.now());
                    table.setUpdatedAt(LocalDateTime.now());
                    tableSchemaMapper.insert(table);
                }
                
                // 3. 获取表的字段
                List<ColumnSchema> columns = fetchColumns(conn, table.getId(), config.getDatabaseName(), table.getTableName());
                log.info("表 {} 获取到 {} 个字段", table.getTableName(), columns.size());
                
                // 4. 保存字段结构
                for (ColumnSchema column : columns) {
                    ColumnSchema existingColumn = columnSchemaMapper.selectOne(
                            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ColumnSchema>()
                                    .eq(ColumnSchema::getTableSchemaId, table.getId())
                                    .eq(ColumnSchema::getColumnName, column.getColumnName()));
                    
                    if (existingColumn != null) {
                        column.setId(existingColumn.getId());
                        column.setUpdatedAt(LocalDateTime.now());
                        columnSchemaMapper.updateById(column);
                    } else {
                        column.setCreatedAt(LocalDateTime.now());
                        column.setUpdatedAt(LocalDateTime.now());
                        columnSchemaMapper.insert(column);
                    }
                }
                
                // 5. 构建Schema描述并向量化
                String description = buildSchemaDescription(table, columns);
                table.setSchemaDescription(description);
                table.setSyncStatus(1);
                table.setLastSyncTime(LocalDateTime.now());
                tableSchemaMapper.updateById(table);
                
                // 6. 向量化
                ragService.indexSchema(table, columns);
            }
            
            log.info("Schema同步完成: datasourceId={}", datasourceId);
            
        } catch (Exception e) {
            log.error("Schema同步失败: {}", e.getMessage(), e);
            throw new RuntimeException("Schema同步失败: " + e.getMessage(), e);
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
        
        // 确保URL包含字符集参数（JDBC使用UTF-8，不是utf8mb4）
        if (!jdbcUrl.contains("characterEncoding")) {
            jdbcUrl += jdbcUrl.contains("?") ? "&characterEncoding=UTF-8" : "?characterEncoding=UTF-8";
        }
        
        Connection conn = DriverManager.getConnection(jdbcUrl, config.getUsername(), config.getPassword());
        
        // 设置连接字符集
        try (java.sql.Statement stmt = conn.createStatement()) {
            stmt.execute("SET NAMES utf8mb4");
        }
        
        return conn;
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
     * 获取所有表
     */
    private List<TableSchema> fetchTables(Connection conn, Long datasourceId, String databaseName) throws SQLException {
        List<TableSchema> tables = new ArrayList<>();
        
        // 系统表/视图前缀，需要过滤
        java.util.Set<String> systemTables = java.util.Set.of(
            "datasource_config", "query_history", "table_schema", "column_schema", 
            "skill_repository", "schema_migrations", "flyway_schema_history"
        );
        
        DatabaseMetaData metaData = conn.getMetaData();
        try (ResultSet rs = metaData.getTables(databaseName, null, "%", new String[]{"TABLE", "VIEW"})) {
            while (rs.next()) {
                String tableName = rs.getString("TABLE_NAME");
                
                // 过滤系统表
                if (systemTables.contains(tableName.toLowerCase())) {
                    log.debug("跳过系统表: {}", tableName);
                    continue;
                }
                
                // 过滤以 _ 开头的临时表
                if (tableName.startsWith("_")) {
                    continue;
                }
                
                TableSchema table = new TableSchema();
                table.setDatasourceId(datasourceId);
                table.setTableName(tableName);
                table.setTableComment(rs.getString("REMARKS"));
                table.setTableType(rs.getString("TABLE_TYPE"));
                table.setSyncStatus(0);
                tables.add(table);
            }
        }
        
        return tables;
    }
    
    /**
     * 获取表的字段
     */
    private List<ColumnSchema> fetchColumns(Connection conn, Long tableSchemaId, String databaseName, String tableName) throws SQLException {
        List<ColumnSchema> columns = new ArrayList<>();
        
        DatabaseMetaData metaData = conn.getMetaData();
        
        // 获取主键
        List<String> primaryKeys = new ArrayList<>();
        try (ResultSet rs = metaData.getPrimaryKeys(databaseName, null, tableName)) {
            while (rs.next()) {
                primaryKeys.add(rs.getString("COLUMN_NAME"));
            }
        }
        
        // 获取外键
        List<ForeignKeyInfo> foreignKeys = new ArrayList<>();
        try (ResultSet rs = metaData.getImportedKeys(databaseName, null, tableName)) {
            while (rs.next()) {
                ForeignKeyInfo fk = new ForeignKeyInfo();
                fk.setColumnName(rs.getString("FKCOLUMN_NAME"));
                fk.setForeignTable(rs.getString("PKTABLE_NAME"));
                fk.setForeignColumn(rs.getString("PKCOLUMN_NAME"));
                foreignKeys.add(fk);
            }
        }
        
        // 获取字段
        try (ResultSet rs = metaData.getColumns(databaseName, null, tableName, "%")) {
            while (rs.next()) {
                ColumnSchema column = new ColumnSchema();
                column.setTableSchemaId(tableSchemaId);
                column.setColumnName(rs.getString("COLUMN_NAME"));
                column.setColumnType(rs.getString("TYPE_NAME"));
                column.setColumnLength(rs.getInt("COLUMN_SIZE"));
                column.setIsNullable("YES".equals(rs.getString("IS_NULLABLE")) ? 1 : 0);
                column.setIsPrimaryKey(primaryKeys.contains(rs.getString("COLUMN_NAME")) ? 1 : 0);
                column.setDefaultValue(rs.getString("COLUMN_DEF"));
                column.setColumnComment(rs.getString("REMARKS"));
                
                // 设置外键信息
                for (ForeignKeyInfo fk : foreignKeys) {
                    if (fk.getColumnName().equals(rs.getString("COLUMN_NAME"))) {
                        column.setIsForeignKey(1);
                        column.setForeignKeyTable(fk.getForeignTable());
                        column.setForeignKeyColumn(fk.getForeignColumn());
                        break;
                    }
                }
                
                columns.add(column);
            }
        }
        
        return columns;
    }
    
    /**
     * 构建Schema描述文本
     */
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
            
            if (column.getIsPrimaryKey() != null && column.getIsPrimaryKey() == 1) {
                colSb.append("[主键]");
            }
            
            if (column.getIsForeignKey() != null && column.getIsForeignKey() == 1) {
                colSb.append("[外键->").append(column.getForeignKeyTable()).append(".").append(column.getForeignKeyColumn()).append("]");
            }
            
            columnDescs.add(colSb.toString());
        }
        
        sb.append(String.join("、", columnDescs));
        
        return sb.toString();
    }
    
    /**
     * 外键信息
     */
    @lombok.Data
    private static class ForeignKeyInfo {
        private String columnName;
        private String foreignTable;
        private String foreignColumn;
    }
}
