package org.example.counseling_backend.controller;

import org.example.counseling_backend.DTO.command.UserLoginCommandDTO;
import org.example.counseling_backend.DTO.command.UserRegisterCommandDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.service.UserService;
import org.example.counseling_backend.util.JwtTokenUtil;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/user")
public class User {
  @Resource
  private UserService userService;

  // 用户登录接口
  @PostMapping("/login")
  public Result<UserLoginResponseDTO> login(@Valid @RequestBody UserLoginCommandDTO commandDTO) {
    UserLoginResponseDTO result = userService.login(commandDTO);
    return Result.ok(result);
  }

  // 用户注册接口
  @PostMapping("/add")
  public Result<UserLoginResponseDTO.UserDetailResponseDTO> register(
      @Valid @RequestBody UserRegisterCommandDTO commandDTO) {
    UserLoginResponseDTO.UserDetailResponseDTO result = userService.register(commandDTO);
    return Result.ok(result);
  }

  /**
   * 退出登录。
   * <p>
   * JWT 是无状态的，服务端没有会话需要销毁，这里只需返回成功；
   * 真正的登出由前端清理 localStorage 中的 token / userInfo 完成。
   * </p>
   */
  @PostMapping("/logout")
  public Result<Void> logout() {
    return Result.ok();
  }

  // 获取当前登录用户信息（需要携带 token）
  @GetMapping("/current")
  public Result<UserLoginResponseDTO> getCurrentUser(
      Authentication authentication,
      HttpServletRequest request) {
    Long userId = authentication != null && authentication.getPrincipal() instanceof Long
        ? (Long) authentication.getPrincipal()
        : null;
    String token = JwtTokenUtil.extractTokenFromRequest(request);
    return Result.ok(userService.getCurrentUser(userId, token));
  }
}