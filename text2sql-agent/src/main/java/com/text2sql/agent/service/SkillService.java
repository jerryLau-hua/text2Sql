package com.text2sql.agent.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.text2sql.agent.entity.SkillRepository;
import java.util.List;

/**
 * 技能服务接口
 */
public interface SkillService extends IService<SkillRepository> {
    
    /**
     * 获取数据源的技能列表
     */
    List<SkillRepository> listSkills(Long datasourceId);
    
    /**
     * 根据技能类型获取技能
     */
    List<SkillRepository> getSkillsByType(Long datasourceId, String skillType);
    
    /**
     * 记录技能使用成功
     */
    void recordSuccess(Long skillId);
    
    /**
     * 记录技能使用失败
     */
    void recordFailure(Long skillId);
}
