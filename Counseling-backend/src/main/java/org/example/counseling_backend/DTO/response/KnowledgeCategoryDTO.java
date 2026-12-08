package org.example.counseling_backend.DTO.response;

import java.time.LocalDateTime;

import lombok.Data;

/**
 * 知识分类返回结构。
 * <p>
 * 前端 knowledge.vue 以 `data.map(item => ...)` 的方式按一维数组消费，
 * 因此这里返回**扁平列表**（按 sortOrder 排序），同时保留 parentId 以便将来做树形展示。
 * </p>
 */
@Data
public class KnowledgeCategoryDTO {

  private Long id;

  private Long parentId;

  private String categoryName;

  private String categoryCode;

  private String description;

  private Integer sortOrder;

  private Integer status;

  private LocalDateTime createdAt;
}
