package com.text2sql.agent.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 技能仓库实体
 */
@Data
@TableName("skill_repository")
public class SkillRepository {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private String skillName;
    
    private String skillType;
    
    private String description;
    
    private String query;
    
    private String generatedSql;
    
    private String skillContent;
    
    private Long datasourceId;
    
    private Integer successCount;
    
    private Integer failureCount;
    
    private BigDecimal successRate;
    
    private String vectorId;
    
    private Integer status;
    
    private Long createdBy;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
