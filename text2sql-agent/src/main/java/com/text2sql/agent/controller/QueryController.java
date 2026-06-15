package com.text2sql.agent.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.text2sql.agent.dto.QueryRequest;
import com.text2sql.agent.dto.QueryResponse;
import com.text2sql.agent.entity.QueryHistory;
import com.text2sql.agent.mapper.QueryHistoryMapper;
import com.text2sql.agent.service.QueryService;
import com.text2sql.agent.service.ReactQueryService;
import com.text2sql.agent.service.Text2SqlQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 查询控制器
 */
@RestController
@RequestMapping("/api/v1/query")
@RequiredArgsConstructor
public class QueryController {
    
    private final Text2SqlQueryService text2SqlQueryService;
    private final ReactQueryService reactQueryService;
    private final QueryService queryService;
    private final QueryHistoryMapper queryHistoryMapper;
    
    // 分页参数上限
    private static final int MAX_PAGE_SIZE = 100;
    
    /**
     * 执行自然语言查询（ReAct流程）
     */
    @PostMapping("/react")
    public ResponseEntity<QueryResponse> executeQueryReact(
            @Valid @RequestBody QueryRequest request,
            @RequestAttribute(value = "currentUserId", required = false) Long currentUserId) {
        // 设置用户ID
        if (currentUserId != null) {
            request.setUserId(currentUserId);
        }
        QueryResponse response = reactQueryService.executeQuery(request);
        return ResponseEntity.ok(response);
    }
    
    /**
     * 获取查询历史（分页）
     */
    @GetMapping("/history")
    public ResponseEntity<Page<QueryHistory>> getQueryHistory(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestAttribute(value = "currentUserId", required = false) Long currentUserId) {
        
        // 分页参数校验
        page = Math.max(1, page);
        size = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        
        Page<QueryHistory> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<QueryHistory> wrapper = new LambdaQueryWrapper<>();
        
        // 用户隔离：只查询当前用户的数据
        if (currentUserId != null) {
            wrapper.eq(QueryHistory::getUserId, currentUserId);
        }
        if (keyword != null && !keyword.isEmpty()) {
            keyword = keyword.replace("%", "\\%").replace("_", "\\_");
            wrapper.like(QueryHistory::getQueryText, keyword);
        }
        if (status != null) {
            wrapper.eq(QueryHistory::getExecutionStatus, status);
        }
        wrapper.orderByDesc(QueryHistory::getCreatedAt);
        
        Page<QueryHistory> result = queryHistoryMapper.selectPage(pageParam, wrapper);
        return ResponseEntity.ok(result);
    }
    
    /**
     * 获取查询历史详情
     */
    @GetMapping("/history/{id}")
    public ResponseEntity<QueryHistory> getQueryHistoryDetail(
            @PathVariable Long id,
            @RequestAttribute(value = "currentUserId", required = false) Long currentUserId) {
        QueryHistory history = queryHistoryMapper.selectById(id);
        if (history == null) {
            return ResponseEntity.notFound().build();
        }
        // 检查权限：只能查看自己的记录
        if (currentUserId != null && !history.getUserId().equals(currentUserId)) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok(history);
    }
}
