package com.text2sql.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.text2sql.agent.entity.DatasourceConfig;
import com.text2sql.agent.mapper.DatasourceConfigMapper;
import com.text2sql.agent.service.DatasourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

/**
 * 数据源服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DatasourceServiceImpl extends ServiceImpl<DatasourceConfigMapper, DatasourceConfig> 
    implements DatasourceService {
    
    @Override
    public List<DatasourceConfig> listAvailableDatasources() {
        return list(new LambdaQueryWrapper<DatasourceConfig>()
                .eq(DatasourceConfig::getStatus, 1)
                .eq(DatasourceConfig::getDeleted, 0));
    }
    
    @Override
    public boolean testConnection(Long datasourceId) {
        DatasourceConfig config = getById(datasourceId);
        if (config == null) {
            return false;
        }
        
        try (Connection conn = DriverManager.getConnection(
                config.getJdbcUrl(), config.getUsername(), config.getPassword())) {
            return conn.isValid(5);
        } catch (Exception e) {
            log.error("测试数据源连接失败: {}", e.getMessage());
            return false;
        }
    }
    
    @Override
    public DatasourceConfig getDatasourceById(Long id) {
        return getById(id);
    }
}
