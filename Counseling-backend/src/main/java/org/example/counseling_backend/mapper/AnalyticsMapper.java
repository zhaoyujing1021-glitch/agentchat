package org.example.counseling_backend.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 数据看板聚合查询。
 * <p>
 * 所有统计均直接查库得出，不写死假数据；时间范围统一为「近 7 天（含今天）」或全量。
 * </p>
 */
@Mapper
public interface AnalyticsMapper {

  /**
   * 顶部四个统计卡片。
   */
  @Select("""
      SELECT
        (SELECT COUNT(*) FROM user)                                          AS totalUsers,
        (SELECT COUNT(DISTINCT t.uid) FROM (
            SELECT user_id AS uid FROM consultation_session
              WHERE started_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
            UNION
            SELECT user_id AS uid FROM emotion_diary
              WHERE diary_date >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
        ) t)                                                                 AS activeUsers,
        (SELECT COUNT(*) FROM emotion_diary)                                 AS totalDiaries,
        (SELECT COUNT(*) FROM emotion_diary WHERE diary_date = CURDATE())    AS todayNewDiaries,
        (SELECT COUNT(*) FROM consultation_session)                          AS totalSessions,
        (SELECT COUNT(*) FROM consultation_session
           WHERE DATE(started_at) = CURDATE())                               AS todayNewSessions,
        (SELECT COALESCE(ROUND(AVG(mood_score), 1), 0) FROM emotion_diary)   AS avgMoodScore
      """)
  Map<String, Object> selectSystemOverview();

  /**
   * 平均会话时长（分钟）：用「会话开始时间 → 最后一条消息时间」估算。
   */
  @Select("""
      SELECT COALESCE(ROUND(AVG(TIMESTAMPDIFF(MINUTE, s.started_at, m.last_at)), 0), 0) AS avgDurationMinutes
      FROM consultation_session s
      JOIN (
        SELECT session_id, MAX(created_at) AS last_at
        FROM consultation_message
        GROUP BY session_id
      ) m ON m.session_id = s.id
      WHERE m.last_at > s.started_at
      """)
  Map<String, Object> selectAvgDuration();

  /**
   * 近 7 天情绪趋势（按天平均分 + 记录数）。
   */
  @Select("""
      SELECT DATE_FORMAT(diary_date, '%Y-%m-%d') AS date,
             ROUND(AVG(mood_score), 1)           AS avgMoodScore,
             COUNT(*)                            AS recordCount
      FROM emotion_diary
      WHERE diary_date >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
      GROUP BY DATE_FORMAT(diary_date, '%Y-%m-%d')
      ORDER BY DATE_FORMAT(diary_date, '%Y-%m-%d')
      """)
  List<Map<String, Object>> selectEmotionTrend();

  /**
   * 近 7 天咨询会话趋势（会话数 + 参与用户数）。
   */
  @Select("""
      SELECT DATE_FORMAT(started_at, '%Y-%m-%d') AS date,
             COUNT(*)                            AS sessionCount,
             COUNT(DISTINCT user_id)             AS userCount
      FROM consultation_session
      WHERE started_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
      GROUP BY DATE_FORMAT(started_at, '%Y-%m-%d')
      ORDER BY DATE_FORMAT(started_at, '%Y-%m-%d')
      """)
  List<Map<String, Object>> selectConsultationDaily();

  /**
   * 近 7 天新增用户。
   */
  @Select("""
      SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS date,
             COUNT(*)                            AS newUsers
      FROM user
      WHERE created_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
      GROUP BY DATE_FORMAT(created_at, '%Y-%m-%d')
      ORDER BY DATE_FORMAT(created_at, '%Y-%m-%d')
      """)
  List<Map<String, Object>> selectNewUsersDaily();

  /**
   * 近 7 天写情绪日记的用户数（按天去重）。
   */
  @Select("""
      SELECT DATE_FORMAT(diary_date, '%Y-%m-%d') AS date,
             COUNT(DISTINCT user_id)             AS diaryUsers
      FROM emotion_diary
      WHERE diary_date >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
      GROUP BY DATE_FORMAT(diary_date, '%Y-%m-%d')
      ORDER BY DATE_FORMAT(diary_date, '%Y-%m-%d')
      """)
  List<Map<String, Object>> selectDiaryUsersDaily();

  /**
   * 近 7 天活跃用户数（当天有日记或有会话的用户，去重）。
   */
  @Select("""
      SELECT t.d AS date,
             COUNT(DISTINCT t.uid) AS activeUsers
      FROM (
        SELECT DATE_FORMAT(diary_date, '%Y-%m-%d') AS d, user_id AS uid
        FROM emotion_diary
        WHERE diary_date >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
        UNION ALL
        SELECT DATE_FORMAT(started_at, '%Y-%m-%d') AS d, user_id AS uid
        FROM consultation_session
        WHERE started_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
      ) t
      GROUP BY t.d
      """)
  List<Map<String, Object>> selectActiveUsersDaily();
}
