package com.text2sql.agent.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.text2sql.agent.entity.DatasourceConfig;
import java.util.List;

/**
 * 数据源服务接口
 */
public interface DatasourceService extends IService<DatasourceConfig> {
    
    /**
     * 获取所有可用数据源
     */
    List<DatasourceConfig> listAvailableDatasources();
    
    /**
     * 测试数据源连接
     */
    boolean testConnection(Long datasourceId);
    
    /**
     * 根据ID获取数据源配置
     */
    DatasourceConfig getDatasourceById(Long id);
}
