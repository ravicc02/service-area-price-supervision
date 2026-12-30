import { http, qs } from '../api/http'
import { requestId } from '../utils/id'
import type { AnyRecord, PageResult } from '../types/domain'

export const fetchInspections = (q: { storeId?: string; page: number; size: number }) =>
  http.get<PageResult<AnyRecord>>('/inspections' + qs({ storeId: q.storeId, page: q.page, size: q.size }))

export const createInspection = (payload: AnyRecord) =>
  http.post<AnyRecord>('/inspections', { requestId: requestId(), ...payload })

export const supplementInspection = (id: number, payload: AnyRecord) =>
  http.post<AnyRecord>(`/inspections/${id}/supplement`, payload)
