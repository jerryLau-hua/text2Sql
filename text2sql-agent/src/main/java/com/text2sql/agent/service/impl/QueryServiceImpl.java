package com.text2sql.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.text2sql.agent.dto.QueryRequest;
import com.text2sql.agent.dto.QueryResponse;
import com.text2sql.agent.entity.QueryHistory;
import com.text2sql.agent.mapper.QueryHistoryMapper;
import com.text2sql.agent.service.QueryService;
import com.text2sql.agent.service.Text2SqlQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 查询服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QueryServiceImpl extends ServiceImpl<QueryHistoryMapper, QueryHistory> 
    implements QueryService {
    
    private final Text2SqlQueryService text2SqlQueryService;
    
    @Override
    public QueryResponse executeQuery(QueryRequest request) {
        log.info("执行查询: {}", request.getQuery());
        
        // 调用Text2SqlQueryService执行查询
        return text2SqlQueryService.executeQuery(request);
    }
    
    @Override
    public List<QueryHistory> getUserQueryHistory(Long userId, int limit) {
        return list(new LambdaQueryWrapper<QueryHistory>()
                .eq(QueryHistory::getUserId, userId)
                .orderByDesc(QueryHistory::getCreatedAt)
                .last("LIMIT " + limit));
    }
    
    @Override
    public QueryHistory getQueryHistoryById(Long id) {
        return getById(id);
    }
}
