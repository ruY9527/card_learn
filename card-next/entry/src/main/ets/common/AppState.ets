import { preferences } from '@kit.ArkData'
import { UserInfo, StudyStats, SprintConfig, Major } from '../models/Models'
import { HttpService } from '../services/HttpService'
import { AuthApiService, CardApiService, LearningApiService } from '../services/ApiService'

// 全局应用状态
export class AppState {
  private static instance: AppState | null = null

  // 用户信息
  userInfo: UserInfo | null = null
  isLoggedIn: boolean = false

  // 学习统计
  studyStats: StudyStats | null = null

  // 冲刺配置
  sprintConfig: SprintConfig | null = null

  // 专业列表
  majors: Major[] = []
  selectedMajorId: number = 0

  // 加载状态
  isLoading: boolean = false
  errorMessage: string = ''

  private constructor() {}

  static getInstance(): AppState {
    if (!AppState.instance) {
      AppState.instance = new AppState()
    }
    return AppState.instance
  }

  // 初始化：检查登录状态
  async init(): Promise<void> {
    const token = await HttpService.getToken()
    if (token) {
      this.isLoggedIn = true
      await this.loadUserInfo()
    }
    await this.loadMajors()
    await this.loadSelectedMajor()
  }

  // 加载用户信息
  async loadUserInfo(): Promise<void> {
    try {
      const stats = await CardApiService.getStudyStats()
      if (stats) {
        this.studyStats = stats
      }
    } catch (e) {
      console.error('Load user info failed:', e)
    }
  }

  // 加载专业列表
  async loadMajors(): Promise<void> {
    try {
      this.majors = await CardApiService.getMajors()
      if (this.majors.length > 0 && this.selectedMajorId === 0) {
        this.selectedMajorId = this.majors[0].id
      }
    } catch (e) {
      console.error('Load majors failed:', e)
    }
  }

  // 加载保存的专业选择
  async loadSelectedMajor(): Promise<void> {
    try {
      const context = getContext(this)
      const store = await preferences.getPreferences(context, 'app_settings')
      const val = await store.get('selectedMajorId', 0)
      if (val) {
        this.selectedMajorId = val as number
      }
    } catch (e) {
      console.error('Load selected major failed:', e)
    }
  }

  // 保存专业选择
  async saveSelectedMajor(majorId: number): Promise<void> {
    this.selectedMajorId = majorId
    try {
      const context = getContext(this)
      const store = await preferences.getPreferences(context, 'app_settings')
      await store.put('selectedMajorId', majorId)
      await store.flush()
    } catch (e) {
      console.error('Save selected major failed:', e)
    }
  }

  // 登录
  async login(username: string, password: string, captchaId: string, captchaCode: string): Promise<boolean> {
    this.isLoading = true
    this.errorMessage = ''
    try {
      const result = await AuthApiService.login(username, password, captchaId, captchaCode)
      if (result) {
        this.isLoggedIn = true
        this.userInfo = result.userInfo
        await this.loadUserInfo()
        this.isLoading = false
        return true
      }
      this.errorMessage = '登录失败'
      this.isLoading = false
      return false
    } catch (e) {
      this.errorMessage = (e as Error).message || '登录失败'
      this.isLoading = false
      return false
    }
  }

  // 退出登录
  async logout(): Promise<void> {
    await AuthApiService.logout()
    this.isLoggedIn = false
    this.userInfo = null
    this.studyStats = null
  }

  // 刷新学习统计
  async refreshStats(): Promise<void> {
    try {
      this.studyStats = await CardApiService.getStudyStats()
    } catch (e) {
      console.error('Refresh stats failed:', e)
    }
  }

  // 获取冲刺配置
  async loadSprintConfig(): Promise<void> {
    try {
      this.sprintConfig = await CardApiService.getSprintConfig()
    } catch (e) {
      console.error('Load sprint config failed:', e)
    }
  }

  // 获取用户名首字母（头像占位符）
  getAvatarLetter(): string {
    if (this.userInfo?.nickname) {
      return this.userInfo.nickname.charAt(0).toUpperCase()
    }
    if (this.userInfo?.username) {
      return this.userInfo.username.charAt(0).toUpperCase()
    }
    return 'U'
  }

  // 格式化日期倒计时
  getDaysUntilExam(): number {
    if (!this.sprintConfig?.targetDate) return 0
    const target = new Date(this.sprintConfig.targetDate)
    const now = new Date()
    const diff = target.getTime() - now.getTime()
    return Math.max(0, Math.ceil(diff / (1000 * 60 * 60 * 24)))
  }
}

// 全局状态实例
export const appState = AppState.getInstance()
