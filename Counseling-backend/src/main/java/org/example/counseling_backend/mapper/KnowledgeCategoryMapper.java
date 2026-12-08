package org.example.counseling_backend.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.counseling_backend.DTO.response.KnowledgeCategoryDTO;
import org.example.counseling_backend.entity.KnowledgeCategory;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

@Mapper
public interface KnowledgeCategoryMapper extends BaseMapper<KnowledgeCategory> {

  /**
   * 查询全部分类（扁平结构，按 sort_order 升序），前端下拉框直接消费。
   */
  @Select("""
      SELECT id,
             parent_id      AS parentId,
             category_name  AS categoryName,
             category_code  AS categoryCode,
             description,
             sort_order     AS sortOrder,
             status,
             created_at     AS createdAt
      FROM knowledge_category
      ORDER BY sort_order ASC, id ASC
      """)
  List<KnowledgeCategoryDTO> selectCategoryList();
}
