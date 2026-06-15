package com.text2sql.agent.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 表结构元数据实体
 */
@Data
@TableName("table_schema")
public class TableSchema {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private Long datasourceId;
    
    private String tableName;
    
    private String tableComment;
    
    private String tableType;
    
    private Long rowCount;
    
    private String schemaDescription;
    
    private String vectorId;
    
    private Integer syncStatus;
    
    private LocalDateTime lastSyncTime;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
