package org.example.counseling_backend.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.counseling_backend.DTO.response.EmotionDiaryResponseDTO;
import org.example.counseling_backend.entity.EmotionDiary;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;

@Mapper
public interface EmotionDiaryMapper extends BaseMapper<EmotionDiary> {

  /**
   * 管理端分页查询情绪日记，联表带出用户名/昵称。
   * <p>
   * {@code moodMin}/{@code moodMax} 由前端传入的区间字符串（如 "1-3"）解析而来，
   * 为空表示不限制情绪评分范围。
   * </p>
   */
  @Select("""
      <script>
      SELECT d.id                                            AS id,
             d.user_id                                       AS userId,
             u.username                                      AS username,
             COALESCE(u.nickname, u.username)                AS nickname,
             d.diary_date                                    AS diaryDate,
             d.mood_score                                    AS moodScore,
             d.dominant_emotion                              AS dominantEmotion,
             d.emotion_triggers                              AS emotionTriggers,
             d.diary_content                                 AS diaryContent,
             d.sleep_quality                                 AS sleepQuality,
             d.stress_level                                  AS stressLevel,
             d.ai_emotion_analysis                           AS aiEmotionAnalysis,
             d.ai_analysis_updated_at                        AS aiAnalysisUpdatedAt,
             d.created_at                                    AS createdAt,
             d.updated_at                                    AS updatedAt
      FROM emotion_diary d
      LEFT JOIN user u ON u.id = d.user_id
      <where>
        <if test="userId != null">
          AND d.user_id = #{userId}
        </if>
        <if test="moodMin != null">
          AND d.mood_score &gt;= #{moodMin}
        </if>
        <if test="moodMax != null">
          AND d.mood_score &lt;= #{moodMax}
        </if>
      </where>
      ORDER BY d.diary_date DESC, d.id DESC
      </script>
      """)
  IPage<EmotionDiaryResponseDTO> selectDiaryPage(IPage<EmotionDiaryResponseDTO> page,
      @Param("userId") Long userId,
      @Param("moodMin") Integer moodMin,
      @Param("moodMax") Integer moodMax);
}
