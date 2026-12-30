import { downloadFile, http, qs } from '../api/http'
import type { AnyRecord } from '../types/domain'

export interface WorkbenchQuery { date: string; regionId?: string; direction?: string }

export const fetchWorkbench = (q: WorkbenchQuery) =>
  http.get<AnyRecord>('/workbench' + qs({ date: q.date, regionId: q.regionId, direction: q.direction }))

export const generateTasks = (date: string) =>
  http.post<{ created: number; total: number }>('/tasks/generate', { date })

export const exportTasksCsv = (date: string) =>
  downloadFile('/export/tasks.csv' + qs({ date }), `报送任务-${date}.csv`)
