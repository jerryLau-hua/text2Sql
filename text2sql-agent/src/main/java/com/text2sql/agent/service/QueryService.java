package com.text2sql.agent.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.text2sql.agent.dto.QueryRequest;
import com.text2sql.agent.dto.QueryResponse;
import com.text2sql.agent.entity.QueryHistory;
import java.util.List;

/**
 * 查询服务接口
 */
public interface QueryService extends IService<QueryHistory> {
    
    /**
     * 执行自然语言查询
     */
    QueryResponse executeQuery(QueryRequest request);
    
    /**
     * 获取用户查询历史
     */
    List<QueryHistory> getUserQueryHistory(Long userId, int limit);
    
    /**
     * 获取查询历史详情
     */
    QueryHistory getQueryHistoryById(Long id);
}
