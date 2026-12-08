package org.example.counseling_backend.DTO.response;

import java.time.LocalDateTime;
import java.util.List;

import lombok.Data;

/**
 * 知识文章返回结构（列表与详情共用）。
 * <p>
 * 列表查询不返回 content（为 null），详情查询才带正文；
 * tagArray 由后端把 tags 逗号串拆分后给出，前端 tags-content 依赖该字段。
 * </p>
 */
@Data
public class KnowledgeArticleDTO {

  private String id;

  private Long categoryId;

  /** 关联查询出的分类名 */
  private String categoryName;

  private String title;

  private String summary;

  private String content;

  private String coverImage;

  /** 原始逗号分隔标签 */
  private String tags;

  /** 拆分后的标签数组 */
  private List<String> tagArray;

  private Long authorId;

  /** 关联查询出的作者显示名（昵称优先） */
  private String authorName;

  private Integer readCount;

  /** 0:草稿 1:已发布 2:已下线 */
  private Integer status;

  private LocalDateTime publishedAt;

  private LocalDateTime createdAt;

  private LocalDateTime updatedAt;
}
