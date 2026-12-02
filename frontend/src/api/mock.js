/**
 * 开发用假数据（仅当 VITE_MOCK=1 时生效）
 * 字段与 iot-server 的实际返回保持一致：
 *   设备 deviceId / 报警 alarmLevel / 审计 sysName / Agent { answer, sources }
 */

const pad = (v) => String(v).padStart(2, '0')

function lastMinutes(n) {
  const out = []
  const now = new Date()
  for (let i = n - 1; i >= 0; i--) {
    const d = new Date(now.getTime() - i * 60000)
    const base = i < 16 ? 6 + (15 - i) * 0.9 : 1.2
    const temp = Math.max(0, Math.round(base + Math.sin(i / 3) * 1.6))
    const hum = Math.max(0, Math.round(1 + Math.cos(i / 4) * 1.1))
    out.push({
      minute: `${pad(d.getHours())}:${pad(d.getMinutes())}`,
      tempCnt: temp,
      humCnt: hum,
      totalCnt: temp + hum,
    })
  }
  return out
}

const deviceRows = [
  ['sensor_001', 26.2, 48.9, 'RUNNING', '一号机房 A 柜'],
  ['sensor_002', 23.5, 51.7, 'RUNNING', '一号机房 B 柜'],
  ['sensor_003', 31.2, 58.0, 'RUNNING', '二号机房 南墙'],
  ['sensor_004', 25.1, 44.4, 'RUNNING', '二号机房 北墙'],
  ['sensor_005', 24.8, 59.3, 'RUNNING', '二号机房 通道'],
  ['sensor_006', 25.3, 45.2, 'RUNNING', '三号机房 A 柜'],
  ['sensor_007', 42.3, 78.6, 'REPAIRING', '电池间 北墙'],
  ['sensor_008', 26.0, 56.0, 'RUNNING', '电池间 南墙'],
  ['sensor_009', 25.7, 52.3, 'RUNNING', '配电间 东侧'],
  ['sensor_010', 27.3, 58.4, 'DISABLED', '配电间 西侧'],
]

const alarmRows = [
  ['16:19:41', 'sensor_007', 'TEMP', 42.3, 'CRITICAL', 'ACKED'],
  ['16:19:41', 'sensor_007', 'HUM', 78.6, 'CRITICAL', 'ACKED'],
  ['16:20:14', 'sensor_003', 'TEMP', 31.2, 'WARNING', 'PROCESSING'],
]

export const mock = {
  '/api/overview': {
    date: '2026-11-17',
    alarmCount: 3796,
    tempCount: 1992,
    humCount: 1804,
    criticalCount: 649,
    messageCount: 90432,
    alarmMessageCount: 3796,
    alarmRate: 4.19,
    alarmingSensors: 2,
    repairingSensors: 1,
    activeSensors: 9,
  },
  '/api/device/list': deviceRows.map(([deviceId, t, h, status, loc], i) => ({
    deviceId,
    name: `温湿度传感器 ${pad(i + 1)}`,
    location: loc,
    status,
    statusReason: status === 'REPAIRING' ? '温度持续超过 40℃' : null,
    statusChangedAt: '2026-11-17 16:20:00',
    temperature: t,
    humidity: h,
    lastEventTime: t > 30 || h > 60 ? '2026-11-17 16:19:41' : '2026-11-17 16:20:11',
    alarming: (t > 30 || h > 60) && status === 'RUNNING',
  })),
  '/api/stats/minute': lastMinutes(60),
  '/api/stats/sensor': deviceRows.map(([deviceId], i) => ({
    deviceId,
    name: `温湿度传感器 ${pad(i + 1)}`,
    tempCnt: [412, 286, 862, 198, 486, 164, 812, 210, 337, 286][i],
    humCnt: [64, 40, 120, 28, 68, 22, 436, 30, 47, 40][i],
    totalCnt: [476, 326, 982, 226, 554, 186, 1248, 240, 384, 326][i],
  })),
  '/api/alarms': {
    list: alarmRows.map(([t, dev, type, val, lv, ack], i) => ({
      id: 100 + i,
      deviceId: dev,
      alarmType: type,
      metricValue: val,
      threshold: type === 'TEMP' ? 30 : 60,
      eventTime: `2026-11-17 ${t}`,
      alarmLevel: lv,
      ackStatus: ack,
      ackBy: ack === 'NONE' ? null : 'admin',
      ackNote: null,
      ackAt: null,
    })),
    total: 3796,
    page: 1,
    size: 20,
  },
  '/api/audit': {
    list: [
      ['16:20:00', 'admin', 'SENSOR_STATUS_CHANGE', 'RUNNING', 'REPAIRING', '温度持续超过 40℃'],
      ['16:19:00', 'viewer', 'ALARM_ACK', 'NONE', 'ACKED', '已联系运维'],
      ['16:15:00', 'admin', 'ALARM_ACK', 'NONE', 'PROCESSING', '现场排查中'],
      ['15:48:00', 'admin', 'SENSOR_STATUS_CHANGE', 'PENDING_REPAIR', 'RUNNING', '已更换探头'],
    ].map(([t, u, act, from, to, r], i) => ({
      id: 500 + i,
      userId: 1,
      sysName: u,
      action: act,
      targetType: 'SENSOR',
      targetId: 'sensor_007',
      fromValue: from,
      toValue: to,
      reason: r,
      ip: '127.0.0.1',
      createdAt: `2026-11-17 ${t}`,
    })),
    total: 23,
    page: 1,
    size: 20,
  },
  '/api/alarms/ack': null,
  '/api/auth/me': { id: 1, username: 'admin', role: 'ADMIN' },
  '/api/auth/login': { id: 1, username: 'admin', role: 'ADMIN' },
  '/api/auth/logout': null,
  '/api/reports': {
    list: [
      {
        id: 1,
        reportDate: '2026-11-17',
        type: 'DAILY',
        title: '2026-11-17 告警日报',
        generator: 'TEMPLATE',
        createdByName: 'admin',
        createdAt: '2026-11-17 20:16:03',
      },
    ],
    total: 1,
    page: 1,
    size: 10,
  },
  '/api/agent/chat': {
    answer:
      'sensor_007 今天报警 1,248 次，是第二名 sensor_003 的 1.3 倍，且从 10:26 起持续处于严重状态。\n\n温度峰值 42.3℃、湿度 78.6%，同区域的 sensor_008 读数正常（26.0℃ / 56.0%），可排除房间整体散热问题，更像是该探头的散热或安装位置问题。\n\n建议：先现场复测，再决定是否更换探头。',
    sources: [
      'queryAlarmStats {groupBy:sensor, date:2026-11-17}',
      'listSensors {}',
    ],
  },
}

