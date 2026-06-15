package com.text2sql.agent.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 查询历史实体
 */
@Data
@TableName("query_history")
public class QueryHistory {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private Long userId;
    
    private Long datasourceId;
    
    private String queryText;
    
    private String generatedSql;
    
    private Integer executionStatus;
    
    private String errorMessage;
    
    private Integer resultRowCount;
    
    private Integer executionTime;
    
    private String schemaUsed;
    
    private Integer retryCount;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
