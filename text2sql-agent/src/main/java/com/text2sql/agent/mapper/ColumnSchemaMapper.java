package com.text2sql.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.text2sql.agent.entity.ColumnSchema;
import org.apache.ibatis.annotations.Mapper;

/**
 * 字段结构元数据Mapper
 */
@Mapper
public interface ColumnSchemaMapper extends BaseMapper<ColumnSchema> {
}
