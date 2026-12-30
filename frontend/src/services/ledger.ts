import { downloadFile, http, qs } from '../api/http'
import type { AnyRecord } from '../types/domain'

export const fetchLedger = (q: { skuId: string; date: string }) =>
  http.get<AnyRecord>('/ledger' + qs({ skuId: q.skuId, date: q.date }))

export const fetchLedgerTrend = (q: { skuId: string; storeId: string; days?: number }) =>
  http.get<{ date: string; price: number | null }[]>(
    '/ledger/trend' + qs({ skuId: q.skuId, storeId: q.storeId, days: q.days ?? 14 }))

export const exportLedgerCsv = (q: { skuId: string; date: string }) =>
  downloadFile('/export/ledger.csv' + qs({ skuId: q.skuId, date: q.date }), `价格台账-${q.date}.csv`)
