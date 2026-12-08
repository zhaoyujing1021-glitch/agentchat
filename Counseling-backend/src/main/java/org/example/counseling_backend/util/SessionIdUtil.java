package org.example.counseling_backend.util;

/**
 * 会话 ID 统一解析工具。
 * <p>
 * 对外暴露的会话 ID 形如 {@code session_29}，历史数据/前端部分位置也可能直接传纯数字 {@code 29}，
 * 因此所有接口统一通过本类解析，避免出现「有的接口认前缀、有的不认」的问题。
 * </p>
 */
public final class SessionIdUtil {

  public static final String SESSION_ID_PREFIX = "session_";

  private SessionIdUtil() {
  }

  /**
   * 兼容 {@code 29} / {@code session_29} / {@code SESSION_29} 三种写法。
   *
   * @return 数据库主键；格式非法返回 {@code null}
   */
  public static Long extract(String sessionId) {
    if (sessionId == null) {
      return null;
    }
    String value = sessionId.trim();
    if (value.isEmpty()) {
      return null;
    }
    if (value.regionMatches(true, 0, SESSION_ID_PREFIX, 0, SESSION_ID_PREFIX.length())) {
      value = value.substring(SESSION_ID_PREFIX.length()).trim();
    }
    if (value.isEmpty()) {
      return null;
    }
    try {
      return Long.parseLong(value);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /**
   * 把数据库主键格式化为对外暴露的会话 ID。
   */
  public static String format(Long id) {
    return id == null ? null : SESSION_ID_PREFIX + id;
  }
}
