import { http, qs } from '../api/http'
import { requestId } from '../utils/id'
import type { AnyRecord, PageResult } from '../types/domain'

export interface TicketQuery {
  status?: string
  ruleType?: string
  overdue?: boolean | ''
  page: number
  size: number
}

export const fetchTickets = (q: TicketQuery) =>
  http.get<PageResult<AnyRecord>>('/tickets' + qs({
    status: q.status, ruleType: q.ruleType, overdue: q.overdue, page: q.page, size: q.size,
  }))

export const fetchTicket = (id: string | number) => http.get<AnyRecord>(`/tickets/${id}`)

export const submitTicketAction = (id: number, payload: AnyRecord) =>
  http.post<AnyRecord>(`/tickets/${id}/actions`, { requestId: requestId(), ...payload })
