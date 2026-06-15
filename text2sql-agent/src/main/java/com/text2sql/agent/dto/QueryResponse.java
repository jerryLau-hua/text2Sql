package com.text2sql.agent.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * 查询响应DTO
 */
@Data
public class QueryResponse {
    
    /**
     * 是否成功
     */
    private boolean success;
    
    /**
     * 生成的SQL
     */
    private String sql;
    
    /**
     * 查询结果数据
     */
    private List<Map<String, Object>> data;
    
    /**
     * 结果行数
     */
    private Integer rowCount;
    
    /**
     * 执行时间（毫秒）
     */
    private Integer executionTime;
    
    /**
     * 使用的表结构
     */
    private List<String> schemaUsed;
    
    /**
     * 错误信息
     */
    private String errorMessage;
}
