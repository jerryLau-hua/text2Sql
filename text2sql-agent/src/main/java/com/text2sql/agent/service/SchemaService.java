package com.text2sql.agent.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.text2sql.agent.entity.ColumnSchema;
import com.text2sql.agent.entity.TableSchema;
import java.util.List;

/**
 * Schema服务接口
 */
public interface SchemaService extends IService<TableSchema> {
    
    /**
     * 同步数据源的Schema
     */
    void syncSchema(Long datasourceId);
    
    /**
     * 获取数据源的所有表结构
     */
    List<TableSchema> listTableSchemas(Long datasourceId);
    
    /**
     * 获取表的所有字段结构
     */
    List<ColumnSchema> listColumnSchemas(Long tableSchemaId);
    
    /**
     * 根据表ID列表获取所有字段
     */
    List<ColumnSchema> listColumnSchemasByTableIds(List<Long> tableSchemaIds);
    
    /**
     * 根据表名获取表结构
     */
    TableSchema getTableSchemaByName(Long datasourceId, String tableName);
    
    /**
     * 获取表的完整信息（包括字段）
     */
    TableSchema getTableSchemaWithColumns(Long tableSchemaId);
}
