package org.example.counseling_backend.common.service;

import java.time.LocalDateTime;

import org.example.counseling_backend.DTO.command.EmotionDiaryCommandDTO;
import org.example.counseling_backend.DTO.response.EmotionDiaryResponseDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.entity.EmotionDiary;
import org.example.counseling_backend.enumClass.UserType;
import org.example.counseling_backend.exception.BusinessException;
import org.example.counseling_backend.mapper.EmotionDiaryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cn.hutool.core.util.StrUtil;

@Service
public class EmotionDiaryService {

  @Autowired
  private EmotionDiaryMapper emotionDiaryMapper;

  @Autowired
  private UserService userService;

  @Autowired
  private EmotionAnalysisTaskService emotionAnalysisTaskService;

  /**
   * 提交情绪日记：同一用户同一天只保留一条记录。
   * <p>
   * emotion_diary 表上有 (user_id, diary_date) 唯一索引，直接 insert 会冲突，
   * 因此这里先查后改；内容变更后旧的 AI 分析结果已失效，一并清空等待重新分析。
   * </p>
   *
   * @return 落库后的最新记录
   */
  @Transactional(rollbackFor = Exception.class)
  public EmotionDiary saveOrUpdate(Long userId, EmotionDiaryCommandDTO commandDTO) {
    if (userId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    if (commandDTO == null || commandDTO.getDiaryDate() == null) {
      throw new BusinessException("记录日期不能为空");
    }

    LocalDateTime now = LocalDateTime.now();

    EmotionDiary existing = emotionDiaryMapper.selectOne(
        new LambdaQueryWrapper<EmotionDiary>()
            .eq(EmotionDiary::getUserId, userId)
            .eq(EmotionDiary::getDiaryDate, commandDTO.getDiaryDate())
            .last("limit 1"));

    if (existing != null) {
      // 用 UpdateWrapper 显式 set，才能把 ai_emotion_analysis 更新为 NULL
      // （updateById 默认忽略 null 字段，旧分析结果会残留）
      emotionDiaryMapper.update(null, new LambdaUpdateWrapper<EmotionDiary>()
          .eq(EmotionDiary::getId, existing.getId())
          .set(EmotionDiary::getMoodScore, commandDTO.getMoodScore())
          .set(EmotionDiary::getDominantEmotion, commandDTO.getDominantEmotion())
          .set(EmotionDiary::getEmotionTriggers, commandDTO.getEmotionTriggers())
          .set(EmotionDiary::getDiaryContent, commandDTO.getDiaryContent())
          .set(EmotionDiary::getSleepQuality, commandDTO.getSleepQuality())
          .set(EmotionDiary::getStressLevel, commandDTO.getStressLevel())
          .set(EmotionDiary::getAiEmotionAnalysis, null)
          .set(EmotionDiary::getAiAnalysisUpdatedAt, null)
          .set(EmotionDiary::getUpdatedAt, now));
      EmotionDiary updated = emotionDiaryMapper.selectById(existing.getId());
      triggerAnalysisAfterCommit(existing.getId());
      return updated;
    }

    EmotionDiary diary = EmotionDiary.builder()
        .userId(userId)
        .diaryDate(commandDTO.getDiaryDate())
        .moodScore(commandDTO.getMoodScore())
        .dominantEmotion(commandDTO.getDominantEmotion())
        .emotionTriggers(commandDTO.getEmotionTriggers())
        .diaryContent(commandDTO.getDiaryContent())
        .sleepQuality(commandDTO.getSleepQuality())
        .stressLevel(commandDTO.getStressLevel())
        .createdAt(now)
        .updatedAt(now)
        .build();
    emotionDiaryMapper.insert(diary);
    triggerAnalysisAfterCommit(diary.getId());
    return diary;
  }

  /**
   * 在事务提交后再触发异步 AI 分析。
   * <p>
   * 若立即触发，异步线程可能先于事务提交读取数据，读到旧值或空记录；
   * 因此这里用 afterCommit 回调保证「先落库、后分析」。
   * </p>
   */
  private void triggerAnalysisAfterCommit(Long diaryId) {
    if (diaryId == null) {
      return;
    }
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
        public void afterCommit() {
          emotionAnalysisTaskService.analyzeDiaryAsync(diaryId);
        }
      });
    } else {
      emotionAnalysisTaskService.analyzeDiaryAsync(diaryId);
    }
  }

  /**
   * 管理端分页查询情绪日记。
   *
   * @param moodScore 前端传入的区间字符串，如 "1-3" / "4-6" / "7-10"，空值表示不筛选
   */
  public IPage<EmotionDiaryResponseDTO> pageDiaries(Long currentUserId, long current, long size,
      Long userId, String moodScore) {
    assertAdmin(currentUserId);

    Integer moodMin = null;
    Integer moodMax = null;
    if (StrUtil.isNotBlank(moodScore)) {
      int[] range = parseMoodRange(moodScore);
      moodMin = range[0];
      moodMax = range[1];
    }

    Page<EmotionDiaryResponseDTO> page = new Page<>(Math.max(current, 1L), Math.max(size, 1L));
    return emotionDiaryMapper.selectDiaryPage(page, userId, moodMin, moodMax);
  }

  /**
   * 管理端删除情绪日记。
   */
  public void deleteDiary(Long currentUserId, Long id) {
    assertAdmin(currentUserId);
    if (id == null) {
      throw new BusinessException("缺少要删除的记录ID");
    }
    EmotionDiary diary = emotionDiaryMapper.selectById(id);
    if (diary == null) {
      throw new BusinessException("情绪日记不存在或已被删除");
    }
    emotionDiaryMapper.deleteById(id);
  }

  /**
   * 解析 "1-3" / "4-6" / "7-10" 形式的评分区间，也兼容单个数字。
   */
  private int[] parseMoodRange(String moodScore) {
    String value = moodScore.trim();
    String[] parts = value.split("-");
    try {
      if (parts.length == 1) {
        int single = Integer.parseInt(parts[0].trim());
        return new int[] { single, single };
      }
      int min = Integer.parseInt(parts[0].trim());
      int max = Integer.parseInt(parts[1].trim());
      if (min > max) {
        int temp = min;
        min = max;
        max = temp;
      }
      return new int[] { min, max };
    } catch (NumberFormatException e) {
      throw new BusinessException("情绪评分区间格式错误，应为 1-3 这样的形式");
    }
  }

  /**
   * 管理端接口权限校验：仅 userType == 2 可访问。
   */
  public void assertAdmin(Long currentUserId) {
    if (currentUserId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    UserLoginResponseDTO.UserDetailResponseDTO user = userService.getUserById(currentUserId);
    if (!UserType.ADMIN.getCode().equals(user.getUserType())) {
      throw new BusinessException("无权访问，仅管理员可操作");
    }
  }
}
