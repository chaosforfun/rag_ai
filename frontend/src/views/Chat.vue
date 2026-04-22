<template>
  <div class="chat-container">
    <!-- 左侧会话列表 -->
    <el-aside width="280px" class="session-sidebar">
      <div class="session-header">
        <el-button type="primary" @click="handleNewSession">
          <el-icon><Plus /></el-icon>
          新建对话
        </el-button>
      </div>
      
      <el-scrollbar class="session-list">
        <div
          v-for="session in sessionList"
          :key="session.id"
          :class="['session-item', { active: session.id === currentSessionId }]"
          @click="handleSelectSession(session.id)"
        >
          <div class="session-info">
            <div class="session-title">{{ session.title }}</div>
            <div class="session-preview">{{ session.lastMessage }}</div>
          </div>
          <div class="session-meta">
            <span class="session-time">{{ formatTime(session.lastTime) }}</span>
            <el-button
              link
              type="danger"
              :icon="Delete"
              @click.stop="handleDeleteSession(session.id)"
            />
          </div>
        </div>
        
        <div v-if="sessionList.length === 0" class="empty-sessions">
          <el-empty description="暂无对话，开始新对话吧" />
        </div>
      </el-scrollbar>
    </el-aside>
    
    <!-- 右侧聊天区域 -->
    <el-main class="chat-main">
      <!-- 当没有选中会话时显示欢迎界面 -->
      <div v-if="!currentSessionId" class="welcome-screen">
        <el-icon :size="80" color="#409eff"><ChatDotRound /></el-icon>
        <h2>欢迎使用 RAG AI 智能问答</h2>
        <p>基于您上传的文档，我可以为您提供精准的答案</p>
        <el-button type="primary" size="large" @click="handleNewSession">
          开始对话
        </el-button>
      </div>
      
      <!-- 聊天界面 -->
      <div v-else class="chat-screen">
        <!-- 消息列表 -->
        <el-scrollbar ref="messageScrollRef" class="message-container">
          <div v-for="message in messageList" :key="message.id" class="message-item">
            <!-- 用户消息 -->
            <div v-if="message.role === MessageRole.USER" class="message-user">
              <div class="message-avatar">
                <el-avatar :size="36" icon="User" />
              </div>
              <div class="message-content">
                <div class="message-text">{{ message.content }}</div>
                <div class="message-time">{{ formatTime(message.timestamp) }}</div>
              </div>
            </div>
            
            <!-- 助手消息 -->
            <div v-else-if="message.role === MessageRole.ASSISTANT" class="message-assistant">
              <div class="message-avatar">
                <el-avatar :size="36" icon="Cpu" :style="{ background: '#409eff' }" />
              </div>
              <div class="message-content">
                <div class="message-text">
                  <span v-html="formatMarkdown(message.content)"></span>
                </div>
                
                <!-- 引用文档 -->
                <div v-if="message.references && message.references.length > 0" class="references-section">
                  <div class="references-title">引用文档：</div>
                  <div class="references-list">
                    <div
                      v-for="(ref, index) in message.references"
                      :key="ref.fileId"
                      class="reference-item"
                      @click="handleOpenReference(ref)"
                    >
                      <span class="reference-index">[{{ index + 1 }}]</span>
                      <span class="reference-name">{{ ref.fileName }}</span>
                      <el-icon class="reference-icon"><Link /></el-icon>
                    </div>
                  </div>
                </div>
                
                <div class="message-time">{{ formatTime(message.timestamp) }}</div>
              </div>
            </div>
          </div>
          
          <!-- 加载中状态 -->
          <div v-if="isSending" class="message-item message-assistant">
            <div class="message-avatar">
              <el-avatar :size="36" icon="Cpu" :style="{ background: '#409eff' }" />
            </div>
            <div class="message-content">
              <div class="message-text">
                <el-icon class="is-loading"><Loading /></el-icon>
                正在思考...
              </div>
            </div>
          </div>
        </el-scrollbar>
        
        <!-- 输入区域 -->
        <div class="input-container">
          <el-input
            v-model="inputMessage"
            type="textarea"
            :rows="3"
            placeholder="输入您的问题..."
            @keydown.enter.ctrl="handleSendMessage"
            :disabled="isSending"
          />
          <div class="input-actions">
            <span class="input-hint">按 Ctrl + Enter 发送</span>
            <el-button
              type="primary"
              :loading="isSending"
              @click="handleSendMessage"
            >
              发送
            </el-button>
          </div>
        </div>
      </div>
    </el-main>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ChatDotRound,
  Plus,
  Delete,
  User,
  Cpu,
  Loading,
  Link
} from '@element-plus/icons-vue'
import {
  sendMessage,
  getSessionHistory,
  getSessionList,
  deleteSession,
  createSession,
  MessageRole,
  ChatMessage,
  DocumentReference
} from '@/api/chat'

