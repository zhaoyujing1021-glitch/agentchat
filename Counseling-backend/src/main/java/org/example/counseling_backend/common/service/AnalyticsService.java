package org.example.counseling_backend.common.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.enumClass.UserType;
import org.example.counseling_backend.exception.BusinessException;
import org.example.counseling_backend.mapper.AnalyticsMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 数据看板聚合服务。
 * <p>
 * 字段名严格对齐 views/dashboard.vue 中 ECharts 的取值：
 * systemOverview / emotionTrend / consultationStats / userActivity。
 * </p>
 */
@Service
public class AnalyticsService {

  /** 统计天数：近 7 天（含今天） */
  private static final int DAYS = 7;

  @Autowired
  private AnalyticsMapper analyticsMapper;

  @Autowired
  private UserService userService;

  public Map<String, Object> overview(Long currentUserId) {
    assertAdmin(currentUserId);

    List<LocalDate> days = lastDays();

    // ---------------- systemOverview ----------------
    Map<String, Object> overviewRow = analyticsMapper.selectSystemOverview();
    Map<String, Object> systemOverview = new LinkedHashMap<>();
    systemOverview.put("totalUsers", toLong(pick(overviewRow, "totalUsers")));
    systemOverview.put("activeUsers", toLong(pick(overviewRow, "activeUsers")));
    systemOverview.put("totalDiaries", toLong(pick(overviewRow, "totalDiaries")));
    systemOverview.put("todayNewDiaries", toLong(pick(overviewRow, "todayNewDiaries")));
    systemOverview.put("totalSessions", toLong(pick(overviewRow, "totalSessions")));
    systemOverview.put("todayNewSessions", toLong(pick(overviewRow, "todayNewSessions")));
    systemOverview.put("avgMoodScore", round1(toDouble(pick(overviewRow, "avgMoodScore"))));

    // ---------------- emotionTrend ----------------
    Map<String, Map<String, Object>> emotionByDate = indexByDate(analyticsMapper.selectEmotionTrend());
    List<Map<String, Object>> emotionTrend = new ArrayList<>();
    for (LocalDate day : days) {
      Map<String, Object> row = emotionByDate.get(day.toString());
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("date", day.toString());
      // 当天无记录时 avgMoodScore 返回 null，折线图会自动留空，不会出现"0 分"误导
      item.put("avgMoodScore", row == null ? null : round1(toDouble(pick(row, "avgMoodScore"))));
      item.put("recordCount", row == null ? 0L : toLong(pick(row, "recordCount")));
      emotionTrend.add(item);
    }

    // ---------------- consultationStats ----------------
    Map<String, Map<String, Object>> consultationByDate =
        indexByDate(analyticsMapper.selectConsultationDaily());
    List<Map<String, Object>> dailyTrend = new ArrayList<>();
    for (LocalDate day : days) {
      Map<String, Object> row = consultationByDate.get(day.toString());
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("date", day.toString());
      item.put("sessionCount", row == null ? 0L : toLong(pick(row, "sessionCount")));
      item.put("userCount", row == null ? 0L : toLong(pick(row, "userCount")));
      dailyTrend.add(item);
    }

    Map<String, Object> durationRow = analyticsMapper.selectAvgDuration();
    Map<String, Object> consultationStats = new LinkedHashMap<>();
    consultationStats.put("totalSessions", toLong(pick(overviewRow, "totalSessions")));
    consultationStats.put("avgDurationMinutes", toLong(pick(durationRow, "avgDurationMinutes")));
    consultationStats.put("dailyTrend", dailyTrend);

    // ---------------- userActivity ----------------
    Map<String, Map<String, Object>> activeByDate = indexByDate(analyticsMapper.selectActiveUsersDaily());
    Map<String, Map<String, Object>> newUsersByDate = indexByDate(analyticsMapper.selectNewUsersDaily());
    Map<String, Map<String, Object>> diaryUsersByDate = indexByDate(analyticsMapper.selectDiaryUsersDaily());

    List<Map<String, Object>> userActivity = new ArrayList<>();
    for (LocalDate day : days) {
      String key = day.toString();
      Map<String, Object> active = activeByDate.get(key);
      Map<String, Object> newUsers = newUsersByDate.get(key);
      Map<String, Object> diaryUsers = diaryUsersByDate.get(key);
      Map<String, Object> consultation = consultationByDate.get(key);

      Map<String, Object> item = new LinkedHashMap<>();
      item.put("date", key);
      item.put("activeUsers", active == null ? 0L : toLong(pick(active, "activeUsers")));
      item.put("newUsers", newUsers == null ? 0L : toLong(pick(newUsers, "newUsers")));
      item.put("diaryUsers", diaryUsers == null ? 0L : toLong(pick(diaryUsers, "diaryUsers")));
      item.put("consultationUsers", consultation == null ? 0L : toLong(pick(consultation, "userCount")));
      userActivity.add(item);
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("systemOverview", systemOverview);
    result.put("emotionTrend", emotionTrend);
    result.put("consultationStats", consultationStats);
    result.put("userActivity", userActivity);
    return result;
  }

  // ------------------------------------------------------------------
  // 工具方法
  // ------------------------------------------------------------------

  private List<LocalDate> lastDays() {
    List<LocalDate> days = new ArrayList<>(DAYS);
    LocalDate today = LocalDate.now();
    for (int i = DAYS - 1; i >= 0; i--) {
      days.add(today.minusDays(i));
    }
    return days;
  }

  private Map<String, Map<String, Object>> indexByDate(List<Map<String, Object>> rows) {
    Map<String, Map<String, Object>> indexed = new HashMap<>();
    if (rows == null) {
      return indexed;
    }
    for (Map<String, Object> row : rows) {
      Object date = pick(row, "date");
      if (date != null) {
        indexed.put(String.valueOf(date), row);
      }
    }
    return indexed;
  }

  /**
   * Map 取值：优先精确匹配，找不到再做一次大小写不敏感匹配（不同驱动对列标签大小写处理不一致）。
   */
  private Object pick(Map<String, Object> row, String key) {
    if (row == null) {
      return null;
    }
    if (row.containsKey(key)) {
      return row.get(key);
    }
    for (Map.Entry<String, Object> entry : row.entrySet()) {
      if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(key)) {
        return entry.getValue();
      }
    }
    return null;
  }

  private long toLong(Object value) {
    if (value == null) {
      return 0L;
    }
    if (value instanceof Number number) {
      return number.longValue();
    }
    try {
      return Long.parseLong(String.valueOf(value));
    } catch (NumberFormatException e) {
      return 0L;
    }
  }

  private double toDouble(Object value) {
    if (value == null) {
      return 0d;
    }
    if (value instanceof Number number) {
      return number.doubleValue();
    }
    try {
      return Double.parseDouble(String.valueOf(value));
    } catch (NumberFormatException e) {
      return 0d;
    }
  }

  private double round1(double value) {
    return Math.round(value * 10) / 10.0;
  }

  private void assertAdmin(Long currentUserId) {
    if (currentUserId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    UserLoginResponseDTO.UserDetailResponseDTO user = userService.getUserById(currentUserId);
    if (!UserType.ADMIN.getCode().equals(user.getUserType())) {
      throw new BusinessException("无权访问，仅管理员可操作");
    }
  }
}
