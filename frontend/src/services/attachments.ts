import { fetchBlob, upload } from '../api/http'
import type { AttachmentResult } from '../types/domain'

export const uploadAttachment = (file: File) =>
  upload<AttachmentResult>('/attachments', file)

/** 附件需带鉴权头，取 blob 转 objectURL 展示；调用方负责 revoke。 */
export async function attachmentObjectUrl(id: number): Promise<string> {
  return URL.createObjectURL(await fetchBlob(`/attachments/${id}`))
}
