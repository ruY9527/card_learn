import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

export default defineConfig({
  plugins: [vue()],
  css: {
    preprocessorOptions: {
      scss: {
        api: 'modern-compiler'
      }
    }
  },
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src')
    }
  },
  server: {
    port: 3000,
    proxy: {
      // 所有后端接口统一走 /api 前缀；剥离前缀后转发，后端 Controller 路径不变。
      // 仅代理 /api，避免裸 /admin、/auth 与前端 SPA 路由冲突。
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, '')
      }
    }
  },
  build: {
    // v3.0 GA：按依赖与组件目录细分 vendor chunk，消除 >500kB 大包告警并提升缓存命中率
    rollupOptions: {
      output: {
        manualChunks(id: string) {
          if (!id.includes('node_modules')) return undefined
          const normalized = id.replace(/\\/g, '/')
          if (normalized.includes('/@element-plus/icons-vue/')) return 'element-plus-icons'
          if (normalized.includes('/element-plus/')) return 'element-plus'
          if (normalized.includes('/zrender/') || normalized.includes('/echarts/')) return 'echarts'
          if (normalized.includes('/katex/')) return 'katex'
          if (normalized.includes('/marked/') || normalized.includes('/dompurify/')) return 'marked'
          if (normalized.includes('/vue-router/') || normalized.includes('/pinia/') || normalized.includes('/@vue/')) return 'vue-core'
          return 'vendor'
        }
      }
    }
  }
})
