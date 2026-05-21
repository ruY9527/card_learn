import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src')
    }
  },
  server: {
    port: 3000,
    proxy: {
      '/miniprogram': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/learning': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/dashboard': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/incentive': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/auth': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/captcha': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/major': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/subject': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/card': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/tag': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/feedback': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/system': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/admin': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/ai': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})