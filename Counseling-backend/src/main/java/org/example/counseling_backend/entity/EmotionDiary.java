package org.example.counseling_backend.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 情绪日记实体，对应 emotion_diary 表。
 * <p>
 * 表上存在 user_id + diary_date 的唯一索引，因此写入时必须先查后改（upsert）。
 * </p>
 */
@Data
@TableName("emotion_diary")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmotionDiary {

  @TableId(type = IdType.AUTO)
  private Long id;

  @TableField("user_id")
  private Long userId;

  @TableField("diary_date")
  private LocalDate diaryDate;

  /** 情绪评分 1-10 */
  @TableField("mood_score")
  private Integer moodScore;

  @TableField("dominant_emotion")
  private String dominantEmotion;

  @TableField("emotion_triggers")
  private String emotionTriggers;

  @TableField("diary_content")
  private String diaryContent;

  /** 睡眠质量 1-5 */
  @TableField("sleep_quality")
  private Integer sleepQuality;

  /** 压力水平 1-5 */
  @TableField("stress_level")
  private Integer stressLevel;

  /** AI 情绪分析结果（JSON 字符串） */
  @TableField("ai_emotion_analysis")
  private String aiEmotionAnalysis;

  @TableField("ai_analysis_updated_at")
  private LocalDateTime aiAnalysisUpdatedAt;

  @TableField("created_at")
  private LocalDateTime createdAt;

  @TableField("updated_at")
  private LocalDateTime updatedAt;
}
