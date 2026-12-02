import http from './http'

/** 审计日志分页（ADMIN） */
export const listAudit = (page = 1, size = 20) =>
  http.get('/api/audit', { params: { page, size } })

/** 动作 → 中文 */
export const ACTION_CN = {
  SENSOR_STATUS_CHANGE: '设备状态变更',
  ALARM_ACK: '报警处置',
  LOGIN: '登录',
  LOGOUT: '登出',
  REPORT_GENERATE: '生成报告',
}

/** 对象类型 → 中文 */
export const TARGET_CN = {
  DEVICE: '设备',
  SENSOR: '设备',
  ALARM: '报警',
  REPORT: '报告',
}