// 消息滚动容器引用
const messageScrollRef = ref()

// 会话相关
const sessionList = ref<{
  id: string
  title: string
  lastMessage: string
  lastTime: string
}[]>([])
const currentSessionId = ref<string>('')
const messageList = ref<ChatMessage[]>([])

// 输入相关
const inputMessage = ref('')
const isSending = ref(false)

// 暴露枚举供模板使用
const MessageRole = MessageRole

// 格式化时间
const formatTime = (time: string): string => {
  const date = new Date(time)
  const now = new Date()
  const diff = now.getTime() - date.getTime()
  
  // 如果是今天，只显示时间
  if (diff < 86400000 && date.getDate() === now.getDate()) {
    return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  }
  
  // 如果是昨天
  if (diff < 172800000) {
    return '昨天 ' + date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  }
  
  // 其他情况显示完整日期
  return date.toLocaleString('zh-CN', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  })
}

// 格式化Markdown（简单处理）
const formatMarkdown = (content: string): string => {
  // 简单的Markdown转换
  let html = content
    .replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>')
    .replace(/\*(.*?)\*/g, '<em>$1</em>')
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\n/g, '<br/>')
  
  return html
}

// 加载会话列表
const loadSessionList = async () => {
  try {
    sessionList.value = await getSessionList()
  } catch (error) {
    console.error('加载会话列表失败:', error)
  }
}

// 创建新会话
const handleNewSession = async () => {
  try {
    const result = await createSession()
    currentSessionId.value = result.id
    messageList.value = []
    loadSessionList()
  } catch (error) {
    console.error('创建会话失败:', error)
    ElMessage.error('创建会话失败')
  }
}

// 选择会话
const handleSelectSession = async (sessionId: string) => {
  currentSessionId.value = sessionId
  try {
    messageList.value = await getSessionHistory(sessionId)
    // 滚动到底部
    await nextTick()
    scrollToBottom()
  } catch (error) {
    console.error('加载会话历史失败:', error)
    ElMessage.error('加载会话历史失败')
  }
}

// 删除会话
const handleDeleteSession = (sessionId: string) => {
  ElMessageBox.confirm('确定要删除这个对话吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    try {
      await deleteSession(sessionId)
      if (currentSessionId.value === sessionId) {
        currentSessionId.value = ''
        messageList.value = []
      }
      loadSessionList()
      ElMessage.success('删除成功')
    } catch (error) {
      console.error('删除会话失败:', error)
    }
  }).catch(() => {})
}

// 发送消息
const handleSendMessage = async () => {
  if (!inputMessage.value.trim() || isSending.value) return
  if (!currentSessionId.value) {
    // 如果没有会话，先创建一个
    await handleNewSession()
    if (!currentSessionId.value) return
  }
  
  const userMessage = inputMessage.value.trim()
  inputMessage.value = ''
  isSending.value = true
  
  // 添加用户消息到列表
  const userChatMessage: ChatMessage = {
    id: Date.now().toString(),
    role: MessageRole.USER,
    content: userMessage,
    timestamp: new Date().toISOString()
  }
  messageList.value.push(userChatMessage)
  
  // 滚动到底部
  await nextTick()
  scrollToBottom()
  
  try {
    const result = await sendMessage({
      sessionId: currentSessionId.value,
      message: userMessage
    })
    
    messageList.value.push(result.message)
    
    // 滚动到底部
    await nextTick()
    scrollToBottom()
    
    // 刷新会话列表
    loadSessionList()
  } catch (error) {
    console.error('发送消息失败:', error)
    ElMessage.error('发送消息失败')
  } finally {
    isSending.value = false
  }
}

