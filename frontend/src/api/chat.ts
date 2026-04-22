import { http } from './index'

// 聊天相关API
// 定义问答模块的所有接口

// 消息角色枚举
export enum MessageRole {
  USER = 'user',
  ASSISTANT = 'assistant',
  SYSTEM = 'system'
}

// 聊天消息接口
export interface ChatMessage {
  id: string
  role: MessageRole
  content: string
  timestamp: string
  // 引用的文档信息
  references?: DocumentReference[]
}

// 文档引用接口
// 用于显示回答引用的原文件信息
export interface DocumentReference {
  fileId: number
  fileName: string
  filePath: string
  fileUrl: string
  pageNumber?: number
  snippet: string
  score: number
}

// 发送消息
// 支持多轮对话，需要传入会话ID
export const sendMessage = (params: {
  sessionId?: string
  message: string
}): Promise<{
  sessionId: string
  message: ChatMessage
}> => {
  return http.post('/chat/send', params)
}

// 获取会话历史
export const getSessionHistory = (sessionId: string): Promise<ChatMessage[]> => {
  return http.get(`/chat/session/${sessionId}`)
}

// 获取所有会话列表
export const getSessionList = (): Promise<{
  id: string
  title: string
  lastMessage: string
  lastTime: string
}[]> => {
  return http.get('/chat/sessions')
}

// 删除会话
export const deleteSession = (sessionId: string): Promise<void> => {
  return http.delete(`/chat/session/${sessionId}`)
}

// 创建新会话
export const createSession = (): Promise<{
  id: string
  title: string
}> => {
  return http.post('/chat/session')
}
