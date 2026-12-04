package org.example.counseling_backend.util;

import java.util.Date;

import org.example.counseling_backend.config.JwtConfig;
import org.example.counseling_backend.exception.BusinessException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.exceptions.TokenExpiredException;
import com.auth0.jwt.interfaces.DecodedJWT;

import jakarta.servlet.http.HttpServletRequest;

@Component
public class JwtTokenUtil implements ApplicationContextAware {
  private static final String ISSUER = "mental-health-assistant";

  private static ApplicationContext applicationContext;

  @Override
  public void setApplicationContext(ApplicationContext applicationContext) {
    JwtTokenUtil.applicationContext = applicationContext;
  }

  private static JwtConfig getJwtConfig() {
    return applicationContext.getBean(JwtConfig.class);
  }

  public static String generateToken(Long userId, String username, Integer roleType) {
    try {
      JwtConfig jwtConfig = getJwtConfig();
      Algorithm algorithm = Algorithm.HMAC256(jwtConfig.getSecret());
      Date expiration = new Date(System.currentTimeMillis() + jwtConfig.getExpiration());

      String token = JWT.create()
          .withClaim("userId", userId)
          .withClaim("username", username)
          .withClaim("roleType", roleType)
          .withExpiresAt(expiration)
          .withIssuedAt(new Date())
          .withIssuer(ISSUER)
          .sign(algorithm);
      return token;
    } catch (Exception e) {
      throw new RuntimeException("生成token 失败: " + e);
    }
  }

  /**
   * 校验 token 并返回解析后的内容
   *
   * @param token JWT 令牌
   * @return 解析后的 JWT
   * @throws BusinessException token 为空、过期或被篡改
   */
  public static DecodedJWT verifyToken(String token) {
    if (!StringUtils.hasText(token)) {
      throw new BusinessException("未携带token，请先登录");
    }
    try {
      JwtConfig jwtConfig = getJwtConfig();
      Algorithm algorithm = Algorithm.HMAC256(jwtConfig.getSecret());
      JWTVerifier verifier = JWT.require(algorithm)
          .withIssuer(ISSUER)
          .build();
      return verifier.verify(token);
    } catch (TokenExpiredException e) {
      throw new BusinessException("登录已过期，请重新登录");
    } catch (JWTVerificationException e) {
      throw new BusinessException("token无效，请重新登录");
    }
  }

  /**
   * 获取 token 中的用户 ID
   */
  public static Long getUserId(DecodedJWT jwt) {
    return jwt.getClaim("userId").asLong();
  }

  // 提取token
  public static String extractTokenFromRequest(HttpServletRequest request) {
    if (request == null) {
      return null;
    }

    // 兼容前端自定义的 token 头以及标准的 Authorization: Bearer xxx
    String token = request.getHeader("token");
    if (!StringUtils.hasText(token)) {
      token = request.getHeader("Authorization");
    }
    if (!StringUtils.hasText(token)) {
      return null;
    }
    token = token.trim();
    if (token.regionMatches(true, 0, "Bearer ", 0, 7)) {
      token = token.substring(7).trim();
    }
    return StringUtils.hasText(token) ? token : null;
  }
}