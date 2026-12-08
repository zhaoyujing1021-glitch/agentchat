package org.example.counseling_backend.common.service;

import java.time.LocalDateTime;

import org.example.counseling_backend.AiService.EmotionAnalysisService;
import org.example.counseling_backend.DTO.response.EmotionAnalysisDTO;
import org.example.counseling_backend.entity.EmotionDiary;
import org.example.counseling_backend.mapper.EmotionDiaryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 情绪日记 AI 分析的异步执行器。
 * <p>
 * 独立成 Bean 是为了让 {@code @Async} 代理生效（同类内部调用不会走代理）。
 * 异步线程内直接按主键 update，不依赖原请求的事务上下文。
 * </p>
 */
@Slf4j
@Service
public class EmotionAnalysisTaskService {

  @Autowired
  private EmotionDiaryMapper emotionDiaryMapper;

  @Autowired
  private EmotionAnalysisService emotionAnalysisService;

  /**
   * 异步生成并落库一条情绪日记的 AI 分析结果。
   *
   * @param diaryId 日记主键（调用方需保证事务已提交）
   */
  @Async("emotionAnalysisExecutor")
  public void analyzeDiaryAsync(Long diaryId) {
    if (diaryId == null) {
      return;
    }
    long start = System.currentTimeMillis();
    try {
      EmotionDiary diary = emotionDiaryMapper.selectById(diaryId);
      if (diary == null) {
        log.warn("情绪日记不存在，跳过 AI 分析, diaryId={}", diaryId);
        return;
      }

      EmotionAnalysisDTO analysis = emotionAnalysisService.analyzeDiary(diary);
      String json = JSONUtil.toJsonStr(analysis);

      // 直接按主键更新，异步线程无需事务上下文
      emotionDiaryMapper.update(null, new LambdaUpdateWrapper<EmotionDiary>()
          .eq(EmotionDiary::getId, diaryId)
          .set(EmotionDiary::getAiEmotionAnalysis, json)
          .set(EmotionDiary::getAiAnalysisUpdatedAt, LocalDateTime.now()));

      log.info("情绪日记 AI 分析完成, diaryId={}, emotion={}, score={}, 耗时={}ms",
          diaryId, analysis.getPrimaryEmotion(), analysis.getEmotionScore(),
          System.currentTimeMillis() - start);
    } catch (Exception e) {
      log.error("情绪日记 AI 分析失败, diaryId={}", diaryId, e);
    }
  }
}
