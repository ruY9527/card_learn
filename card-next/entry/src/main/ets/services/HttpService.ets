import http from '@ohos.net.http'
import { preferences } from '@kit.ArkData'
import { BuildProfile } from '@kit.BuildProfile'

// 环境配置
// Debug 模式 (DevEco Studio 运行) → 本地后端
// Release 模式 (打包 HAP/App) → 生产域名
// 自动根据 BuildProfile.isDebugMode() 切换，无需手动修改
export class EnvConfig {
  private static readonly DEBUG_BASE_URL: string = 'http://10.0.2.2:8080'
  private static readonly RELEASE_BASE_URL: string = 'http://learn.thisforyou.cn:180/api'

  static getBaseUrl(): string {
    return BuildProfile.isDebugMode() ? EnvConfig.DEBUG_BASE_URL : EnvConfig.RELEASE_BASE_URL
  }

  static getApiUrl(path: string): string {
    const baseUrl = EnvConfig.getBaseUrl()
    if (path.startsWith('/')) {
      return baseUrl + path
    }
    return baseUrl + '/' + path
  }
}

// HTTP 响应
export class HttpResponse<T> {
  code: number = 0
  message: string = ''
  data: T | null = null
  success: boolean = false
}

// HTTP 服务类
export class HttpService {
  private static token: string = ''

  static async setToken(token: string): Promise<void> {
    HttpService.token = token
    try {
      const context = getContext(this)
      const store = await preferences.getPreferences(context, 'app_settings')
      await store.put('token', token)
      await store.flush()
    } catch (e) {
      console.error('Save token failed:', e)
    }
  }

  static async getToken(): Promise<string> {
    if (HttpService.token) {
      return HttpService.token
    }
    try {
      const context = getContext(this)
      const store = await preferences.getPreferences(context, 'app_settings')
      const val = await store.get('token', '')
      HttpService.token = val as string
      return HttpService.token
    } catch (e) {
      console.error('Get token failed:', e)
      return ''
    }
  }

  static async clearToken(): Promise<void> {
    HttpService.token = ''
    try {
      const context = getContext(this)
      const store = await preferences.getPreferences(context, 'app_settings')
      await store.delete('token')
      await store.flush()
    } catch (e) {
      console.error('Clear token failed:', e)
    }
  }

  /**
   * GET 请求
   */
  static async get<T>(path: string, params?: Record<string, string | number>): Promise<HttpResponse<T>> {
    const url = EnvConfig.getApiUrl(path)
    let fullUrl = url

    if (params) {
      const queryParts: string[] = []
      const keys = Object.keys(params)
      for (let i = 0; i < keys.length; i++) {
        const key = keys[i]
        const value = params[key]
        if (value !== undefined && value !== null && value !== '') {
          queryParts.push(`${key}=${encodeURIComponent(String(value))}`)
        }
      }
      if (queryParts.length > 0) {
        fullUrl += '?' + queryParts.join('&')
      }
    }

    const httpRequest = http.createHttp()
    const token = await HttpService.getToken()

    try {
      const response = await httpRequest.request(fullUrl, {
        method: http.RequestMethod.GET,
        header: {
          'Content-Type': 'application/json',
          'Authorization': token ? `Bearer ${token}` : ''
        },
        readTimeout: 30000,
        connectTimeout: 10000
      })

      if (response.responseCode === 200) {
        const result = JSON.parse(response.result as string) as HttpResponse<T>
        return result
      } else {
        return {
          code: response.responseCode,
          message: `HTTP Error: ${response.responseCode}`,
          data: null,
          success: false
        }
      }
    } catch (e) {
      console.error('GET request failed:', url, e)
      return {
        code: -1,
        message: (e as Error).message || 'Network error',
        data: null,
        success: false
      }
    } finally {
      httpRequest.destroy()
    }
  }

  /**
   * POST 请求
   */
  static async post<T>(path: string, body?: object): Promise<HttpResponse<T>> {
    const url = EnvConfig.getApiUrl(path)
    const httpRequest = http.createHttp()
    const token = await HttpService.getToken()

    try {
      const response = await httpRequest.request(url, {
        method: http.RequestMethod.POST,
        header: {
          'Content-Type': 'application/json',
          'Authorization': token ? `Bearer ${token}` : ''
        },
        extraData: body ? JSON.stringify(body) : undefined,
        readTimeout: 30000,
        connectTimeout: 10000
      })

      if (response.responseCode === 200) {
        const result = JSON.parse(response.result as string) as HttpResponse<T>
        return result
      } else {
        return {
          code: response.responseCode,
          message: `HTTP Error: ${response.responseCode}`,
          data: null,
          success: false
        }
      }
    } catch (e) {
      console.error('POST request failed:', url, e)
      return {
        code: -1,
        message: (e as Error).message || 'Network error',
        data: null,
        success: false
      }
    } finally {
      httpRequest.destroy()
    }
  }

  /**
   * PUT 请求
   */
  static async put<T>(path: string, body?: object): Promise<HttpResponse<T>> {
    const url = EnvConfig.getApiUrl(path)
    const httpRequest = http.createHttp()
    const token = await HttpService.getToken()

    try {
      const response = await httpRequest.request(url, {
        method: http.RequestMethod.PUT,
        header: {
          'Content-Type': 'application/json',
          'Authorization': token ? `Bearer ${token}` : ''
        },
        extraData: body ? JSON.stringify(body) : undefined,
        readTimeout: 30000,
        connectTimeout: 10000
      })

      if (response.responseCode === 200) {
        const result = JSON.parse(response.result as string) as HttpResponse<T>
        return result
      } else {
        return {
          code: response.responseCode,
          message: `HTTP Error: ${response.responseCode}`,
          data: null,
          success: false
        }
      }
    } catch (e) {
      console.error('PUT request failed:', url, e)
      return {
        code: -1,
        message: (e as Error).message || 'Network error',
        data: null,
        success: false
      }
    } finally {
      httpRequest.destroy()
    }
  }

  /**
   * DELETE 请求
   */
  static async delete<T>(path: string): Promise<HttpResponse<T>> {
    const url = EnvConfig.getApiUrl(path)
    const httpRequest = http.createHttp()
    const token = await HttpService.getToken()

    try {
      const response = await httpRequest.request(url, {
        method: http.RequestMethod.DELETE,
        header: {
          'Content-Type': 'application/json',
          'Authorization': token ? `Bearer ${token}` : ''
        },
        readTimeout: 30000,
        connectTimeout: 10000
      })

      if (response.responseCode === 200) {
        const result = JSON.parse(response.result as string) as HttpResponse<T>
        return result
      } else {
        return {
          code: response.responseCode,
          message: `HTTP Error: ${response.responseCode}`,
          data: null,
          success: false
        }
      }
    } catch (e) {
      console.error('DELETE request failed:', url, e)
      return {
        code: -1,
        message: (e as Error).message || 'Network error',
        data: null,
        success: false
      }
    } finally {
      httpRequest.destroy()
    }
  }
}
