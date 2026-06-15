package com.text2sql.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.text2sql.agent.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户Mapper
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
