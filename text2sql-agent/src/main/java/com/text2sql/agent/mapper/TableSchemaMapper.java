package com.text2sql.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.text2sql.agent.entity.TableSchema;
import org.apache.ibatis.annotations.Mapper;

/**
 * 表结构元数据Mapper
 */
@Mapper
public interface TableSchemaMapper extends BaseMapper<TableSchema> {
}
