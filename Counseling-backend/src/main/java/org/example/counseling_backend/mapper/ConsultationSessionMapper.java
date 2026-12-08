package org.example.counseling_backend.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.counseling_backend.DTO.response.SessionListItemDTO;
import org.example.counseling_backend.entity.ConsultationSession;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;

@Mapper
public interface ConsultationSessionMapper extends BaseMapper<ConsultationSession> {

  /**
   * 分页查询会话列表，并聚合「最后一条消息内容 / 最后消息时间 / 消息总数 / 用户昵称」。
   * <p>
   * {@code userId} 为空表示管理员查询全量；非空表示只查该用户的会话。
   * 子查询统一按 created_at + id 倒序取第一条，避免同一秒内多条消息取错。
   * </p>
   */
  @Select("""
      <script>
      SELECT s.id                                              AS id,
             CONCAT('session_', s.id)                          AS sessionId,
             s.user_id                                         AS userId,
             s.session_title                                   AS sessionTitle,
             s.started_at                                      AS startedAt,
             COALESCE(u.nickname, u.username)                  AS userNickname,
             (SELECT COUNT(*) FROM consultation_message m
               WHERE m.session_id = s.id)                      AS messageCount,
             (SELECT m.content FROM consultation_message m
               WHERE m.session_id = s.id
               ORDER BY m.created_at DESC, m.id DESC LIMIT 1)  AS lastMessageContent,
             (SELECT m.created_at FROM consultation_message m
               WHERE m.session_id = s.id
               ORDER BY m.created_at DESC, m.id DESC LIMIT 1)  AS lastMessageTime
      FROM consultation_session s
      LEFT JOIN user u ON u.id = s.user_id
      <where>
        <if test="userId != null">
          AND s.user_id = #{userId}
        </if>
      </where>
      ORDER BY s.started_at DESC, s.id DESC
      </script>
      """)
  IPage<SessionListItemDTO> selectSessionPage(IPage<SessionListItemDTO> page,
      @Param("userId") Long userId);
}
