// 环境配置
type EnvConfig = {
  baseURL: string
}

type Config = {
  development: EnvConfig
  production: EnvConfig
}

// 所有后端接口统一走 /api 前缀，与前端 SPA 路由（/admin/*、/auth/activate）彻底隔离。
// Vite/Nginx 代理时剥离该前缀再转发到后端，后端 Controller 路径保持不变。
const config: Config = {
  development: {
    baseURL: '/api'
  },
  production: {
    baseURL: '/api'
  }
}

const mode = import.meta.env.MODE as keyof Config
export default config[mode] || config.development