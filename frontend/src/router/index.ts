import { createRouter, createWebHistory, RouteRecordRaw } from 'vue-router'
import FileManager from '@/views/FileManager.vue'
import Chat from '@/views/Chat.vue'

// 路由配置
// 使用history模式，因为hash模式在生产环境中会导致URL不美观
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: '/files'
  },
  {
    path: '/files',
    name: 'FileManager',
    component: FileManager,
    meta: {
      title: '文件管理'
    }
  },
  {
    path: '/chat',
    name: 'Chat',
    component: Chat,
    meta: {
      title: '智能问答'
    }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫 - 设置页面标题
router.beforeEach((to, _from, next) => {
  if (to.meta.title) {
    document.title = `${to.meta.title} - RAG AI`
  }
  next()
})

export default router
