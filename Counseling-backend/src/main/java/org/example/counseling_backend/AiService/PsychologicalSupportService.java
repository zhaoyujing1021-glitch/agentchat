package org.example.counseling_backend.AiService;

import java.time.LocalDateTime;
import java.time.ZoneId;

import org.example.counseling_backend.DTO.command.ConsultationSessionCreateDTO;
import org.example.counseling_backend.DTO.response.ConsultationMessageResponseDTO;
import org.example.counseling_backend.common.service.ConsultationMessageService;
import org.example.counseling_backend.common.service.ConsultationSessionService;
import org.example.counseling_backend.entity.ConsultationSession;
import org.example.counseling_backend.exception.BusinessException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.extern.slf4j.Slf4j;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;

@Slf4j
@Service
public class PsychologicalSupportService {
  // 会话有效期（毫秒），默认 24 小时
  private static final long SESSION_VALIDITY_MILLIS = 24 * 60 * 60 * 1000L;
  // 会话状态：进行中（前端据此判断是否为临时会话）
  private static final String SESSION_STATUS_ACTIVE = "ACTIVE";
  // 返回给前端的会话 ID 前缀
  private static final String SESSION_ID_PREFIX = "session_";
  // 大模型对话记忆的会话 ID 前缀
  private static final String CONVERSATION_ID_PREFIX = "conversation_";

  private final ChatClient chatClient;
  private final ConsultationSessionService consultationSessionService;
  private final ConsultationMessageService consultationMessageService;

  // 当前使用的模型名称，落库时写入 consultation_message.ai_model
  @Value("${spring.ai.openai.chat.options.model:unknown}")
  private String aiModelName;

  /**
   * ChatClient 由 Spring AI 自动配置的 Builder 构建：
   * 这里挂上 MessageChatMemoryAdvisor，让模型自动带上多轮对话历史，
   * 业务代码就不需要再手动维护 chatMemory。
   */
  public PsychologicalSupportService(
      ChatClient.Builder chatClientBuilder,
      ChatMemory chatMemory,
      ConsultationSessionService consultationSessionService,
      ConsultationMessageService consultationMessageService) {
    this.chatClient = chatClientBuilder
        .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
        .build();
    this.consultationSessionService = consultationSessionService;
    this.consultationMessageService = consultationMessageService;
  }

  /**
   * 开启一次心理支持会话：先落库会话记录，再把初始消息作为用户的第一条消息落库，
   * 最后把会话信息转换成前端需要的结构。
   *
   * @param userId    当前登录用户 ID
   * @param createDTO 创建参数
   * @return 会话信息（sessionId、status 等）
   */
  @Transactional(rollbackFor = Exception.class)
  public StructOutPut.StreamChatSession startSession(Long userId, ConsultationSessionCreateDTO createDTO) {
    ConsultationSession session = consultationSessionService.createSession(userId, createDTO);

    // 初始消息作为用户的第一条消息落库，消息条数据此统计
    var initialMessage = consultationMessageService.saveUserMessage(
        session.getId(), createDTO.getInitialMessage(), null);
    long messageCount = consultationMessageService.countBySessionId(session.getId());

    LocalDateTime startedAt = session.getStartedAt() == null ? LocalDateTime.now() : session.getStartedAt();
    long startTime = startedAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

    return new StructOutPut.StreamChatSession(
        SESSION_ID_PREFIX + session.getId(),
        session.getUserId(),
        initialMessage.getContent(),
        startTime,
        startTime + SESSION_VALIDITY_MILLIS,
        (int) messageCount,
        SESSION_STATUS_ACTIVE);
  }

  /**
   * 流式心理对话：把用户消息落库后，订阅大模型的流式输出并逐段推给前端。
   *
   * @param sessionId   前端会话 ID（形如 session_12）
   * @param userMessage 用户本轮输入
   * @return 大模型逐段输出的文本
   */
  public Flux<String> streamPsychologicalChat(String sessionId, String userMessage) {
    return Flux.create((FluxSink<String> sink) -> {
      Long dbSessionId = extractSessionId(sessionId);
      if (dbSessionId == null) {
        sink.error(new BusinessException("会话ID格式错误"));
        return;
      }

      // 是否为初始消息：会话的第一条用户消息已在 startSession 中落库，避免重复保存
      boolean isInitialMessage = false;
      Integer messageCount = consultationMessageService.getMessageCountBySessionId(dbSessionId);
      if (messageCount != null && messageCount == 1) {
        ConsultationMessageResponseDTO lastMessage = consultationMessageService.getLastMessageBySessionId(dbSessionId);
        if (lastMessage != null && lastMessage.getSenderType() != null && lastMessage.getSenderType() == 1
            && userMessage.equals(lastMessage.getContent())) {
          isInitialMessage = true;
        }
      }
      if (!isInitialMessage) {
        // 保存用户消息到数据库
        consultationMessageService.saveUserMessage(dbSessionId, userMessage, null);
      }
//用于存储AI完成的响应
StringBuilder fullResponse = new StringBuilder();
      // 对话记忆管理：同一会话共用同一个 conversationId，
      // 用户消息由 MessageChatMemoryAdvisor 负责写入记忆，这里不要再手动 chatMemory.add，否则会重复。
      String conversationId = CONVERSATION_ID_PREFIX + dbSessionId;

      Disposable subscription = chatClient.prompt()
          .system(PromptManage.PSYCHOLOGICAL_SUPPORT_SYSTEM_PROMPT)
          .user(userMessage)
          .advisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, conversationId))
          .stream()
          .content()
          .subscribe(
              // 收到一段增量内容：累积到完整回复，并实时推给前端
              chunk -> {
                fullResponse.append(chunk);
                sink.next(chunk);
              },
              // 大模型报错：把错误传给前端（由 Controller 转成 SSE error 事件）
              error -> {
                log.error("大模型流式对话失败, sessionId={}", sessionId, error);
                sink.error(error);
              },
              // 流正常结束：把 AI 完整回复落库
              // 注意：AI 回复已由 MessageChatMemoryAdvisor 自动写入 chatMemory，
              // 这里不要再手动 chatMemory.add，否则下一轮对话历史里会出现重复的 AI 消息。
              () -> {
                try {
                  if (!fullResponse.isEmpty()) {
                    consultationMessageService.saveAimessage(dbSessionId, fullResponse.toString(), aiModelName);
                  }
                } catch (Exception e) {
                  // 落库失败不影响已经推送给前端的内容，但要记录日志
                  log.error("保存 AI 回复失败, sessionId={}", sessionId, e);
                }
                sink.complete();
              });
      
      // 前端断开 / 流被取消时，及时取消对大模型的订阅，避免浪费 token
      sink.onCancel(subscription::dispose);
      sink.onDispose(subscription::dispose);
    }, FluxSink.OverflowStrategy.BUFFER);
  }

  /**
   * 把前端的 session_12 解析成数据库主键 12。
   *
   * @return 解析失败返回 null
   */
  public Long extractSessionId(String sessionId) {
    if (sessionId != null && sessionId.startsWith(SESSION_ID_PREFIX)) {
      String idStr = sessionId.substring(SESSION_ID_PREFIX.length());
      try {
        return Long.parseLong(idStr);
      } catch (NumberFormatException e) {
        // 形如 session_abc 的非法 ID
        return null;
      }
    }

    return null;
  }
}
