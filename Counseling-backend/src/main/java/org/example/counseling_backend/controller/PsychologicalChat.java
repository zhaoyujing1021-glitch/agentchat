package org.example.counseling_backend.controller;

import org.example.counseling_backend.AiService.PsychologicalSupportService;
import org.example.counseling_backend.AiService.StructOutPut;
import org.example.counseling_backend.DTO.command.ConsultationSessionCreateDTO;
import org.example.counseling_backend.common.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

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
    Long userId = authentication != null && authentication.getPrincipal() instanceof Long
        ? (Long) authentication.getPrincipal()
        : null;

    StructOutPut.StreamChatSession session = psychologicalSupportService.startSession(userId, createDTO);
    return Result.ok(session);
  }
}
