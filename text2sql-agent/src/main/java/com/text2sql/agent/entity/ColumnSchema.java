package com.text2sql.agent.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 字段结构元数据实体
 */
@Data
@TableName("column_schema")
public class ColumnSchema {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private Long tableSchemaId;
    
    private String columnName;
    
    private String columnType;
    
    private Integer columnLength;
    
    private Integer columnPrecision;
    
    private Integer columnScale;
    
    private Integer isNullable;
    
    private Integer isPrimaryKey;
    
    private Integer isForeignKey;
    
    private String foreignKeyTable;
    
    private String foreignKeyColumn;
    
    private String defaultValue;
    
    private String columnComment;
    
    private String columnDescription;
    
    private String vectorId;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