// 打开引用文档
const handleOpenReference = (ref: DocumentReference) => {
  if (ref.fileUrl) {
    window.open(ref.fileUrl, '_blank')
  } else {
    ElMessage.info('文档预览功能开发中')
  }
}

// 滚动到底部
const scrollToBottom = () => {
  if (messageScrollRef.value) {
    const scrollbar = messageScrollRef.value
    if (scrollbar.wrapRef) {
      scrollbar.wrapRef.scrollTop = scrollbar.wrapRef.scrollHeight
    }
  }
}

// 页面加载时获取会话列表
onMounted(() => {
  loadSessionList()
})
</script>

<style scoped>
.chat-container {
  display: flex;
  height: calc(100vh - 112px);
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
}

.session-sidebar {
  background: #fafafa;
  border-right: 1px solid #e4e7ed;
  display: flex;
  flex-direction: column;
}

.session-header {
  padding: 16px;
  border-bottom: 1px solid #e4e7ed;
}

.session-list {
  flex: 1;
}

.session-item {
  padding: 16px;
  cursor: pointer;
  border-bottom: 1px solid #f0f0f0;
  transition: background-color 0.2s;
}

.session-item:hover {
  background: #f5f7fa;
}

.session-item.active {
  background: #ecf5ff;
  border-right: 3px solid #409eff;
}

.session-info {
  margin-bottom: 8px;
}

.session-title {
  font-weight: 500;
  color: #303133;
  font-size: 14px;
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-preview {
  font-size: 12px;
  color: #909399;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.session-time {
  font-size: 12px;
  color: #c0c4cc;
}

.empty-sessions {
  padding: 40px 20px;
}

.chat-main {
  display: flex;
  flex-direction: column;
  padding: 0;
  margin: 0;
}

.welcome-screen {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px;
  text-align: center;
}

.welcome-screen h2 {
  margin: 24px 0 16px;
  color: #303133;
  font-size: 24px;
}

.welcome-screen p {
  color: #909399;
  margin-bottom: 24px;
}

.chat-screen {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.message-container {
  flex: 1;
  padding: 20px;
  overflow-y: auto;
}

.message-item {
  display: flex;
  margin-bottom: 24px;
}

.message-user {
  justify-content: flex-end;
}

.message-user .message-content {
  order: -1;
  margin-right: 12px;
  margin-left: 0;
}

.message-user .message-text {
  background: #409eff;
  color: #fff;
  border-radius: 12px 12px 4px 12px;
}

.message-assistant .message-text {
  background: #f5f7fa;
  color: #303133;
  border-radius: 12px 12px 12px 4px;
}

.message-content {
  max-width: 70%;
  margin-left: 12px;
}

.message-text {
  padding: 12px 16px;
  line-height: 1.6;
  word-break: break-word;
}

.message-text code {
  background: rgba(0, 0, 0, 0.1);
  padding: 2px 6px;
  border-radius: 4px;
  font-family: monospace;
}

.references-section {
  margin-top: 12px;
  padding: 12px;
  background: #fafafa;
  border-radius: 8px;
  border-left: 3px solid #409eff;
}

.references-title {
  font-size: 12px;
  color: #909399;
  margin-bottom: 8px;
}

.references-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.reference-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: #fff;
  border-radius: 4px;
  cursor: pointer;
  transition: background-color 0.2s;
}

.reference-item:hover {
  background: #ecf5ff;
}

.reference-index {
  color: #409eff;
  font-size: 12px;
  font-weight: 500;
}

.reference-name {
  flex: 1;
  font-size: 13px;
  color: #606266;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.reference-icon {
  color: #c0c4cc;
  font-size: 14px;
}

.message-time {
  font-size: 12px;
  color: #c0c4cc;
  margin-top: 6px;
}

.input-container {
  padding: 20px;
  border-top: 1px solid #e4e7ed;
  background: #fafafa;
}

.input-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 12px;
}

.input-hint {
  font-size: 12px;
  color: #909399;
}
</style>
