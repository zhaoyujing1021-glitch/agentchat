package org.example.counseling_backend.DTO.response;

import java.time.LocalDateTime;

import lombok.Data;

/**
 * 会话列表项（含聚合字段），供管理端「咨询记录」与用户端「会话列表」共用。
 */
@Data
public class SessionListItemDTO {

  /** 数据库主键 */
  private Long id;

  /** 对外会话 ID，形如 session_29 */
  private String sessionId;

  private Long userId;

  private String sessionTitle;

  private LocalDateTime startedAt;

  /** 最后一条消息内容（无消息时为空） */
  private String lastMessageContent;

  /** 最后一条消息时间（无消息时为空） */
  private LocalDateTime lastMessageTime;

  /** 会话总消息数 */
  private Integer messageCount;

  /** 用户昵称（管理员视角展示用） */
  private String userNickname;
}
