package com.text2sql.agent.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 数据源配置实体
 */
@Data
@TableName("datasource_config")
public class DatasourceConfig {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private String name;
    
    private String dbType;
    
    private String host;
    
    private Integer port;
    
    private String databaseName;
    
    private String username;
    
    private String password;
    
    private String jdbcUrl;
    
    private Integer connectionPoolSize;
    
    private Integer maxWaitTime;
    
    private Integer status;
    
    private String description;
    
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    
    @TableLogic
    private Integer deleted;
}
