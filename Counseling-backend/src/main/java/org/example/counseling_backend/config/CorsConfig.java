package org.example.counseling_backend.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * 跨域配置：仅放行本地前端开发服务器。
 * <p>
 * Bean 名称必须是 {@code corsConfigurationSource}，
 * 这样 SecurityConfig 中的 {@code http.cors(withDefaults())} 才会自动取用。
 * </p>
 * <p>
 * 生产环境前后端同域（Nginx 反代 /api）时不需要放开跨域，请按环境调整 allowedOriginPatterns。
 * </p>
 */
@Configuration
public class CorsConfig {

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration config = new CorsConfiguration();

    // 允许本地 Vite 开发服务器（localhost / 127.0.0.1 两种写法）
    config.setAllowedOriginPatterns(List.of(
        "http://localhost:5173",
        "http://127.0.0.1:5173"));

    config.setAllowedMethods(List.of(
        "GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS", "HEAD"));

    config.setAllowedHeaders(List.of("*"));

    // 让前端能读到这两个响应头（SSE / 调试用）
    config.setExposedHeaders(List.of("Content-Type", "Cache-Control"));

    // 前端用 localStorage 存 token，不依赖 Cookie；开启凭证兼容后续扩展
    config.setAllowCredentials(true);

    // 预检结果缓存 1 小时，减少 OPTIONS 请求
    config.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}
