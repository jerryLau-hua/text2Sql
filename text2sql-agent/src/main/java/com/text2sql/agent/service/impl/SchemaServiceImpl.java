package com.text2sql.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.text2sql.agent.entity.ColumnSchema;
import com.text2sql.agent.entity.DatasourceConfig;
import com.text2sql.agent.entity.TableSchema;
import com.text2sql.agent.mapper.ColumnSchemaMapper;
import com.text2sql.agent.mapper.TableSchemaMapper;
import com.text2sql.agent.service.DatasourceService;
import com.text2sql.agent.service.SchemaService;
import com.text2sql.agent.service.SchemaSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Schema服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SchemaServiceImpl extends ServiceImpl<TableSchemaMapper, TableSchema> 
    implements SchemaService {
    
    private final ColumnSchemaMapper columnSchemaMapper;
    private final DatasourceService datasourceService;
    private final SchemaSyncService schemaSyncService;
    
    @Override
    @Transactional
    public void syncSchema(Long datasourceId) {
        DatasourceConfig config = datasourceService.getDatasourceById(datasourceId);
        if (config == null) {
            throw new RuntimeException("数据源不存在");
        }
        schemaSyncService.syncSchema(datasourceId, config);
    }
    
    @Override
    public List<TableSchema> listTableSchemas(Long datasourceId) {
        return list(new LambdaQueryWrapper<TableSchema>()
                .eq(TableSchema::getDatasourceId, datasourceId)
                .eq(TableSchema::getSyncStatus, 1));
    }
    
    @Override
    public List<ColumnSchema> listColumnSchemas(Long tableSchemaId) {
        return columnSchemaMapper.selectList(
                new LambdaQueryWrapper<ColumnSchema>()
                        .eq(ColumnSchema::getTableSchemaId, tableSchemaId));
    }
    
    @Override
    public List<ColumnSchema> listColumnSchemasByTableIds(List<Long> tableSchemaIds) {
        if (tableSchemaIds == null || tableSchemaIds.isEmpty()) {
            return List.of();
        }
        return columnSchemaMapper.selectList(
                new LambdaQueryWrapper<ColumnSchema>()
                        .in(ColumnSchema::getTableSchemaId, tableSchemaIds));
    }
    
    @Override
    public TableSchema getTableSchemaByName(Long datasourceId, String tableName) {
        return getOne(new LambdaQueryWrapper<TableSchema>()
                .eq(TableSchema::getDatasourceId, datasourceId)
                .eq(TableSchema::getTableName, tableName));
    }
    
    @Override
    public TableSchema getTableSchemaWithColumns(Long tableSchemaId) {
        TableSchema table = getById(tableSchemaId);
        if (table != null) {
            List<ColumnSchema> columns = listColumnSchemas(tableSchemaId);
            // 可以将columns设置到table的扩展字段中
        }
        return table;
    }
}
