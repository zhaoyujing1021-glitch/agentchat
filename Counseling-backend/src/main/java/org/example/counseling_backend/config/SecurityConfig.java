package org.example.counseling_backend.config;

import org.example.counseling_backend.util.JwtAuthticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.util.AntPathMatcher;

import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
	private static final AntPathMatcher antPathMatcher = new AntPathMatcher();
	private static final String[] PUBLIC_PATHS = {
			"/",
			"/api/test",
			"/api/user/login",
			"/api/user/add",
			// 退出登录：JWT 无状态，允许匿名调用，避免 token 过期时前端退出请求报 401
			"/api/user/logout",
			// 本地上传的静态资源（封面图等）无需 token 即可访问
			"/files/**"
			// /api/user/current 需要携带 token 访问，不能再作为公开路径
	};

	public static Boolean isPublicPATH(String requestUri) {
		for (String publicPath : PUBLIC_PATHS) {
			if (antPathMatcher.match(publicPath, requestUri)) {
				return true;
			}
		}
		return false;
	}

	@Bean
	public JwtAuthticationFilter jwtAuthticationFilter() {
		return new JwtAuthticationFilter();
	}
	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http
				// 启用 CORS（使用 CorsConfig 中注册的 corsConfigurationSource Bean）
				.cors(Customizer.withDefaults())
				// 禁用CSRF保护（API服务通常不需要）
				.csrf(AbstractHttpConfigurer::disable)
				// 配置会话管理为无状态（JWT需要）
				.sessionManagement(session -> session
						.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// 配置请求的授权规则
				.authorizeHttpRequests(auth -> auth
						// SSE 等异步响应结束时会触发 ASYNC 二次派发，
						// 此时 SecurityContext 已随首次请求清理，必须放行，否则连接会被判 403 而异常中断
						.dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
						// 预检请求直接放行，避免被 JWT 过滤器拦成 401
						.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
						// 公开的路径，无需登录即可访问
						.requestMatchers(PUBLIC_PATHS).permitAll()
						// 其他请求都需要认证
						.anyRequest().authenticated())
						.addFilterBefore(jwtAuthticationFilter(), UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}
}