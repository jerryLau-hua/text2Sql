package com.text2sql.agent.config;

import com.text2sql.agent.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT认证过滤器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {
    
    private final JwtUtil jwtUtil;
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, 
                                    FilterChain filterChain) throws ServletException, IOException {
        
        // 使用 getRequestURI 获取完整路径（包含 context-path）
        String uri = request.getRequestURI();
        
        // 检查是否是公开路径（不需要认证）
        if (isPublicPath(uri)) {
            filterChain.doFilter(request, response);
            return;
        }
        
        // 获取Token
        String token = extractToken(request);
        
        if (token == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"success\":false,\"errorMessage\":\"未提供认证Token\"}");
            return;
        }
        
        // 验证Token
        if (!jwtUtil.validateToken(token)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"success\":false,\"errorMessage\":\"Token无效或已过期\"}");
            return;
        }
        
        // 提取用户信息并设置到请求属性
        Long userId = jwtUtil.getUserIdFromToken(token);
        String username = jwtUtil.getUsernameFromToken(token);
        
        request.setAttribute("currentUserId", userId);
        request.setAttribute("currentUsername", username);
        
        filterChain.doFilter(request, response);
    }
    
    /**
     * 判断是否是公开路径
     */
    private boolean isPublicPath(String uri) {
        // 精确匹配公开路径
        return uri.endsWith("/auth/login") || 
               uri.endsWith("/auth/register") || 
               uri.endsWith("/actuator/health");
    }
    
    /**
     * 从请求头中提取Token
     */
    private String extractToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
