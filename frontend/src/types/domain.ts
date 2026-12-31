// 领域类型：与docs/docs/CONTRACT.md 的用户/组织/分页结构对应。
export type Role = 'ADMIN' | 'REGULATOR' | 'STORE' | 'INSPECTOR'

export interface User {
  id: number
  username: string
  displayName: string
  role: Role
  regionId?: number | null
  regionName?: string | null
  storeId?: number | null
  storeName?: string | null
  storeIds?: number[]
  mustChangePassword?: boolean
}

export interface Notice {
  id: number
  title: string
  content?: string
  ticketId?: number | null
  read: boolean
  createdAt: string
}

export interface PageResult<T> {
  items: T[]
  total: number
}

export interface OrgStore {
  id: number
  code: string
  name: string
  direction: string
  directionLabel?: string
  manager?: string
  status?: string
  [key: string]: unknown
}

export interface OrgArea {
  id: number
  name: string
  stores: OrgStore[]
}

export interface OrgRegion {
  id: number
  name: string
  areas: OrgArea[]
}

export interface LoginResult {
  token: string
  user: User
}

export interface AttachmentResult {
  id: number
  fileName: string
  fileType?: string
  fileSize?: number
}

/** 接口返回的业务行（任务/工单/规则等）字段随页面取用，统一以记录类型传递。 */
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export type AnyRecord = Record<string, any>
