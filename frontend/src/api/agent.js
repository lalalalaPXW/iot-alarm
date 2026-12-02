import http from './http'

/**
 * Agent 问答
 * 请求：{ message }        ← 后端 AgentController 只读 message
 * 返回：{ answer, sources: string[] }
 *   sources 每条形如 "queryAlarmStats {groupBy:sensor}"，就是它调过的工具
 */
export const sendChat = ({ message }) => http.post('/api/agent/chat', { message })
