package org.example.counseling_backend.common.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.counseling_backend.DTO.command.UserLoginCommandDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.service.convert.UserConvert;
import org.example.counseling_backend.entity.User;
import org.example.counseling_backend.exception.BusinessException;
import org.example.counseling_backend.mapper.UserMapper;
import org.example.counseling_backend.util.JwtTokenUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class UserService {
  @Resource
  private UserMapper userMapper;
  private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

  public UserLoginResponseDTO login(UserLoginCommandDTO commandDTO) {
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
    String inputPassword = commandDTO.getPassword().trim();
    if (!passwordEncoder.matches(inputPassword, user.getPassword())) {
      throw new BusinessException("密码错误");
    }

    // 检查用户的状态
    if (!user.isActive()) {
      throw new BusinessException("用户已被禁用，请联系管理员");
    }

    String token = JwtTokenUtil.generateToken(user.getId(), user.getUsername(), user.getUserType());
    System.out.println(token);
    UserLoginResponseDTO.UserDetailResponseDTO userInfo = UserConvert.entityToDetailResponse(user);
    return UserConvert.buildLoginResponse(token, userInfo);
  }
}