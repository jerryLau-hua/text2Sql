package com.text2sql.agent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.text2sql.agent.entity.SkillRepository;
import com.text2sql.agent.mapper.SkillRepositoryMapper;
import com.text2sql.agent.service.SkillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 技能服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SkillServiceImpl extends ServiceImpl<SkillRepositoryMapper, SkillRepository> 
    implements SkillService {
    
    @Override
    public List<SkillRepository> listSkills(Long datasourceId) {
        return list(new LambdaQueryWrapper<SkillRepository>()
                .eq(SkillRepository::getDatasourceId, datasourceId)
                .eq(SkillRepository::getStatus, 1)
                .orderByDesc(SkillRepository::getSuccessRate));
    }
    
    @Override
    public List<SkillRepository> getSkillsByType(Long datasourceId, String skillType) {
        return list(new LambdaQueryWrapper<SkillRepository>()
                .eq(SkillRepository::getDatasourceId, datasourceId)
                .eq(SkillRepository::getSkillType, skillType)
                .eq(SkillRepository::getStatus, 1)
                .orderByDesc(SkillRepository::getSuccessRate));
    }
    
    @Override
    public void recordSuccess(Long skillId) {
        SkillRepository skill = getById(skillId);
        if (skill != null) {
            skill.setSuccessCount(skill.getSuccessCount() + 1);
            skill.setSuccessRate(calculateSuccessRate(
                    skill.getSuccessCount() + 1, skill.getFailureCount()));
            updateById(skill);
        }
    }
    
    @Override
    public void recordFailure(Long skillId) {
        SkillRepository skill = getById(skillId);
        if (skill != null) {
            skill.setFailureCount(skill.getFailureCount() + 1);
            skill.setSuccessRate(calculateSuccessRate(
                    skill.getSuccessCount(), skill.getFailureCount() + 1));
            updateById(skill);
        }
    }
    
    private BigDecimal calculateSuccessRate(int success, int failure) {
        int total = success + failure;
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(success)
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }
}
