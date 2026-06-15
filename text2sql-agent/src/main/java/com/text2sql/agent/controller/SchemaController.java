package com.text2sql.agent.controller;

import com.text2sql.agent.entity.ColumnSchema;
import com.text2sql.agent.entity.DatasourceConfig;
import com.text2sql.agent.entity.TableSchema;
import com.text2sql.agent.rag.RagService;
import com.text2sql.agent.rag.RagService.SchemaSearchResult;
import com.text2sql.agent.service.DatasourceService;
import com.text2sql.agent.service.SchemaService;
import com.text2sql.agent.service.SchemaSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Schema控制器
 */
@RestController
@RequestMapping("/api/v1/schema")
@RequiredArgsConstructor
public class SchemaController {
    
    private final SchemaService schemaService;
    private final SchemaSyncService schemaSyncService;
    private final DatasourceService datasourceService;
    private final RagService ragService;
    
    /**
     * 同步数据源Schema
     */
    @PostMapping("/sync/{datasourceId}")
    public ResponseEntity<String> syncSchema(@PathVariable Long datasourceId) {
        DatasourceConfig config = datasourceService.getDatasourceById(datasourceId);
        if (config == null) {
            return ResponseEntity.notFound().build();
        }
        
        try {
            schemaSyncService.syncSchema(datasourceId, config);
            return ResponseEntity.ok("Schema同步成功");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Schema同步失败: " + e.getMessage());
        }
    }
    
    /**
     * 获取数据源的所有表结构
     */
    @GetMapping("/tables/{datasourceId}")
    public ResponseEntity<List<TableSchema>> listTableSchemas(@PathVariable Long datasourceId) {
        List<TableSchema> tables = schemaService.listTableSchemas(datasourceId);
        return ResponseEntity.ok(tables);
    }
    
    /**
     * 获取表的所有字段结构
     */
    @GetMapping("/columns/{tableSchemaId}")
    public ResponseEntity<List<ColumnSchema>> listColumnSchemas(@PathVariable Long tableSchemaId) {
        List<ColumnSchema> columns = schemaService.listColumnSchemas(tableSchemaId);
        return ResponseEntity.ok(columns);
    }
    
    /**
     * 获取表详情
     */
    @GetMapping("/tables/detail/{tableId}")
    public ResponseEntity<TableSchema> getTableDetail(@PathVariable Long tableId) {
        TableSchema table = schemaService.getById(tableId);
        if (table == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(table);
    }
    
    /**
     * 根据表名获取表结构
     */
    @GetMapping("/table/{datasourceId}/{tableName}")
    public ResponseEntity<TableSchema> getTableSchema(
            @PathVariable Long datasourceId,
            @PathVariable String tableName) {
        TableSchema table = schemaService.getTableSchemaByName(datasourceId, tableName);
        if (table == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(table);
    }
    
    /**
     * 检索相关Schema（向量检索）
     */
    @GetMapping("/search")
    public ResponseEntity<List<SchemaSearchResult>> searchSchema(
            @RequestParam String query,
            @RequestParam Long datasourceId) {
        List<SchemaSearchResult> results = ragService.search(query, datasourceId);
        return ResponseEntity.ok(results);
    }
    
    /**
     * 混合检索Schema（向量 + 关键词）
     */
    @GetMapping("/hybrid-search")
    public ResponseEntity<List<SchemaSearchResult>> hybridSearchSchema(
            @RequestParam String query,
            @RequestParam Long datasourceId) {
        List<SchemaSearchResult> results = ragService.hybridSearch(query, datasourceId);
        return ResponseEntity.ok(results);
    }
}
