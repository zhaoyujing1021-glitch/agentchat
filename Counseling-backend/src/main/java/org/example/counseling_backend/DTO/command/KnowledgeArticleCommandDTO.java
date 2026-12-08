package org.example.counseling_backend.DTO.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 知识文章新增/编辑参数。
 */
@Data
public class KnowledgeArticleCommandDTO {

  /** 前端会传入自己生成的 UUID，为空时后端自动生成 */
  @Size(max = 36, message = "文章ID长度不能超过36")
  private String id;

  @NotNull(message = "请选择分类")
  private Long categoryId;

  @NotBlank(message = "文章标题不能为空")
  @Size(max = 200, message = "文章标题最多200个字符")
  private String title;

  private String summary;

  @NotBlank(message = "文章内容不能为空")
  private String content;

  @Size(max = 500, message = "封面地址最多500个字符")
  private String coverImage;

  /** 逗号分隔标签 */
  @Size(max = 500, message = "标签最多500个字符")
  private String tags;

  /** 0:草稿 1:已发布 2:已下线，为空时默认 1 */
  private Integer status;
}
