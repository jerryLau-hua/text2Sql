package com.text2sql.agent.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.text2sql.agent.dto.LoginRequest;
import com.text2sql.agent.dto.LoginResponse;
import com.text2sql.agent.entity.SysUser;
import com.text2sql.agent.mapper.SysUserMapper;
import com.text2sql.agent.util.JwtUtil;
import com.text2sql.agent.util.PasswordUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    
    private final SysUserMapper sysUserMapper;
    private final JwtUtil jwtUtil;
    
    /**
     * 登录
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        // 查找用户
        SysUser user = sysUserMapper.selectOne(
            new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername())
                .eq(SysUser::getDeleted, 0)
        );
        
        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "errorMessage", "用户名或密码错误"
            ));
        }
        
        // 检查用户状态
        if (user.getStatus() != 1) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "errorMessage", "账户已被禁用"
            ));
        }
        
        // 验证密码
        if (!PasswordUtil.matches(request.getPassword(), user.getPassword())) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "errorMessage", "用户名或密码错误"
            ));
        }
        
        // 更新最后登录时间
        user.setLastLoginTime(LocalDateTime.now());
        sysUserMapper.updateById(user);
        
        // 生成Token
        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        
        log.info("用户登录成功: username={}, userId={}", user.getUsername(), user.getId());
        
        return ResponseEntity.ok(LoginResponse.builder()
                .token(token)
                .userId(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .expiresIn(86400000L)
                .build());
    }
    
    /**
     * 获取当前用户信息
     */
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(@RequestAttribute("currentUserId") Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "errorMessage", "用户不存在"
            ));
        }
        
        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("id", user.getId());
        userInfo.put("username", user.getUsername());
        userInfo.put("nickname", user.getNickname());
        userInfo.put("email", user.getEmail());
        userInfo.put("avatar", user.getAvatar());
        
        return ResponseEntity.ok(userInfo);
    }
    
    /**
     * 注册
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody LoginRequest request) {
        // 检查用户名是否已存在
        SysUser existing = sysUserMapper.selectOne(
            new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername())
        );
        
        if (existing != null) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "errorMessage", "用户名已存在"
            ));
        }
        
        // 创建用户
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(PasswordUtil.encode(request.getPassword()));
        user.setNickname(request.getUsername());
        user.setStatus(1);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        
        sysUserMapper.insert(user);
        
        log.info("用户注册成功: username={}, userId={}", user.getUsername(), user.getId());
        
        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "注册成功"
        ));
    }
}
