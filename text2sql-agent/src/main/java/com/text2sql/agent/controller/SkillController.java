package com.text2sql.agent.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.text2sql.agent.entity.SkillRepository;
import com.text2sql.agent.mapper.SkillRepositoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 技能管理控制器
 */
@RestController
@RequestMapping("/api/v1/skill")
@RequiredArgsConstructor
public class SkillController {
    
    private final SkillRepositoryMapper skillRepositoryMapper;
    
    // 分页参数上限
    private static final int MAX_PAGE_SIZE = 100;
    
    /**
     * 获取技能列表（分页）
     */
    @GetMapping
    public ResponseEntity<Page<SkillRepository>> listSkills(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        
        // 分页参数校验
        page = Math.max(1, page);
        size = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        
        Page<SkillRepository> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<SkillRepository> wrapper = new LambdaQueryWrapper<>();
        
        if (keyword != null && !keyword.isEmpty()) {
            // 转义特殊字符，防止SQL注入
            keyword = keyword.replace("%", "\\%").replace("_", "\\_");
            String finalKeyword = keyword;
            wrapper.and(w -> w
                .like(SkillRepository::getSkillName, finalKeyword)
                .or()
                .like(SkillRepository::getQuery, finalKeyword)
            );
        }
        if (status != null) {
            wrapper.eq(SkillRepository::getStatus, status);
        }
        wrapper.orderByDesc(SkillRepository::getCreatedAt);
        
        Page<SkillRepository> result = skillRepositoryMapper.selectPage(pageParam, wrapper);
        return ResponseEntity.ok(result);
    }
    
    /**
     * 获取技能详情
     */
    @GetMapping("/{id}")
    public ResponseEntity<SkillRepository> getSkill(@PathVariable Long id) {
        SkillRepository skill = skillRepositoryMapper.selectById(id);
        if (skill == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(skill);
    }
    
    /**
     * 删除技能
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSkill(@PathVariable Long id) {
        skillRepositoryMapper.deleteById(id);
        return ResponseEntity.ok().build();
    }
}
