import { http, qs } from '../api/http'
import type { AnyRecord, OrgRegion } from '../types/domain'

export const fetchOrgTree = () => http.get<OrgRegion[]>('/org/tree')
export const fetchSkus = (keyword = '') =>
  http.get<AnyRecord[]>('/skus' + qs({ keyword }))