/** 供 http.js 的 mock 适配器使用 */
export function matchMock(url) {
  const path = url.split('?')[0]
  if (Object.prototype.hasOwnProperty.call(mock, path)) {
    return mock[path]
  }
  // 报告详情：/api/reports/{id}
  const m = path.match(/^\/api\/reports\/(\d+)$/)
  if (m) {
    return reportDetail(Number(m[1]))
  }
  // 设备状态变更：/api/device/{deviceId}/status
  if (/^\/api\/device\/[^/]+\/status$/.test(path)) {
    return null
  }
  return undefined
}

function reportDetail(id) {
  return {
    id,
    reportDate: '2026-11-17',
    type: 'DAILY',
    title: '2026-11-17 告警日报',
    generator: 'TEMPLATE',
    createdByName: 'admin',
    createdAt: '2026-11-17 20:16:03',
    summary: {
      alarmCount: 3796,
      criticalCount: 649,
      alarmingSensors: 2,
      repairingSensors: 1,
      activeSensors: 9,
      messageCount: 90432,
      alarmRate: 4.19,
    },
    narrative:
      '2026-11-17 共产生报警 3,796 次，其中严重报警 649 次，当日报文 90,432 条，报警率 4.19%。报警最集中的设备是 sensor_007（1,248 次）。当天出现 649 条严重报警，建议优先复查。当前有 1 台设备处于维修流程中。',
    sections: [
      {
        key: 'top',
        title: '报警最多的设备',
        data: [
          { deviceId: 'sensor_007', name: '温湿度传感器 07', totalCnt: 1248 },
          { deviceId: 'sensor_003', name: '温湿度传感器 03', totalCnt: 982 },
          { deviceId: 'sensor_005', name: '温湿度传感器 05', totalCnt: 554 },
          { deviceId: 'sensor_001', name: '温湿度传感器 01', totalCnt: 476 },
        ],
      },
      {
        key: 'critical',
        title: '严重报警',
        data: [
          { deviceId: 'sensor_007', alarmType: 'TEMP', metricValue: 42.3, eventTime: '2026-11-17 16:19:41' },
          { deviceId: 'sensor_007', alarmType: 'HUM', metricValue: 78.6, eventTime: '2026-11-17 16:19:41' },
        ],
      },
      {
        key: 'repair',
        title: '维修与处置',
        data: [
          { deviceId: 'sensor_007', location: '电池间 北墙', status: 'REPAIRING', reason: '温度持续超过 40℃' },
        ],
      },
      {
        key: 'trend',
        title: '近 60 分钟趋势',
        data: lastMinutes(60),
      },
    ],
  }
}
