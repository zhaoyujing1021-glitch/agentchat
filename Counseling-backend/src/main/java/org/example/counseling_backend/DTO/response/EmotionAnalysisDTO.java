package org.example.counseling_backend.DTO.response;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI 情绪分析结果。
 * <p>
 * 字段名与前端严格对齐，两个消费方共用同一份结构：
 * </p>
 * <ul>
 *   <li>{@code views/emotional.vue} 的「AI情绪分析结果」区块（从 emotion_diary.ai_emotion_analysis 解析）</li>
 *   <li>{@code views/consultation.vue} 的右侧「情绪花园」（来自 consultation_session.last_emotion_analysis）</li>
 * </ul>
 * <p>
 * 注意：{@code isNegative} 必须用包装类型 Boolean，
 * 这样 Lombok 生成的是 {@code getIsNegative()}，序列化后的键才是 {@code isNegative}；
 * 若用基本类型 boolean，序列化会变成 {@code negative}，前端取不到值。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmotionAnalysisDTO {

  /** 主要情绪，如「焦虑」「平静」 */
  private String primaryEmotion;

  /** 情绪强度/积极度 0-100（前端用于 el-progress 百分比） */
  private Integer emotionScore;

  /** 是否为负面情绪 */
  private Boolean isNegative;

  /** 风险等级 0正常 1关注 2预警 3危机 */
  private Integer riskLevel;

  /** 专业建议 */
  private String suggestion;

  /** 风险描述 */
  private String riskDescription;

  /** 改善建议列表 */
  private List<String> improvementSuggestions;

  /** 关键词 */
  private List<String> keywords;

  /** 情绪标签（部分前端展示用） */
  private String label;

  /** 情绪图标 emoji */
  private String icon;
}
