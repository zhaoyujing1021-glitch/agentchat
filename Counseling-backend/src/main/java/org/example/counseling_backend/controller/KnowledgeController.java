package org.example.counseling_backend.controller;

import java.util.List;
import java.util.Map;

import org.example.counseling_backend.DTO.command.ArticleStatusCommandDTO;
import org.example.counseling_backend.DTO.command.KnowledgeArticleCommandDTO;
import org.example.counseling_backend.DTO.response.KnowledgeArticleDTO;
import org.example.counseling_backend.DTO.response.KnowledgeCategoryDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.service.FileStorageService;
import org.example.counseling_backend.common.service.KnowledgeService;
import org.example.counseling_backend.exception.BusinessException;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.core.metadata.IPage;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

  private final KnowledgeService knowledgeService;
  private final FileStorageService fileStorageService;

  public KnowledgeController(KnowledgeService knowledgeService, FileStorageService fileStorageService) {
    this.knowledgeService = knowledgeService;
    this.fileStorageService = fileStorageService;
  }

  // ------------------------------------------------------------------
  // 分类
  // ------------------------------------------------------------------

  /**
   * 分类列表。
   * <p>
   * 返回**扁平数组**（按 sortOrder 升序）：前端 knowledge.vue 用
   * {@code data.map(item => ({ label: item.categoryName, value: item.id }))} 消费，
   * 若返回嵌套树会导致下拉框只剩根节点。
   * </p>
   */
  @GetMapping("/category/tree")
  public Result<List<KnowledgeCategoryDTO>> categoryTree() {
    return Result.ok(knowledgeService.listCategories());
  }

  // ------------------------------------------------------------------
  // 文章查询
  // ------------------------------------------------------------------

  /**
   * 文章分页。
   * <p>
   * 兼容前端两套分页参数：管理端历史代码传 currentPage，新代码传 current。
   * status 统一按数字筛选；sortField / sortDirection 走白名单。
   * </p>
   */
  @GetMapping("/article/page")
  public Result<IPage<KnowledgeArticleDTO>> articlePage(
      @RequestParam(required = false) Long current,
      @RequestParam(required = false) Long currentPage,
      @RequestParam(defaultValue = "10") long size,
      @RequestParam(required = false) String title,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) Long categoryId,
      @RequestParam(required = false) Integer status,
      @RequestParam(required = false) String sortField,
      @RequestParam(required = false) String sortDirection) {

    long pageNo = current != null ? current : (currentPage != null ? currentPage : 1L);
    // title 与 keyword 都支持，取到哪个用哪个
    String searchKeyword = (title != null && !title.isBlank()) ? title : keyword;

    return Result.ok(knowledgeService.pageArticles(
        pageNo, size, searchKeyword, categoryId, status, sortField, sortDirection));
  }

  /**
   * 文章详情（管理端使用，路径带 detail 段）。
   */
  @GetMapping("/article/detail/{id}")
  public Result<KnowledgeArticleDTO> articleDetail(@PathVariable String id) {
    return Result.ok(knowledgeService.getArticleDetail(id));
  }

  /**
   * 文章详情（前台阅读端使用，RESTful 路径）。
   * <p>
   * 用 UUID 正则限制 {id}，避免与 /article/page 等固定路径冲突。
   * </p>
   */
  @GetMapping("/article/{id:[0-9a-fA-F\\-]{36}}")
  public Result<KnowledgeArticleDTO> articleDetailRestful(@PathVariable String id) {
    return Result.ok(knowledgeService.getArticleDetail(id));
  }

  // ------------------------------------------------------------------
  // 文章写操作
  // ------------------------------------------------------------------

  /**
   * 新增文章。前端会传自己生成的 UUID，为空时后端自动生成。
   */
  @PostMapping("/article")
  public Result<KnowledgeArticleDTO> createArticle(
      @Valid @RequestBody KnowledgeArticleCommandDTO commandDTO,
      Authentication authentication) {
    return Result.ok(knowledgeService.createArticle(requireUserId(authentication), commandDTO));
  }

  /**
   * 编辑文章（管理员）。
   */
  @PutMapping("/article/{id}")
  public Result<KnowledgeArticleDTO> updateArticle(
      @PathVariable String id,
      @Valid @RequestBody KnowledgeArticleCommandDTO commandDTO,
      Authentication authentication) {
    return Result.ok(knowledgeService.updateArticle(requireUserId(authentication), id, commandDTO));
  }

  /**
   * 发布 / 下线 / 草稿（管理员）。
   */
  @PutMapping("/article/{id}/status")
  public Result<Void> changeStatus(
      @PathVariable String id,
      @Valid @RequestBody ArticleStatusCommandDTO commandDTO,
      Authentication authentication) {
    knowledgeService.changeStatus(requireUserId(authentication), id, commandDTO.getStatus());
    return Result.ok();
  }

  /**
   * 删除文章（管理员）。
   */
  @DeleteMapping("/article/{id}")
  public Result<Void> deleteArticle(
      @PathVariable String id,
      Authentication authentication) {
    knowledgeService.deleteArticle(requireUserId(authentication), id);
    return Result.ok();
  }

  // ------------------------------------------------------------------
  // 文件上传
  // ------------------------------------------------------------------

  /**
   * 封面上传。
   * <p>
   * 返回值必须是对象：前端取 {@code res.url}（拦截器已剥掉 Result 外壳），
   * 直接返回裸字符串会导致前端拿不到 url 而提示「未获取到文件路径」。
   * </p>
   */
  @PostMapping(value = "/file/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public Result<Map<String, Object>> uploadFile(
      @RequestParam("file") MultipartFile file,
      @RequestParam(required = false) String businessType,
      @RequestParam(required = false) String businessId,
      @RequestParam(required = false) String businessField) {

    String url = fileStorageService.store(file, businessType, businessId);
    // 显式声明为 Map<String,Object>，避免 Map.of 被推断成 Map<String,String>
    Map<String, Object> body = new java.util.LinkedHashMap<>();
    body.put("url", url);
    return Result.ok(body);
  }

  private Long requireUserId(Authentication authentication) {
    Long userId = authentication != null && authentication.getPrincipal() instanceof Long
        ? (Long) authentication.getPrincipal()
        : null;
    if (userId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    return userId;
  }
}
