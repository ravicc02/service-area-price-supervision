import { http, qs } from '../api/http'
import type { AnyRecord } from '../types/domain'

// 参考价
export const fetchRules = (q: { regionId?: string; skuId?: string }) =>
  http.get<AnyRecord[]>('/rules' + qs({ regionId: q.regionId, skuId: q.skuId }))
export const createRule = (payload: AnyRecord) => http.post('/rules', payload)

// 商品档案
export const saveSku = (body: AnyRecord) =>
  body.id ? http.put(`/skus/${body.id}`, body) : http.post('/skus', body)

// 监管清单
export const fetchSupervisionList = (storeId?: string) =>
  http.get<AnyRecord[]>('/supervision-list' + qs({ storeId }))
export const createSupervisionItem = (payload: AnyRecord) =>
  http.post('/supervision-list', payload)
export const stopSupervisionItem = (id: number, stopDate: string) =>
  http.post(`/supervision-list/${id}/stop`, { stopDate })

// 组织与账号
export const fetchUsers = () => http.get<AnyRecord[]>('/users')
export const createRegion = (name: string) => http.post('/org/regions', { name })
export const createArea = (payload: AnyRecord) => http.post('/org/areas', payload)
export const createStore = (payload: AnyRecord) => http.post('/org/stores', payload)
export const disableStore = (id: number) => http.post(`/org/stores/${id}/disable`)
export const createUser = (payload: AnyRecord) => http.post('/users', payload)
export const setUserEnabled = (id: number, enabled: boolean) =>
  http.post(`/users/${id}/${enabled ? 'enable' : 'disable'}`)

// 档案问题反馈
export const fetchFeedbacks = () => http.get<AnyRecord[]>('/feedbacks')
