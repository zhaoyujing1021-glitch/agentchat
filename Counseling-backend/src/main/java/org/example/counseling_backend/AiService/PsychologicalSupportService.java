package org.example.counseling_backend.AiService;

import java.time.LocalDateTime;
import java.time.ZoneId;

import org.example.counseling_backend.DTO.command.ConsultationSessionCreateDTO;
import org.example.counseling_backend.common.service.ConsultationSessionService;
import org.example.counseling_backend.entity.ConsultationSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class PsychologicalSupportService {
  // 会话有效期（毫秒），默认 2 小时
  private static final long SESSION_VALIDITY_MILLIS = 2 * 60 * 60 * 1000L;
  // 会话状态：进行中（前端据此判断是否为临时会话）
  private static final String SESSION_STATUS_ACTIVE = "ACTIVE";

  @Autowired
  private ConsultationSessionService consultationSessionService;

  /**
   * 开启一次心理支持会话：先落库会话记录，再把会话信息转换成前端需要的结构。
   * <p>
   * TODO 大模型对话（SSE /stream）尚未接入，此处不产出 AI 回复；
   * initialMessage 只作为会话的初始消息回传给前端。
   * </p>
   *
   * @param userId    当前登录用户 ID
   * @param createDTO 创建参数
   * @return 会话信息（sessionId、status 等）
   */
  public StructOutPut.StreamChatSession startSession(Long userId, ConsultationSessionCreateDTO createDTO) {
    ConsultationSession session = consultationSessionService.createSession(userId, createDTO);

    LocalDateTime startedAt = session.getStartedAt() == null ? LocalDateTime.now() : session.getStartedAt();
    long startTime = startedAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

    return new StructOutPut.StreamChatSession(
        String.valueOf(session.getId()),
        session.getUserId(),
        createDTO.getInitialMessage(),
        startTime,
        startTime + SESSION_VALIDITY_MILLIS,
        0, // 会话刚创建，消息表中还没有记录
        SESSION_STATUS_ACTIVE);
  }
}
