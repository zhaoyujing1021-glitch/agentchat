package org.example.counseling_backend.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.example.counseling_backend.AiService.PsychologicalSupportService;
import org.example.counseling_backend.AiService.StructOutPut;
import org.example.counseling_backend.DTO.command.ConsultationSessionCreateDTO;
import org.example.counseling_backend.DTO.command.ConsultationStreamDTO;
import org.example.counseling_backend.DTO.response.ConsultationMessageResponseDTO;
import org.example.counseling_backend.DTO.response.SessionListItemDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.ResultCode;
import org.example.counseling_backend.common.service.ConsultationMessageService;
import org.example.counseling_backend.common.service.ConsultationSessionService;
import org.example.counseling_backend.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cn.hutool.json.JSONUtil;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import com.baomidou.mybatisplus.core.metadata.IPage;

@Slf4j
@RestController
@RequestMapping("/api/psychological-chat")
public class PsychologicalChat {
  @Autowired
  private PsychologicalSupportService psychologicalSupportService;

  @Autowired
  private ConsultationSessionService consultationSessionService;

  @Autowired
  private ConsultationMessageService consultationMessageService;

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
   * 分页查询会话列表。
   * <p>
   * 普通用户仅返回自己的会话；管理员（userType == 2）返回全量会话并带出用户昵称。
   * 每条记录已聚合 lastMessageContent / lastMessageTime / messageCount。
   * </p>
   */
  @GetMapping("/sessions")
  public Result<IPage<SessionListItemDTO>> pageSessions(
      @RequestParam(defaultValue = "1") long current,
      @RequestParam(defaultValue = "10") long size,
      Authentication authentication) {
    Long userId = requireUserId(authentication);
    return Result.ok(consultationSessionService.pageSessions(userId, current, size));
  }

  /**
   * 查询指定会话的全部历史消息（按时间正序），会校验当前用户是否有权访问该会话。
   */
  @GetMapping("/sessions/{sessionId}/messages")
  public Result<List<ConsultationMessageResponseDTO>> listSessionMessages(
      @PathVariable String sessionId,
      Authentication authentication) {
    Long userId = requireUserId(authentication);
    // 先做权限校验（含 ID 格式与归属判断），再查询消息
    var session = consultationSessionService.getAccessibleSession(sessionId, userId);
    return Result.ok(consultationMessageService.listBySessionIdAsc(session.getId()));
  }

  /**
   * 删除会话及其关联的全部消息记录，会校验当前用户是否有权删除该会话。
   */
  @DeleteMapping("/sessions/{sessionId}")
  public Result<Void> deleteSession(
      @PathVariable String sessionId,
      Authentication authentication) {
    consultationSessionService.deleteSession(sessionId, requireUserId(authentication));
    return Result.ok();
  }

  /**
   * 读取会话最后一次情绪分析结果。
   * <p>
   * 暂无分析数据时返回一份带默认值的结构（不报错），保证前端情绪面板可正常渲染。
   * </p>
   */
  @GetMapping("/session/{sessionId}/emotion")
  public Result<Map<String, Object>> getSessionEmotion(
      @PathVariable String sessionId,
      Authentication authentication) {
    return Result.ok(consultationSessionService.getEmotionAnalysis(sessionId, requireUserId(authentication)));
  }

  /**
   * 流式对话（SSE）
   * <p>
   * 协议约定（与前端 consultation.vue 对齐）：
   * </p>
   * <ul>
   *   <li>{@code event: message} + {@code data: {"code":"200","data":{"content":"增量文本"}}}：正常文本增量</li>
   *   <li>{@code event: done} + {@code data: {"code":"200"}}：本轮回复正常结束，前端据此复位输入状态</li>
   *   <li>{@code event: error} + {@code data: {"code":"...","msg":"错误信息"}}：异常，前端展示 msg</li>
   * </ul>
   * <p>
   * 注意：用户信息必须在进入 Flux 异步流之前（当前 Web 线程内）提取完毕，
   * 否则 Reactor 的订阅线程里 SecurityContext 为空，取不到用户。
   * </p>
   */
  @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public ResponseEntity<Flux<ServerSentEvent<String>>> streamChat(
      @Valid @RequestBody ConsultationStreamDTO streamDTO,
      Authentication authentication) {
    // 关键：在进入异步 Flux 之前，于当前请求线程内一次性取出用户 ID
    final Long userId = currentUserId(authentication);

    HttpHeaders headers = new HttpHeaders();
    // SSE 禁止缓存，避免中间层/浏览器缓存事件流
    headers.setCacheControl("no-cache");
    headers.add("X-Accel-Buffering", "no");
    headers.add(HttpHeaders.CONNECTION, "keep-alive");

    if (userId == null) {
      return ResponseEntity.ok()
          .headers(headers)
          .body(Flux.just(errorEvent(ResultCode.UNAUTHORIZED.getCode(), "用户未登录，请先登录")));
    }

    final Flux<ServerSentEvent<String>> body = psychologicalSupportService
        .streamPsychologicalChat(streamDTO.getSessionId(), streamDTO.getUserMessage())
        // 每个文本增量封装为 {"code":"200","data":{"content":"..."}}，由 JSON 库负责特殊字符转义
        .map(PsychologicalChat::messageEvent)
        // 关键时序：先把本轮情绪分析落库，再发送 done 并关闭流。
        // 前端收到 done 后会立刻请求 /emotion，必须保证此时读到的是最新分析结果。
        .concatWith(psychologicalSupportService.analyzeSessionEmotion(streamDTO.getSessionId())
            .then(Mono.just(doneEvent())))
        // 任意环节异常（含大模型调用失败）：改为推送 error 事件，而不是直接断开连接
        .onErrorResume(e -> {
          log.error("流式对话失败, sessionId={}, userId={}", streamDTO.getSessionId(), userId, e);
          String msg = e.getMessage() == null ? "服务暂时不可用，请稍后重试" : e.getMessage();
          return Flux.just(errorEvent(ResultCode.SYSTEM_ERROR.getCode(), msg));
        });

    return ResponseEntity.ok().headers(headers).body(body);
  }

  /**
   * 正常文本增量事件
   */
  private static ServerSentEvent<String> messageEvent(String chunk) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("code", ResultCode.SUCCESS.getCode());
    payload.put("data", Map.of("content", chunk == null ? "" : chunk));
    return ServerSentEvent.<String>builder()
        .event("message")
        .data(JSONUtil.toJsonStr(payload))
        .build();
  }

  /**
   * 流正常结束事件
   */
  private static ServerSentEvent<String> doneEvent() {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("code", ResultCode.SUCCESS.getCode());
    return ServerSentEvent.<String>builder()
        .event("done")
        .data(JSONUtil.toJsonStr(payload))
        .build();
  }

  /**
   * 异常事件（前端读取 msg 字段展示）
   */
  private static ServerSentEvent<String> errorEvent(String code, String msg) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("code", code);
    payload.put("msg", msg);
    return ServerSentEvent.<String>builder()
        .event("error")
        .data(JSONUtil.toJsonStr(payload))
        .build();
  }

  /**
   * 从 SecurityContext 的认证信息中取出当前用户 ID（与 User#getCurrentUser 一致）
   */
  private Long currentUserId(Authentication authentication) {
    return authentication != null && authentication.getPrincipal() instanceof Long
        ? (Long) authentication.getPrincipal()
        : null;
  }

  /**
   * 同 {@link #currentUserId(Authentication)}，但取不到时直接抛业务异常。
   */
  private Long requireUserId(Authentication authentication) {
    Long userId = currentUserId(authentication);
    if (userId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    return userId;
  }
}
