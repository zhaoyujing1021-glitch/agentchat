package org.example.counseling_backend.DTO.response;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;

/**
 * 管理端情绪日记列表项（联表带出用户信息）。
 */
@Data
public class EmotionDiaryResponseDTO {

  private Long id;

  private Long userId;

  private String username;

  private String nickname;

  private LocalDate diaryDate;

  private Integer moodScore;

  private String dominantEmotion;

  private String emotionTriggers;

  private String diaryContent;

  private Integer sleepQuality;

  private Integer stressLevel;

  /** AI 情绪分析原始 JSON 字符串，前端自行 JSON.parse 展示 */
  private String aiEmotionAnalysis;

  private LocalDateTime aiAnalysisUpdatedAt;

  private LocalDateTime createdAt;

  private LocalDateTime updatedAt;
}
