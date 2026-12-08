package org.example.counseling_backend.common.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import org.example.counseling_backend.DTO.command.ConsultationSessionCreateDTO;
import org.example.counseling_backend.DTO.response.SessionListItemDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.common.ResultCode;
import org.example.counseling_backend.entity.ConsultationMessage;
import org.example.counseling_backend.entity.ConsultationSession;
import org.example.counseling_backend.entity.User;
import org.example.counseling_backend.enumClass.UserType;
import org.example.counseling_backend.exception.BusinessException;
import org.example.counseling_backend.mapper.ConsultationMessageMapper;
import org.example.counseling_backend.mapper.ConsultationSessionMapper;
import org.example.counseling_backend.mapper.UserMapper;
import org.example.counseling_backend.util.SessionIdUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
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

  @Autowired
  private ConsultationMessageMapper consultationMessageMapper;

  @Autowired
  private UserService userService;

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

  /**
   * 分页查询会话列表。
   * <p>
   * 普通用户只查自己的会话；管理员查全量并带出 userNickname。
   * </p>
   */
  public IPage<SessionListItemDTO> pageSessions(Long currentUserId, long current, long size) {
    if (currentUserId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    // 管理员传 null 表示不限用户
    Long scopeUserId = isAdmin(currentUserId) ? null : currentUserId;

    Page<SessionListItemDTO> page = new Page<>(Math.max(current, 1L), Math.max(size, 1L));
    return consultationSessionMapper.selectSessionPage(page, scopeUserId);
  }

  /**
   * 按外部传入的会话 ID（29 / session_29 均可）校验访问权限，并返回会话实体。
   */
  public ConsultationSession getAccessibleSession(String rawSessionId, Long currentUserId) {
    if (currentUserId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    Long sessionId = SessionIdUtil.extract(rawSessionId);
    if (sessionId == null) {
      throw new BusinessException("会话ID格式错误");
    }
    ConsultationSession session = consultationSessionMapper.selectById(sessionId);
    if (session == null) {
      throw new BusinessException("会话不存在或已被删除");
    }
    if (!isAdmin(currentUserId) && !currentUserId.equals(session.getUserId())) {
      throw new BusinessException("无权访问该会话");
    }
    return session;
  }

  /**
   * 删除会话及其全部消息记录。
   */
  @Transactional(rollbackFor = Exception.class)
  public void deleteSession(String rawSessionId, Long currentUserId) {
    ConsultationSession session = getAccessibleSession(rawSessionId, currentUserId);

    // 先删消息，再删会话，避免产生孤儿消息
    consultationMessageMapper.delete(new LambdaQueryWrapper<ConsultationMessage>()
        .eq(ConsultationMessage::getSessionId, session.getId()));
    consultationSessionMapper.deleteById(session.getId());
  }

  /**
   * 读取会话最后一次情绪分析结果。
   * <p>
   * 该结果以 JSON 字符串存放在 consultation_session.last_emotion_analysis，
   * 未分析过时返回一份带默认值的空结构（不抛异常），保证前端面板可以直接渲染。
   * </p>
   */
  public Map<String, Object> getEmotionAnalysis(String rawSessionId, Long currentUserId) {
    ConsultationSession session = getAccessibleSession(rawSessionId, currentUserId);

    Map<String, Object> result = defaultEmotionAnalysis();
    String json = session.getLastEmotionAnalysis();
    if (StrUtil.isNotBlank(json)) {
      try {
        JSONObject parsed = JSONUtil.parseObj(json);
        result.putAll(parsed);
      } catch (Exception e) {
        // 历史数据格式异常时不要让接口 500，退回默认值即可
        log.warn("解析会话情绪分析失败, sessionId={}", session.getId(), e);
      }
    }

    // 保证数组字段一定有值，前端有 .length 调用
    if (!(result.get("improvementSuggestions") instanceof Iterable)) {
      result.put("improvementSuggestions", new ArrayList<>());
    }
    if (!(result.get("keywords") instanceof Iterable)) {
      result.put("keywords", new ArrayList<>());
    }
    return result;
  }

  /**
   * 无分析数据时的默认情绪结构，字段与前端情绪花园一一对应。
   */
  private Map<String, Object> defaultEmotionAnalysis() {
    Map<String, Object> defaults = new LinkedHashMap<>();
    defaults.put("primaryEmotion", "中性");
    defaults.put("emotionScore", 50);
    defaults.put("isNegative", false);
    defaults.put("riskLevel", 0);
    defaults.put("suggestion", "暂无情绪分析数据");
    defaults.put("riskDescription", "");
    defaults.put("keywords", new ArrayList<String>());
    defaults.put("improvementSuggestions", new ArrayList<String>());
    defaults.put("icon", "😐");
    defaults.put("label", "中性");
    return defaults;
  }

  /**
   * 当前用户是否为管理员（userType == 2）。
   */
  public boolean isAdmin(Long userId) {
    if (userId == null) {
      return false;
    }
    UserLoginResponseDTO.UserDetailResponseDTO user = userService.getUserById(userId);
    return UserType.ADMIN.getCode().equals(user.getUserType());
  }
}
