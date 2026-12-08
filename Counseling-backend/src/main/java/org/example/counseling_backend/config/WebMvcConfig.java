package org.example.counseling_backend.config;

import org.example.counseling_backend.common.service.FileStorageService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 静态资源映射：把 {@code /files/**} 映射到本地上传目录，使封面图无需 Token 即可访问。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

  private final FileStorageService fileStorageService;

  public WebMvcConfig(FileStorageService fileStorageService) {
    this.fileStorageService = fileStorageService;
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    String location = fileStorageService.getRoot().toUri().toString();
    if (!location.endsWith("/")) {
      location = location + "/";
    }
    registry.addResourceHandler("/files/**")
        .addResourceLocations(location)
        // 图片允许缓存 1 天，便于浏览器复用
        .setCachePeriod(86400);
  }
}
