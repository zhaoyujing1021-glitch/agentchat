import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src'),
    },
  },
  server: {
    port: 5173,
    proxy: {
      // 联调本地 Spring Boot（默认端口 1236）
      // 注意：不要加 rewrite，后端 Controller 的 @RequestMapping 自带 /api 前缀
      '/api': {
        target: 'http://localhost:1236',
        changeOrigin: true,
        secure: false,
      },
      // 本地上传的静态资源（封面图等）由后端 /files/** 提供，也需要代理转发
      '/files': {
        target: 'http://localhost:1236',
        changeOrigin: true,
        secure: false,
      },
    },
  },
})
