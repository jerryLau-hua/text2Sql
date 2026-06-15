package com.text2sql.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.text2sql.agent.entity.QueryTemplate;
import org.apache.ibatis.annotations.Mapper;

/**
 * 查询模板Mapper
 */
@Mapper
public interface QueryTemplateMapper extends BaseMapper<QueryTemplate> {
}
