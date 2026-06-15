package com.text2sql.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.text2sql.agent.entity.QueryHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 查询历史Mapper
 */
@Mapper
public interface QueryHistoryMapper extends BaseMapper<QueryHistory> {
}
