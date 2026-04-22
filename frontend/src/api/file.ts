import { http } from './index'

// 文件相关API
// 定义文件管理模块的所有接口

// 文件类型枚举
export enum FileType {
  MARKDOWN = 'markdown',
  OFFICE = 'office',
  IMAGE = 'image',
  URL = 'url'
}

// 文件信息接口
export interface FileInfo {
  id: number
  name: string
  type: FileType
  size: number
  uploadTime: string
  status: 'processing' | 'completed' | 'failed'
  url?: string
  filePath?: string
}

// 上传文件
// 支持markdown、office、图片文件上传
export const uploadFile = (file: File, type: FileType): Promise<FileInfo> => {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('type', type)
  
  return http.post('/files/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

// 上传网络链接
// 支持从URL提取内容
export const uploadUrl = (url: string): Promise<FileInfo> => {
  return http.post('/files/url', { url })
}

// 获取文件列表
export const getFileList = (params?: {
  page?: number
  size?: number
  type?: FileType
}): Promise<{
  list: FileInfo[]
  total: number
  page: number
  size: number
}> => {
  return http.get('/files', { params })
}

// 删除文件
export const deleteFile = (id: number): Promise<void> => {
  return http.delete(`/files/${id}`)
}

// 重新处理文件
// 当文件处理失败时可以重新处理
export const reprocessFile = (id: number): Promise<FileInfo> => {
  return http.post(`/files/${id}/reprocess`)
}
