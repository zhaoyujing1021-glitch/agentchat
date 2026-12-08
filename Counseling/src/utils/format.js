import { dayjs } from 'element-plus'

/**
 * 统一时间展示：兼容后端返回的 "2026-12-08 14:00:00" 与 ISO "2026-12-08T14:00:00"。
 * 无法解析时原样返回，避免页面出现 Invalid Date。
 */
export const formatDateTime = (value, fallback = '-') => {
  if (!value) return fallback
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm') : value
}

/**
 * 只保留日期部分。
 */
export const formatDate = (value, fallback = '-') => {
  if (!value) return fallback
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD') : value
}
