import { common } from '@kit.AbilityKit'
import { UserInfo, StudyStats, SprintConfig, Major } from '../models/Models'
import { HttpService } from '../services/HttpService'
import { AuthApiService, CardApiService, LearningApiService } from '../services/ApiService'

// AppStorage key 常量：供首页/个人页 @StorageLink 订阅，驱动响应式更新
export const STORAGE_KEY_IS_LOGGED_IN: string = 'app_isLoggedIn'
export const STORAGE_KEY_USER_INFO: string = 'app_userInfo'
export const STORAGE_KEY_SELECTED_MAJOR: string = 'app_selectedMajorId'
export const STORAGE_KEY_MAJORS: string = 'app_majors'
export const STORAGE_KEY_STUDY_STATS: string = 'app_studyStats'
export const STORAGE_KEY_NICKNAME: string = 'app_nickname'
export const STORAGE_KEY_AVATAR_LETTER: string = 'app_avatarLetter'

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

  // 由 EntryAbility.onCreate 注入 UIAbilityContext，供本类与 HttpService 使用；
  // 同时初始化 AppStorage，使首页/个人页的 @StorageLink 能订阅状态变化。
  initContext(context: common.Context): void {
    HttpService.setContext(context)
    AppStorage.setOrCreate(STORAGE_KEY_IS_LOGGED_IN, this.isLoggedIn)
    AppStorage.setOrCreate(STORAGE_KEY_SELECTED_MAJOR, this.selectedMajorId)
    AppStorage.setOrCreate(STORAGE_KEY_MAJORS, this.majors)
    AppStorage.setOrCreate(STORAGE_KEY_STUDY_STATS, this.studyStats)
    AppStorage.setOrCreate(STORAGE_KEY_NICKNAME, this.getNickname())
    AppStorage.setOrCreate(STORAGE_KEY_AVATAR_LETTER, this.getAvatarLetter())
  }

  // 把内部状态同步到 AppStorage（驱动 UI 响应式更新）
  private syncStorage(): void {
    AppStorage.setOrCreate(STORAGE_KEY_IS_LOGGED_IN, this.isLoggedIn)
    AppStorage.setOrCreate(STORAGE_KEY_SELECTED_MAJOR, this.selectedMajorId)
    AppStorage.setOrCreate(STORAGE_KEY_MAJORS, this.majors)
    AppStorage.setOrCreate(STORAGE_KEY_STUDY_STATS, this.studyStats)
    AppStorage.setOrCreate(STORAGE_KEY_NICKNAME, this.getNickname())
    AppStorage.setOrCreate(STORAGE_KEY_AVATAR_LETTER, this.getAvatarLetter())
  }

  // 供个人页 @StorageLink 订阅的显示名
  getNickname(): string {
    if (this.userInfo?.nickname) return this.userInfo.nickname
    if (this.userInfo?.username) return this.userInfo.username
    return ''
  }

  // 初始化：检查登录状态（必须在 initContext 之后调用，避免 context 竞态）
  async init(): Promise<void> {
    const token = await HttpService.getToken()
    if (token) {
      this.isLoggedIn = true
      await this.loadUserInfo()
    }
    await this.loadMajors()
    await this.loadSelectedMajor()
    this.syncStorage()
  }

  // 加载用户信息
  async loadUserInfo(): Promise<void> {
    try {
      const stats = await CardApiService.getStudyStats(this.userInfo?.userId)
      if (stats) {
        this.studyStats = stats
        this.syncStorage()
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
        this.selectedMajorId = this.majors[0].majorId
      }
      this.syncStorage()
    } catch (e) {
      console.error('Load majors failed:', e)
    }
  }

  // 加载保存的专业选择（context 由 EntryAbility 注入，通过 HttpService.getStore 访问）
  async loadSelectedMajor(): Promise<void> {
    try {
      const val = await HttpService.getPreferenceNumber('selectedMajorId', 0)
      if (val) {
        this.selectedMajorId = val
      }
      this.syncStorage()
    } catch (e) {
      console.error('Load selected major failed:', e)
    }
  }

  // 保存专业选择
  async saveSelectedMajor(majorId: number): Promise<void> {
    this.selectedMajorId = majorId
    this.syncStorage()
    try {
      await HttpService.setPreferenceNumber('selectedMajorId', majorId)
    } catch (e) {
      console.error('Save selected major failed:', e)
    }
  }

  // 登录（captchaKey 对应后端 LoginDTO.captchaKey，captcha 为用户输入的验证码）
  async login(username: string, password: string, captchaKey: string, captcha: string): Promise<boolean> {
    this.isLoading = true
    this.errorMessage = ''
    try {
      const result = await AuthApiService.login(username, password, captchaKey, captcha)
      if (result) {
        this.isLoggedIn = true
        this.userInfo = result.user
        await this.loadUserInfo()
        this.syncStorage()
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
    this.syncStorage()
  }

  // 刷新学习统计
  async refreshStats(): Promise<void> {
    try {
      this.studyStats = await CardApiService.getStudyStats(this.userInfo?.userId)
      this.syncStorage()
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

  // 距离考试天数：优先用后端返回的 daysRemaining，其次按 examDate 计算
  getDaysUntilExam(): number {
    if (!this.sprintConfig) return 0
    if (this.sprintConfig.daysRemaining > 0) {
      return this.sprintConfig.daysRemaining
    }
    const dateStr = this.sprintConfig.examDate || this.sprintConfig.targetDate
    if (!dateStr) return 0
    const target = new Date(dateStr)
    const now = new Date()
    const diff = target.getTime() - now.getTime()
    return Math.max(0, Math.ceil(diff / (1000 * 60 * 60 * 24)))
  }
}

// 全局状态实例
export const appState = AppState.getInstance()
