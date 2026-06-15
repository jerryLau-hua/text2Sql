package com.text2sql.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.text2sql.agent.entity.DatasourceConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 数据源配置Mapper
 */
@Mapper
public interface DatasourceConfigMapper extends BaseMapper<DatasourceConfig> {
}
