package org.example.counseling_backend.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.counseling_backend.DTO.response.KnowledgeArticleDTO;
import org.example.counseling_backend.entity.KnowledgeArticle;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;

@Mapper
public interface KnowledgeArticleMapper extends BaseMapper<KnowledgeArticle> {

  /**
   * 分页查询文章列表（关联分类名、作者名）。
   * <p>
   * 排序字段通过 {@code <choose>} 白名单映射，绝不拼接前端原始字符串，避免 SQL 注入。
   * </p>
   */
  @Select("""
      <script>
      SELECT a.id,
             a.category_id                          AS categoryId,
             c.category_name                        AS categoryName,
             a.title,
             a.summary,
             a.cover_image                          AS coverImage,
             a.tags,
             a.author_id                            AS authorId,
             COALESCE(u.nickname, u.username)       AS authorName,
             a.read_count                           AS readCount,
             a.status,
             a.published_at                         AS publishedAt,
             a.created_at                           AS createdAt,
             a.updated_at                           AS updatedAt
      FROM knowledge_article a
      LEFT JOIN knowledge_category c ON c.id = a.category_id
      LEFT JOIN user u ON u.id = a.author_id
      <where>
        <if test="keyword != null and keyword != ''">
          AND a.title LIKE CONCAT('%', #{keyword}, '%')
        </if>
        <if test="categoryId != null">
          AND a.category_id = #{categoryId}
        </if>
        <if test="status != null">
          AND a.status = #{status}
        </if>
      </where>
      ORDER BY
      <choose>
        <when test="sortField == 'readCount'">a.read_count</when>
        <when test="sortField == 'publishedAt'">a.published_at</when>
        <when test="sortField == 'createdAt'">a.created_at</when>
        <when test="sortField == 'title'">a.title</when>
        <otherwise>a.updated_at</otherwise>
      </choose>
      <choose>
        <when test="sortDirection == 'asc'">ASC</when>
        <otherwise>DESC</otherwise>
      </choose>
      </script>
      """)
  IPage<KnowledgeArticleDTO> selectArticlePage(IPage<KnowledgeArticleDTO> page,
      @Param("keyword") String keyword,
      @Param("categoryId") Long categoryId,
      @Param("status") Integer status,
      @Param("sortField") String sortField,
      @Param("sortDirection") String sortDirection);

  /**
   * 查询文章详情（含正文、分类名、作者名）。
   */
  @Select("""
      SELECT a.id,
             a.category_id                          AS categoryId,
             c.category_name                        AS categoryName,
             a.title,
             a.summary,
             a.content,
             a.cover_image                          AS coverImage,
             a.tags,
             a.author_id                            AS authorId,
             COALESCE(u.nickname, u.username)       AS authorName,
             a.read_count                           AS readCount,
             a.status,
             a.published_at                         AS publishedAt,
             a.created_at                           AS createdAt,
             a.updated_at                           AS updatedAt
      FROM knowledge_article a
      LEFT JOIN knowledge_category c ON c.id = a.category_id
      LEFT JOIN user u ON u.id = a.author_id
      WHERE a.id = #{id}
      """)
  KnowledgeArticleDTO selectArticleDetail(@Param("id") String id);

  /**
   * 阅读量 +1（详情接口顺带调用）。
   */
  @Update("UPDATE knowledge_article SET read_count = COALESCE(read_count, 0) + 1 WHERE id = #{id}")
  int incrementReadCount(@Param("id") String id);
}
