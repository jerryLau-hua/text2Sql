package com.text2sql.agent.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 登录响应
 */
@Data
@Builder
public class LoginResponse {
    private String token;
    private Long userId;
    private String username;
    private String nickname;
    private Long expiresIn;
}
