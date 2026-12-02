import http from './http'

/**
 * 数据接口（与 iot-server 实际实现对齐）
 *   GET /api/overview
 *   GET /api/device/list
 *   GET /api/alarms?page=&size=
 *   GET /api/stats/minute  ·  /api/stats/sensor
 *   GET /api/audit?page=&size=
 */

/** 顶部 KPI */
export const getOverview = () => http.get('/api/overview')

/** 设备清单 + 最新读数（字段：deviceId/name/location/status/temperature/humidity/alarming） */
export const getDevices = () => http.get('/api/device/list')

/** 报警明细分页（PageResult：list/total/page/size） */
export const getAlarms = (page = 1, size = 20) =>
  http.get('/api/alarms', { params: { page, size } })

/** 最新 N 条：后端优先读 Redis（Spark 实时写入），没有就退回 MySQL */
export async function getLatestAlarms(limit = 5) {
  try {
    return await http.get('/api/alarms/latest', { params: { limit } })
  } catch {
    // 老后端没有这个接口时，退回分页接口的第一页
    const page = await getAlarms(1, limit)
    return page?.list || []
  }
}

/** 每分钟报警次数 */
export const getMinuteStats = () => http.get('/api/stats/minute')

/** 按设备聚合 */
export const getSensorStats = () => http.get('/api/stats/sensor')

/** 审计日志（字段：sysName/targetType/fromValue/toValue/reason/createdAt） */
export const getAuditLogs = (page = 1, size = 4) =>
  http.get('/api/audit', { params: { page, size } })
