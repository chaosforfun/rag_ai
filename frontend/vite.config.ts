import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

// Vite配置文件
// 配置Vue插件、路径别名和开发服务器代理
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      // 配置路径别名，使用@符号指代src目录
      '@': resolve(__dirname, 'src')
    }
  },
  server: {
    port: 3000,
    // 开发服务器代理配置，将/api请求转发到后端
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
