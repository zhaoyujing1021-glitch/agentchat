package org.example.counseling_backend.common.service;

import java.time.LocalDateTime;

import org.example.counseling_backend.DTO.command.ConsultationSessionCreateDTO;
import org.example.counseling_backend.common.ResultCode;
import org.example.counseling_backend.entity.ConsultationSession;
import org.example.counseling_backend.entity.User;
import org.example.counseling_backend.exception.BusinessException;
import org.example.counseling_backend.mapper.ConsultationSessionMapper;
import org.example.counseling_backend.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;

@Service
public class ConsultationSessionService {
  // 默认会话标题前缀，与前端展示的助手名称保持一致
  private static final String DEFAULT_TITLE_PREFIX = "宁渡AI助手 - ";
  // 默认标题中使用的时间格式
  private static final String DEFAULT_TITLE_TIME_PATTERN = "MM-dd HH:mm";

  @Autowired
  private UserMapper userMapper;

  @Autowired
  private ConsultationSessionMapper consultationSessionMapper;

  /**
   * 创建一条咨询会话记录
   *
   * @param userId    当前登录用户 ID
   * @param createDTO 创建参数（sessionTitle 可为空，为空时自动生成默认标题）
   * @return 已写入数据库的会话记录（包含自增主键 id）
   */
  public ConsultationSession createSession(Long userId, ConsultationSessionCreateDTO createDTO) {
    if (userId == null) {
      throw new BusinessException("未获取到当前登录用户，请先登录");
    }
    if (createDTO == null) {
      throw new BusinessException(ResultCode.PARAM_MISSING.getMsg());
    }

    // 验证用户是否存在
    User user = userMapper.selectById(userId);
    if (user == null) {
      throw new BusinessException(ResultCode.USER_NOT_EXIST.getMsg());
    }

    // 创建会话记录
    ConsultationSession session = ConsultationSession.builder()
        .userId(userId)
        .sessionTitle(resolveSessionTitle(createDTO.getSessionTitle()))
        .startedAt(LocalDateTime.now())
        .build();

    // 插入记录
    consultationSessionMapper.insert(session);
    return session;
  }

  /**
   * 解析会话标题：标题为空时按「前缀 + 当前时间」生成默认标题
   */
  private String resolveSessionTitle(String sessionTitle) {
    if (StrUtil.isNotBlank(sessionTitle)) {
      return sessionTitle.trim();
    }
    return DEFAULT_TITLE_PREFIX + DateUtil.format(LocalDateTime.now(), DEFAULT_TITLE_TIME_PATTERN);
  }
}
