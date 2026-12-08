package org.example.counseling_backend.common.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.example.counseling_backend.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 本地文件存储。
 * <p>
 * 文件落盘到 {@code <项目根目录>/uploads}，对外通过 {@code /files/**} 静态映射访问，
 * 上传接口返回 {@code {"url": "/files/..."}}，与前端 fileBaseUrl 拼接后即为可访问地址。
 * </p>
 */
@Slf4j
@Service
public class FileStorageService {

  /** 允许上传的扩展名 */
  private static final Set<String> ALLOWED_EXTENSIONS =
      Set.of("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg", "pdf");

  /** 对外 URL 前缀，与 WebMvcConfig 中的静态资源映射保持一致 */
  public static final String URL_PREFIX = "/files";

  private final Path root;

  public FileStorageService(@Value("${app.upload.dir:}") String configuredDir) {
    Path base = StrUtil.isBlank(configuredDir)
        ? Paths.get(System.getProperty("user.dir"), "uploads")
        : Paths.get(configuredDir);
    this.root = base.toAbsolutePath().normalize();
    try {
      Files.createDirectories(this.root);
    } catch (IOException e) {
      throw new IllegalStateException("无法创建上传目录: " + this.root, e);
    }
    log.info("文件上传目录: {}", this.root);
  }

  public Path getRoot() {
    return root;
  }

  /**
   * 保存上传文件。
   *
   * @param businessType  业务类型（如 ARTICLE），非法字符会被替换为 common
   * @param businessId    业务ID（如文章UUID），为空时用 common
   * @return 形如 {@code /files/ARTICLE/<businessId>/<uuid>.png} 的访问路径
   */
  public String store(MultipartFile file, String businessType, String businessId) {
    if (file == null || file.isEmpty()) {
      throw new BusinessException("上传文件不能为空");
    }

    String originalName = file.getOriginalFilename();
    String extension = extractExtension(originalName);
    if (extension == null || !ALLOWED_EXTENSIONS.contains(extension)) {
      throw new BusinessException("不支持的文件类型，仅支持 " + String.join("/", ALLOWED_EXTENSIONS));
    }

    String safeType = sanitizeSegment(businessType, "common");
    String safeBusinessId = sanitizeSegment(businessId, "common");
    String fileName = UUID.randomUUID().toString().replace("-", "") + "." + extension;

    Path targetDir = root.resolve(safeType).resolve(safeBusinessId).normalize();
    // 防止路径穿越
    if (!targetDir.startsWith(root)) {
      throw new BusinessException("非法的上传路径");
    }

    try {
      Files.createDirectories(targetDir);
      Path target = targetDir.resolve(fileName).normalize();
      try (InputStream in = file.getInputStream()) {
        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
      }
      log.info("文件上传成功: {}", target);
    } catch (IOException e) {
      log.error("文件保存失败", e);
      throw new BusinessException("文件保存失败，请稍后重试");
    }

    return URL_PREFIX + "/" + safeType + "/" + safeBusinessId + "/" + fileName;
  }

  private String extractExtension(String originalName) {
    if (StrUtil.isBlank(originalName)) {
      return null;
    }
    int dot = originalName.lastIndexOf('.');
    if (dot < 0 || dot == originalName.length() - 1) {
      return null;
    }
    return originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
  }

  /**
   * 目录名只保留字母、数字、下划线、短横线，避免路径穿越与奇怪字符。
   */
  private String sanitizeSegment(String value, String defaultValue) {
    if (StrUtil.isBlank(value)) {
      return defaultValue;
    }
    String cleaned = value.trim().replaceAll("[^a-zA-Z0-9_-]", "");
    return StrUtil.isBlank(cleaned) ? defaultValue : cleaned;
  }
}
