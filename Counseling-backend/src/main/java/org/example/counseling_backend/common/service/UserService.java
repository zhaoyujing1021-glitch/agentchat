package org.example.counseling_backend.common.service;

import org.example.counseling_backend.DTO.command.UserLoginCommandDTO;
import org.example.counseling_backend.DTO.command.UserRegisterCommandDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.common.service.convert.UserConvert;
import org.example.counseling_backend.entity.User;
import org.example.counseling_backend.enumClass.UserType;
import org.example.counseling_backend.exception.BusinessException;
import org.example.counseling_backend.mapper.UserMapper;
import org.example.counseling_backend.util.JwtTokenUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import cn.hutool.json.JSONUtil;
import jakarta.annotation.Resource;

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
    // 生成Jwt Token
    String token = JwtTokenUtil.generateToken(user.getId(), user.getUsername(), user.getUserType());
    System.out.println(token);
    UserLoginResponseDTO.UserDetailResponseDTO userInfo = UserConvert.entityToDetailResponse(user);
    return UserConvert.buildLoginResponse(token, userInfo);
  }

  /**
   * 获取当前登录用户信息
   *
   * @param userId 从 JWT 中解析出的用户 ID
   * @param token  当前请求携带的 token（原样返回给前端）
   * @return 与登录接口一致的响应结构
   */
  public UserLoginResponseDTO getCurrentUser(Long userId, String token) {
    if (userId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    User user = userMapper.selectById(userId);
    if (user == null) {
      throw new BusinessException("用户不存在");
    }
    if (!user.isActive()) {
      throw new BusinessException("用户已被禁用，请联系管理员");
    }
    UserLoginResponseDTO.UserDetailResponseDTO userInfo = UserConvert.entityToDetailResponse(user);
    return UserConvert.buildLoginResponse(token, userInfo);
  }

  public UserLoginResponseDTO.UserDetailResponseDTO register(UserRegisterCommandDTO commandDTO) {
    System.out.println(JSONUtil.parseObj(commandDTO));
    // 验证密码是否一致
    if (!commandDTO.getPassword().equals(commandDTO.getConfirmPassword())) {
      throw new BusinessException("两次输入密码不一致");
    }
    // 检查用户名是否存在
    LambdaQueryWrapper<User> userNameQuery = new LambdaQueryWrapper<>();
    userNameQuery.eq(User::getUsername, commandDTO.getUsername());
    if (userMapper.selectCount(userNameQuery) > 0) {
      throw new BusinessException("用户名已存在");
    }

    // 检查邮箱是否存在
    LambdaQueryWrapper<User> emailQuery = new LambdaQueryWrapper<>();
    emailQuery.eq(User::getEmail, commandDTO.getEmail());
    if (userMapper.selectCount(emailQuery) > 0) {
      throw new BusinessException("邮箱已存在");
    }
    // 用户类型
    if (!UserType.isValidCode(commandDTO.getUserType())) {
      throw new BusinessException("无效的用户类型");
    }
    // 创建用户
    String password = commandDTO.getPassword().trim();
    String encodedPassword = passwordEncoder.encode(password);
    User user = UserConvert.registerCommandToEntity(commandDTO, encodedPassword);
    // 插入数据库
    userMapper.insert(user);

    return UserConvert.entityToDetailResponse(user);

  }
  public UserLoginResponseDTO.UserDetailResponseDTO getUserById(Long userId) {
    User user = userMapper.selectById(userId);
    if (user == null) {
        throw new BusinessException("用户不存在");
    }
    return UserConvert.entityToDetailResponse(user);
}
}