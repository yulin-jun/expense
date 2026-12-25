/**
 * 通用格式化工具
 * 金额统一保留 2 位小数并加千分位；日期统一 yyyy-MM-dd。
 */

const AMOUNT_FORMATTER = new Intl.NumberFormat('zh-CN', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2
})

/**
 * 金额格式化：1234.5 -> "1,234.50"；空值/非法值 -> "0.00"
 * @param {number|string|null|undefined} value
 * @param {string} prefix 前缀，默认 "¥"
 */
export function formatAmount(value, prefix = '¥') {
  const num = Number(value)
  if (!Number.isFinite(num)) return `${prefix}0.00`
  return `${prefix}${AMOUNT_FORMATTER.format(num)}`
}

/** 金额格式化（不带货币符号），用于表格右对齐展示 */
export function formatNumber(value) {
  const num = Number(value)
  if (!Number.isFinite(num)) return '0.00'
  return AMOUNT_FORMATTER.format(num)
}

const pad = (n) => String(n).padStart(2, '0')

/**
 * 日期格式化，兼容 Date / 时间戳 / ISO 字符串 / "yyyy-MM-dd HH:mm:ss"
 * @param {Date|string|number|null|undefined} value
 * @param {boolean} withTime 是否输出时间部分
 */
export function formatDate(value, withTime = false) {
  if (!value) return '-'

  const date = value instanceof Date ? value : new Date(String(value).replace(/-/g, '/'))
  if (Number.isNaN(date.getTime())) return String(value)

  const ymd = `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
  if (!withTime) return ymd

  return `${ymd} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

/** 仅时间部分 HH:mm */
export function formatTime(value) {
  if (!value) return '-'
  const date = value instanceof Date ? value : new Date(String(value).replace(/-/g, '/'))
  if (Number.isNaN(date.getTime())) return String(value)
  return `${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/** 金额求和，规避浮点误差（按分累加） */
export function sumAmount(list, getter = (row) => row.amount) {
  const totalCents = (list || []).reduce((acc, row) => {
    const num = Number(getter(row))
    return acc + (Number.isFinite(num) ? Math.round(num * 100) : 0)
  }, 0)
  return totalCents / 100
}

/** 手机号脱敏：138****8000 */
export function maskPhone(phone) {
  if (!phone || phone.length < 7) return phone || '-'
  return `${phone.slice(0, 3)}****${phone.slice(-4)}`
}
