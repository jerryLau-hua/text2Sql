package com.text2sql.agent.config;

import com.text2sql.agent.annotation.RequireRole;
import com.text2sql.agent.entity.SysUser;
import com.text2sql.agent.mapper.SysUserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.List;

/**
 * 角色权限拦截器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoleInterceptor implements HandlerInterceptor {
    
    private final SysUserMapper sysUserMapper;
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, 
                            Object handler) throws Exception {
        // 只处理方法级别的注解
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        
        HandlerMethod handlerMethod = (HandlerMethod) handler;
        
        // 获取方法上的注解
        RequireRole methodAnnotation = handlerMethod.getMethodAnnotation(RequireRole.class);
        
        // 获取类上的注解
        RequireRole classAnnotation = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        
        // 优先使用方法上的注解
        RequireRole annotation = methodAnnotation != null ? methodAnnotation : classAnnotation;
        
        // 没有注解，允许访问
        if (annotation == null) {
            return true;
        }
        
        // 获取当前用户ID
        Object userIdObj = request.getAttribute("currentUserId");
        if (userIdObj == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"success\":false,\"errorMessage\":\"未登录\"}");
            return false;
        }
        
        Long userId = (Long) userIdObj;
        
        // TODO: 查询用户角色，这里简化处理，只检查用户是否存在
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || user.getStatus() != 1) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"success\":false,\"errorMessage\":\"用户不存在或已禁用\"}");
            return false;
        }
        
        // 简化：暂时允许所有已认证用户访问
        // 后续可以查询 sys_user_role 表进行角色验证
        List<String> requiredRoles = Arrays.asList(annotation.value());
        
        // 检查用户角色（简化版本）
        if (requiredRoles.contains("ADMIN")) {
            // 检查是否是管理员（这里简化为用户名为admin）
            if (!"admin".equals(user.getUsername())) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"success\":false,\"errorMessage\":\"需要管理员权限\"}");
                return false;
            }
        }
        
        return true;
    }
}
