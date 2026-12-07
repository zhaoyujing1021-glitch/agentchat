package org.example.counseling_backend.controller;

import org.example.counseling_backend.AiService.PsychologicalSupportService;
import org.example.counseling_backend.AiService.StructOutPut;
import org.example.counseling_backend.DTO.command.ConsultationSessionCreateDTO;
import org.example.counseling_backend.DTO.command.ConsultationStreamDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.ResultCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cn.hutool.json.JSONUtil;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

@Slf4j
@RestController
@RequestMapping("/api/psychological-chat")
public class PsychologicalChat {
  @Autowired
  private PsychologicalSupportService psychologicalSupportService;

  /**
   * 开启一次新的咨询会话
   * <p>
   * token 已由 JwtAuthticationFilter 统一校验并写入 SecurityContext，
   * 因此这里直接取认证结果中的用户 ID（与 User#getCurrentUser 一致），无需重复解析 token。
   * </p>
   */
  @PostMapping("/session/start")
  public Result<StructOutPut.StreamChatSession> startSession(
      @Valid @RequestBody ConsultationSessionCreateDTO createDTO,
      Authentication authentication) {
    // 获取当前用户
    Long userId = currentUserId(authentication);

    StructOutPut.StreamChatSession session = psychologicalSupportService.startSession(userId, createDTO);
    return Result.ok(session);
  }

  /**
   * 流式对话（SSE）
   * <p>
   * 与 startSession 一致：token 已由 JwtAuthticationFilter 统一校验并写入 SecurityContext，
   * 因此这里直接取认证结果中的用户 ID，不再手动解析 token。
   * </p>
   */
  @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<ServerSentEvent<String>> streamChat(
      @Valid @RequestBody ConsultationStreamDTO streamDTO,
      Authentication authentication) {
    // 获取当前用户
    Long userId = currentUserId(authentication);

    if (userId == null) {
      return Flux.just(ServerSentEvent.<String>builder()
          .event("error")
          .data(JSONUtil.toJsonStr(
              Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), "用户未登录")))
          .build());
    }

    // 调用服务层的流式对话，并把每个数据块包装成 SSE 事件
    return psychologicalSupportService.streamPsychologicalChat(streamDTO.getSessionId(), streamDTO.getUserMessage())
        .map(chunk -> ServerSentEvent.<String>builder()
            .event("message")
            .data(chunk)
            .build())
        // 大模型调用失败时，向 SSE 客户端推送一个 error 事件，而不是直接断开连接
        .onErrorResume(e -> {
          log.error("流式对话失败, sessionId={}", streamDTO.getSessionId(), e);
          String msg = e.getMessage() == null ? "服务暂时不可用，请稍后重试" : e.getMessage();
          return Flux.just(ServerSentEvent.<String>builder()
              .event("error")
              .data(JSONUtil.toJsonStr(Result.error(ResultCode.SYSTEM_ERROR.getCode(), msg)))
              .build());
        });
  }

  /**
   * 从 SecurityContext 的认证信息中取出当前用户 ID（与 User#getCurrentUser 一致）
   */
  private Long currentUserId(Authentication authentication) {
    return authentication !=  null && authentication.getPrincipal() instanceof Long
        ? (Long) authentication.getPrincipal()
        : null;
  }
}
