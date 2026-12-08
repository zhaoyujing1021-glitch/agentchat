package org.example.counseling_backend.common.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.example.counseling_backend.DTO.command.KnowledgeArticleCommandDTO;
import org.example.counseling_backend.DTO.response.KnowledgeArticleDTO;
import org.example.counseling_backend.DTO.response.KnowledgeCategoryDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.entity.KnowledgeArticle;
import org.example.counseling_backend.entity.KnowledgeCategory;
import org.example.counseling_backend.enumClass.UserType;
import org.example.counseling_backend.exception.BusinessException;
import org.example.counseling_backend.mapper.KnowledgeArticleMapper;
import org.example.counseling_backend.mapper.KnowledgeCategoryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cn.hutool.core.util.StrUtil;

@Service
public class KnowledgeService {

  /** 允许的排序字段白名单 */
  private static final List<String> ALLOWED_SORT_FIELDS =
      List.of("readCount", "publishedAt", "createdAt", "updatedAt", "title");

  @Autowired
  private KnowledgeCategoryMapper knowledgeCategoryMapper;

  @Autowired
  private KnowledgeArticleMapper knowledgeArticleMapper;

  @Autowired
  private UserService userService;

  // ------------------------------------------------------------------
  // 分类
  // ------------------------------------------------------------------

  /**
   * 分类列表（扁平数组，前端 knowledge.vue 直接 map 使用）。
   */
  public List<KnowledgeCategoryDTO> listCategories() {
    return knowledgeCategoryMapper.selectCategoryList();
  }

  // ------------------------------------------------------------------
  // 文章查询
  // ------------------------------------------------------------------

  /**
   * 文章分页查询。
   *
   * @param sortField     排序字段（白名单外的值一律回退到 updatedAt）
   * @param sortDirection asc / desc（不区分大小写）
   */
  public IPage<KnowledgeArticleDTO> pageArticles(long current, long size, String keyword,
      Long categoryId, Integer status, String sortField, String sortDirection) {
    Page<KnowledgeArticleDTO> page = new Page<>(Math.max(current, 1L), Math.max(size, 1L));

    String safeSortField = normalizeSortField(sortField);
    String safeDirection = "asc".equalsIgnoreCase(sortDirection) ? "asc" : "desc";

    IPage<KnowledgeArticleDTO> result = knowledgeArticleMapper.selectArticlePage(
        page, StrUtil.trimToNull(keyword), categoryId, status, safeSortField, safeDirection);

    // tags -> tagArray
    result.getRecords().forEach(this::fillTagArray);
    return result;
  }

  /**
   * 文章详情，顺带把阅读量 +1。
   */
  @Transactional(rollbackFor = Exception.class)
  public KnowledgeArticleDTO getArticleDetail(String id) {
    if (StrUtil.isBlank(id)) {
      throw new BusinessException("文章ID不能为空");
    }
    // 先自增再查询，保证返回给前端的 readCount 已包含本次阅读
    int updated = knowledgeArticleMapper.incrementReadCount(id);
    if (updated == 0) {
      throw new BusinessException("文章不存在或已被删除");
    }
    KnowledgeArticleDTO detail = knowledgeArticleMapper.selectArticleDetail(id);
    if (detail == null) {
      throw new BusinessException("文章不存在或已被删除");
    }
    fillTagArray(detail);
    return detail;
  }

  // ------------------------------------------------------------------
  // 文章写操作（均要求管理员）
  // ------------------------------------------------------------------

  /**
   * 新增文章。前端会带自己生成的 UUID，为空则由后端生成。
   */
  @Transactional(rollbackFor = Exception.class)
  public KnowledgeArticleDTO createArticle(Long currentUserId, KnowledgeArticleCommandDTO commandDTO) {
    assertAdmin(currentUserId);

    KnowledgeCategory category = knowledgeCategoryMapper.selectById(commandDTO.getCategoryId());
    if (category == null) {
      throw new BusinessException("所选分类不存在");
    }

    String id = StrUtil.isBlank(commandDTO.getId())
        ? UUID.randomUUID().toString()
        : commandDTO.getId().trim();

    if (knowledgeArticleMapper.selectById(id) != null) {
      throw new BusinessException("文章ID已存在，请勿重复提交");
    }

    LocalDateTime now = LocalDateTime.now();
    Integer status = commandDTO.getStatus() == null ? 1 : commandDTO.getStatus();

    KnowledgeArticle article = KnowledgeArticle.builder()
        .id(id)
        .categoryId(commandDTO.getCategoryId())
        .title(commandDTO.getTitle().trim())
        .summary(commandDTO.getSummary())
        .content(commandDTO.getContent())
        .coverImage(commandDTO.getCoverImage())
        .tags(commandDTO.getTags())
        .authorId(currentUserId)
        .readCount(0)
        .status(status)
        .publishedAt(status == 1 ? now : null)
        .createdAt(now)
        .updatedAt(now)
        .build();
    knowledgeArticleMapper.insert(article);

    KnowledgeArticleDTO detail = knowledgeArticleMapper.selectArticleDetail(id);
    fillTagArray(detail);
    return detail;
  }

