import { ApiError } from '../api/http'

export { ApiError }

/** 页面统一取错误文案：接口错误用服务端 message，其余用页面兜底文案。 */
export const errorMessage = (e: unknown, fallback: string) =>
  e instanceof ApiError ? e.message : fallback

export const errorStatus = (e: unknown) => (e instanceof ApiError ? e.status : 0)
