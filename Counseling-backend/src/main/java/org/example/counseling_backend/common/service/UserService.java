package org.example.counseling_backend.common.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.counseling_backend.DTO.command.UserLoginCommandDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.entity.User;
import org.example.counseling_backend.exception.BusinessException;
import org.example.counseling_backend.mapper.UserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class UserService {
  @Resource
  private UserMapper userMapper;

  public Result<UserLoginResponseDTO> login(UserLoginCommandDTO commandDTO) {
    // 构建查询条件
    LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
    queryWrapper.eq(User::getUsername, commandDTO.getUsername())
        .or()
        .eq(User::getEmail, commandDTO.getUsername());
    // 调用MP API查询
    User user = userMapper.selectOne(queryWrapper);
    System.out.println(user);

    // 判断用户是否存在
    if (user == null) {
      throw new BusinessException("用户不存在");
    }
    // 验证密码
    return null;
  }
}