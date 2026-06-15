package com.text2sql.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 查询请求DTO
 */
@Data
public class QueryRequest {
    
    /**
     * 用户自然语言查询
     */
    @NotBlank(message = "查询内容不能为空")
    private String query;
    
    /**
     * 数据源ID
     */
    @NotNull(message = "数据源ID不能为空")
    private Long datasourceId;
    
    /**
     * 最大返回行数
     */
    private Integer maxRows = 100;
    
    /**
     * 查询超时时间（秒）
     */
    private Integer timeout = 30;
    
    /**
     * 用户ID（从JWT中获取，不需要前端传递）
     */
    private Long userId;
}
