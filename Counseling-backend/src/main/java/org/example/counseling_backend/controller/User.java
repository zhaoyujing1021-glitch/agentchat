package org.example.counseling_backend.controller;

import org.example.counseling_backend.DTO.command.UserLoginCommandDTO;
import org.example.counseling_backend.DTO.command.UserRegisterCommandDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.service.UserService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/user")
public class User {
  @Resource
  private UserService userService;

  // 用户登录接口
  @PostMapping("/login")
  public Result<UserLoginResponseDTO> login(@Valid @RequestBody UserLoginCommandDTO commandDTO) {
    System.out.println(commandDTO.getUsername());
    System.out.println(commandDTO.getPassword());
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
}