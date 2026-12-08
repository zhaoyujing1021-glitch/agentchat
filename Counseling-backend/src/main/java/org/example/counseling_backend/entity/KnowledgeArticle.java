package org.example.counseling_backend.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 知识文章，对应 knowledge_article 表（主键为 UUID 字符串）。
 */
@Data
@TableName("knowledge_article")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeArticle {

  @TableId(type = IdType.INPUT)
  private String id;

  @TableField("category_id")
  private Long categoryId;

  private String title;

  private String summary;

  private String content;

  @TableField("cover_image")
  private String coverImage;

  /** 逗号分隔的标签，如 "焦虑,情绪管理" */
  private String tags;

  @TableField("author_id")
  private Long authorId;

  @TableField("read_count")
  private Integer readCount;

  /** 0:草稿 1:已发布 2:已下线 */
  private Integer status;

  @TableField("published_at")
  private LocalDateTime publishedAt;

  @TableField("created_at")
  private LocalDateTime createdAt;

  @TableField("updated_at")
  private LocalDateTime updatedAt;
}
