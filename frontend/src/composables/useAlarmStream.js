import { onBeforeUnmount } from 'vue'

/**
 * SSE 实时流（阶段 3）
 *
 * 后端：GET /api/sse/stream
 *   alarm     一条或多条报警（后端实际推的是 List<Alarm>）
 *   status    传感器状态变更（后端暂未推，先留着）
 *   snapshot  连接时的全量快照（后端暂未推，收到才处理）
 *   heartbeat 保活（后端暂未推）
 *
 * 连不上时（后端没起 / 代理不认 SSE）自动降级为轮询。
 */
export function useAlarmStream({ onSnapshot, onAlarm, onStatus, onFallback } = {}) {
  let es = null
  let errorCount = 0
  let closed = false
  let pollTimer = null

  function startPolling() {
    if (pollTimer || !onFallback) return
    onFallback(true)
    pollTimer = setInterval(() => onFallback(false), 10000)
  }

  function stopPolling() {
    if (pollTimer) {
      clearInterval(pollTimer)
      pollTimer = null
    }
  }

  function connect() {
    if (closed) return
    if (typeof EventSource === 'undefined') {
      startPolling()
      return
    }

    es = new EventSource('/api/sse/stream', { withCredentials: true })

    es.addEventListener('snapshot', (e) => {
      errorCount = 0
      stopPolling()
      try {
        onSnapshot?.(JSON.parse(e.data))
      } catch {
        /* 忽略坏包 */
      }
    })

    // 后端推的是数组，这里统一拆成单条交给页面
    es.addEventListener('alarm', (e) => {
      try {
        const payload = JSON.parse(e.data)
        const list = Array.isArray(payload) ? payload : [payload]
        list.forEach((a) => a && onAlarm?.(a))
      } catch {
        /* 忽略坏包 */
      }
    })

    es.addEventListener('status', (e) => {
      try {
        onStatus?.(JSON.parse(e.data))
      } catch {
        /* 忽略坏包 */
      }
    })

    es.addEventListener('heartbeat', () => {
      errorCount = 0
    })

    es.onerror = () => {
      errorCount += 1
      if (errorCount >= 3) {
        es?.close()
        es = null
        startPolling()
      }
    }
  }

  function close() {
    closed = true
    stopPolling()
    es?.close()
    es = null
  }

  connect()
  onBeforeUnmount(close)

  return { close }
}
