import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import router, { setMenuLoaded } from '@/router'
import envConfig from '@/config'

const request = axios.create({
  baseURL: envConfig.baseURL,
  timeout: 10000
})

// 401 防并发弹窗锁：同一时刻多个请求过期只弹一次、只跳一次登录
let isHandling401 = false

// 请求拦截器
request.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers.Authorization = `Bearer ${userStore.token}`
    }
    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

// 响应拦截器
request.interceptors.response.use(
  (response) => {
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    if (res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (error) => {
    if (error.response?.status === 401) {
      if (!isHandling401) {
        isHandling401 = true
        const userStore = useUserStore()
        // 移除动态路由，避免残留路由在下次登录后错乱
        for (const name of userStore.dynamicRouteNames) {
          try {
            router.removeRoute(name)
          } catch {
            // 路由可能已移除
          }
        }
        userStore.logout()
        setMenuLoaded(false)
        ElMessage.error('登录已过期，请重新登录')
        router.push('/login').finally(() => {
          isHandling401 = false
        })
      }
    } else {
      ElMessage.error(error.message || '网络错误')
    }
    return Promise.reject(error)
  }
)

export default request
