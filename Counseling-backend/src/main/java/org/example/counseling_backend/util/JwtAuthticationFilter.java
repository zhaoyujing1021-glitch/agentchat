package org.example.counseling_backend.util;

import java.io.IOException;
import java.util.Collections;

import org.example.counseling_backend.common.ResultCode;
import org.example.counseling_backend.common.service.UserService;
import org.example.counseling_backend.config.SecurityConfig;
import org.example.counseling_backend.exception.BusinessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import com.auth0.jwt.interfaces.DecodedJWT;

import jakarta.annotation.Resource;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class JwtAuthticationFilter extends OncePerRequestFilter {
    @Resource
    private UserService userService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // 浏览器 CORS 预检请求不携带 token，直接放行，交给 Spring Security 的 CorsFilter 处理
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String requestUri = request.getRequestURI();
        // 检查是否为公开路径
        return SecurityConfig.isPublicPATH(requestUri);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        // 1. 提取 JWT token
        String token = JwtTokenUtil.extractTokenFromRequest(request);
        if (!StringUtils.hasText(token)) {
            // 清理上下文
            clearSecurityContext();
            ResponseUtil.writeError(response, ResultCode.ACCESS_UNAUTHORIZED);
            return;
        }

        try {
            // 2. 校验 token（签名、有效期、签发者）
            DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
            Long userId = JwtTokenUtil.getUserId(jwt);
            if (userId == null) {
                clearSecurityContext();
                ResponseUtil.writeError(response, ResultCode.TOKEN_INVALID);
                return;
            }

            // 3. 认证通过，写入 Spring Security 上下文，
            // 这样后续 anyRequest().authenticated() 才会放行，控制器也能拿到当前用户
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(userId, null,
                    Collections.emptyList());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (BusinessException e) {
            clearSecurityContext();
            ResultCode resultCode = e.getMessage() != null && e.getMessage().contains("过期")
                    ? ResultCode.TOKEN_EXPIRED
                    : ResultCode.TOKEN_INVALID;
            ResponseUtil.writeError(response, resultCode);
            return;
        }

        // 继续过滤器链
        chain.doFilter(request, response);
    }

    // 清理Spring Security上下文
    private void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }
}
