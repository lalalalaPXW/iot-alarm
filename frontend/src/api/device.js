import http from './http'

/** 设备清单 + 最新读数 */
export const listDevices = () => http.get('/api/device/list')

/** 变更设备状态（ADMIN）：{ status, reason } */
export const changeDeviceStatus = (deviceId, payload) =>
  http.post(`/api/device/${deviceId}/status`, payload)

/** 合法流转表（与后端 DeviceService.canTransit 保持一致） */
export const TRANSITIONS = {
  RUNNING: ['PENDING_REPAIR', 'DISABLED'],
  PENDING_REPAIR: ['REPAIRING', 'RUNNING', 'DISABLED'],
  REPAIRING: ['REPAIRED', 'DISABLED'],
  REPAIRED: ['RUNNING', 'DISABLED'],
  DISABLED: ['RUNNING'],
}

export const STATUS_CN = {
  RUNNING: '运行',
  PENDING_REPAIR: '待维修',
  REPAIRING: '维修中',
  REPAIRED: '已修复',
  DISABLED: '停用',
}
