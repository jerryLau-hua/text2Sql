package com.text2sql.agent.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Query改写服务 - 将模糊查询转换为精确查询
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QueryRewriteService {
    
    // 同义词词典
    private static final Map<String, List<String>> SYNONYMS = new HashMap<>();
    
    static {
        // 初始化同义词词典
        SYNONYMS.put("查询", Arrays.asList("查看", "获取", "列出", "显示"));
        SYNONYMS.put("员工", Arrays.asList("职员", "人员", "职工"));
        SYNONYMS.put("部门", Arrays.asList("组织", "团队"));
        SYNONYMS.put("薪资", Arrays.asList("工资", "薪酬", "收入"));
        SYNONYMS.put("统计", Arrays.asList("汇总", "合计", "计算"));
        SYNONYMS.put("数量", Arrays.asList("个数", "总数", "count"));
        SYNONYMS.put("平均", Arrays.asList("均值", "avg"));
        SYNONYMS.put("最大", Arrays.asList("最高", "max"));
        SYNONYMS.put("最小", Arrays.asList("最低", "min"));
        SYNONYMS.put("订单", Arrays.asList("交易", "购买"));
        SYNONYMS.put("客户", Arrays.asList("顾客", "用户"));
        SYNONYMS.put("产品", Arrays.asList("商品", "货物"));
        SYNONYMS.put("金额", Arrays.asList("费用", "价格"));
        SYNONYMS.put("日期", Arrays.asList("时间", "日期"));
        SYNONYMS.put("总数", Arrays.asList("总计", "合计", "sum"));
    }
    
    /**
     * Query改写
     */
    public QueryRewriteResult rewrite(String originalQuery) {
        log.info("Query改写: {}", originalQuery);
        
        QueryRewriteResult result = new QueryRewriteResult();
        result.setOriginalQuery(originalQuery);
        
        // 1. 同义词扩展
        List<String> synonymQueries = expandSynonyms(originalQuery);
        
        // 2. 意图澄清
        List<String> intentQueries = clarifyIntent(originalQuery);
        
        // 3. 合并去重
        List<String> allQueries = new ArrayList<>();
        allQueries.add(originalQuery);
        allQueries.addAll(synonymQueries);
        allQueries.addAll(intentQueries);
        
        // 去重
        List<String> uniqueQueries = allQueries.stream().distinct().collect(Collectors.toList());
        
        result.setRewrittenQueries(uniqueQueries);
        result.setMainQuery(uniqueQueries.get(0));
        
        log.info("Query改写完成: 原始={}, 改写后={}", originalQuery, uniqueQueries);
        return result;
    }
    
    /**
     * 同义词扩展
     */
    private List<String> expandSynonyms(String query) {
        List<String> expanded = new ArrayList<>();
        
        for (Map.Entry<String, List<String>> entry : SYNONYMS.entrySet()) {
            String word = entry.getKey();
            List<String> synonyms = entry.getValue();
            
            if (query.contains(word)) {
                for (String synonym : synonyms) {
                    if (!synonym.equals(word)) {
                        expanded.add(query.replace(word, synonym));
                    }
                }
            }
        }
        
        return expanded;
    }
    
    /**
     * 意图澄清
     */
    private List<String> clarifyIntent(String query) {
        List<String> clarified = new ArrayList<>();
        
        // 如果查询过于模糊，添加具体化描述
        if (query.length() < 10) {
            clarified.add(query + "的详细信息");
            clarified.add(query + "列表");
        }
        
        // 如果没有指定排序，添加常见排序
        if (!query.contains("排序") && !query.contains("order")) {
            clarified.add(query + "按时间倒序");
        }
        
        // 如果没有指定数量限制，添加常见限制
        if (!query.contains("前") && !query.contains("top") && !query.contains("limit")) {
            clarified.add("前10条" + query);
        }
        
        return clarified;
    }
    
    /**
     * Query改写结果
     */
    @lombok.Data
    public static class QueryRewriteResult {
        private String originalQuery;
        private List<String> rewrittenQueries;
        private String mainQuery;
    }
}
