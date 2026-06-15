package com.text2sql.agent.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 查询模板实体
 */
@Data
@TableName("query_template")
public class QueryTemplate {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private String name;
    
    private String description;
    
    private String queryText;
    
    private String sqlTemplate;
    
    private Long datasourceId;
    
    private String category;
    
    private String tags;
    
    private Integer usageCount;
    
    private Integer isPublic;
    
    private Long createdBy;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    
    @TableLogic
    private Integer deleted;
}
