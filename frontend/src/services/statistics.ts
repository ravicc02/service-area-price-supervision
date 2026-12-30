import { downloadFile, http, qs } from '../api/http'
import type { AnyRecord } from '../types/domain'

export const fetchStatistics = (q: { from: string; to: string }) =>
  http.get<AnyRecord>('/statistics' + qs({ from: q.from, to: q.to }))

export const exportStatisticsCsv = (q: { from: string; to: string }) =>
  downloadFile('/export/statistics.csv' + qs({ from: q.from, to: q.to }),
    `报表统计-${q.from}_${q.to}.csv`)
