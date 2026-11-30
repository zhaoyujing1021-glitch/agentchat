package org.example.counseling_backend.util;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.example.counseling_backend.config.JwtConfig;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

import java.util.Date;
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
}