package org.example.counseling_backend.DTO.command;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 文章状态变更参数。
 */
@Data
public class ArticleStatusCommandDTO {

  /** 0:草稿 1:已发布 2:已下线 */
  @NotNull(message = "状态不能为空")
  @Min(value = 0, message = "状态只能是 0/1/2")
  @Max(value = 2, message = "状态只能是 0/1/2")
  private Integer status;
}
