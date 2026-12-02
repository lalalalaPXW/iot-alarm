import http from './http'

/** 报警明细分页 */
export const listAlarms = (page = 1, size = 20) =>
  http.get('/api/alarms', { params: { page, size } })

/**
 * 报警处置
 * payload: { deviceId, alarmType, eventTime, status, note }
 * status: ACKED / PROCESSING / CLOSED
 */
export const ackAlarm = (payload) => http.post('/api/alarms/ack', payload)

export const TYPE_CN = { TEMP: '温度', HUM: '湿度' }
export const LEVEL_CN = { WARNING: '一般', CRITICAL: '严重' }
export const ACK_CN = {
  NONE: '未处置',
  ACKED: '已确认',
  PROCESSING: '处理中',
  CLOSED: '已关闭',
}
export const ACK_ACTIONS = [
  { value: 'ACKED', label: '确认', hint: '我知道这条报警了' },
  { value: 'PROCESSING', label: '处理中', hint: '正在排查或处理' },
  { value: 'CLOSED', label: '关闭', hint: '已处理完，可以归档' },
]
