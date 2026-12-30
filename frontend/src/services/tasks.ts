import { http, qs } from '../api/http'
import { requestId } from '../utils/id'
import type { AnyRecord, PageResult } from '../types/domain'

export interface TaskQuery {
  date: string
  status?: string
  keyword?: string
  page: number
  size: number
}

export const fetchTasks = (q: TaskQuery) =>
  http.get<PageResult<AnyRecord>>('/tasks' + qs({
    date: q.date, status: q.status, keyword: q.keyword, page: q.page, size: q.size,
  }))

export const fetchTask = (id: number) => http.get<AnyRecord>(`/tasks/${id}`)

/** 报送/更正提交：requestId 在此生成，重复提交由服务端返回原结果。 */
export const submitReport = (payload: AnyRecord) =>
  http.post<AnyRecord>('/reports', { requestId: requestId(), ...payload })

export const submitFeedback = (taskId: number, payload: { actualSpec: string; note: string }) =>
  http.post(`/tasks/${taskId}/feedback`, payload)