  /**
   * 编辑文章。
   */
  @Transactional(rollbackFor = Exception.class)
  public KnowledgeArticleDTO updateArticle(Long currentUserId, String id,
      KnowledgeArticleCommandDTO commandDTO) {
    assertAdmin(currentUserId);

    KnowledgeArticle existing = knowledgeArticleMapper.selectById(id);
    if (existing == null) {
      throw new BusinessException("文章不存在或已被删除");
    }
    if (commandDTO.getCategoryId() != null
        && knowledgeCategoryMapper.selectById(commandDTO.getCategoryId()) == null) {
      throw new BusinessException("所选分类不存在");
    }

    LocalDateTime now = LocalDateTime.now();
    Integer status = commandDTO.getStatus() == null ? existing.getStatus() : commandDTO.getStatus();
    LocalDateTime publishedAt = existing.getPublishedAt();
    if (Integer.valueOf(1).equals(status) && publishedAt == null) {
      publishedAt = now;
    }

    KnowledgeArticle update = KnowledgeArticle.builder()
        .id(id)
        .categoryId(commandDTO.getCategoryId())
        .title(commandDTO.getTitle() == null ? null : commandDTO.getTitle().trim())
        .summary(commandDTO.getSummary())
        .content(commandDTO.getContent())
        .coverImage(commandDTO.getCoverImage())
        .tags(commandDTO.getTags())
        .status(status)
        .publishedAt(publishedAt)
        .updatedAt(now)
        .build();
    knowledgeArticleMapper.updateById(update);

    KnowledgeArticleDTO detail = knowledgeArticleMapper.selectArticleDetail(id);
    fillTagArray(detail);
    return detail;
  }

  /**
   * 修改文章状态：1 发布、2 下线、0 草稿。
   */
  @Transactional(rollbackFor = Exception.class)
  public void changeStatus(Long currentUserId, String id, Integer status) {
    assertAdmin(currentUserId);

    KnowledgeArticle existing = knowledgeArticleMapper.selectById(id);
    if (existing == null) {
      throw new BusinessException("文章不存在或已被删除");
    }
    if (status == null || status < 0 || status > 2) {
      throw new BusinessException("状态只能是 0/1/2");
    }

    LocalDateTime now = LocalDateTime.now();
    KnowledgeArticle update = KnowledgeArticle.builder()
        .id(id)
        .status(status)
        // 首次发布时补发布时间，重复发布不覆盖原发布时间
        .publishedAt(Integer.valueOf(1).equals(status) && existing.getPublishedAt() == null
            ? now
            : existing.getPublishedAt())
        .updatedAt(now)
        .build();
    knowledgeArticleMapper.updateById(update);
  }

  /**
   * 删除文章。
   */
  @Transactional(rollbackFor = Exception.class)
  public void deleteArticle(Long currentUserId, String id) {
    assertAdmin(currentUserId);
    KnowledgeArticle existing = knowledgeArticleMapper.selectById(id);
    if (existing == null) {
      throw new BusinessException("文章不存在或已被删除");
    }
    knowledgeArticleMapper.deleteById(id);
  }

  // ------------------------------------------------------------------
  // 工具方法
  // ------------------------------------------------------------------

  /**
   * 把逗号分隔的 tags 拆成 tagArray，供前端标签渲染。
   */
  private void fillTagArray(KnowledgeArticleDTO dto) {
    if (dto == null) {
      return;
    }
    String tags = dto.getTags();
    if (StrUtil.isBlank(tags)) {
      dto.setTagArray(new ArrayList<>());
      return;
    }
    List<String> list = Arrays.stream(tags.split(","))
        .map(String::trim)
        .filter(StrUtil::isNotBlank)
        .collect(Collectors.toList());
    dto.setTagArray(list);
  }

  private String normalizeSortField(String sortField) {
    if (StrUtil.isBlank(sortField)) {
      return "updatedAt";
    }
    return ALLOWED_SORT_FIELDS.contains(sortField) ? sortField : "updatedAt";
  }

  /**
   * 知识库写操作权限校验：仅管理员。
   */
  public void assertAdmin(Long currentUserId) {
    if (currentUserId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    UserLoginResponseDTO.UserDetailResponseDTO user = userService.getUserById(currentUserId);
    if (!UserType.ADMIN.getCode().equals(user.getUserType())) {
      throw new BusinessException("无权访问，仅管理员可操作");
    }
  }
}
