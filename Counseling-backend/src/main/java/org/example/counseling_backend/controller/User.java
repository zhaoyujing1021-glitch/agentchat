package org.example.counseling_backend.controller;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.example.counseling_backend.DTO.command.UserLoginCommandDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.service.UserService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
public class User {
  @Resource
  private UserService userService;

  @PostMapping("/login")
  public Result<UserLoginResponseDTO> login(@Valid @RequestBody UserLoginCommandDTO commandDTO) {
    System.out.println(commandDTO.getUsername());
    System.out.println(commandDTO.getPassword());
    Result<UserLoginResponseDTO> result = userService.login(commandDTO);
    System.out.println(result);
    return result;
  }
}