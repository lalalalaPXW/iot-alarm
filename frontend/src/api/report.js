import http from './http'

/** 报告列表（分页） */
export const listReports = (page = 1, size = 10) =>
  http.get('/api/reports', { params: { page, size } })

/** 报告详情 */
export const getReport = (id) => http.get(`/api/reports/${id}`)

/** 生成报告（ADMIN）；date 省略＝今天 */
export const generateReport = (params = {}) => http.post('/api/reports/generate', null, { params })
