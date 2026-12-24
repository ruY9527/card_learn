import { ref } from 'vue'

const STORAGE_KEY = 'theme'
const isDark = ref(false)
let initialized = false

function applyTheme(dark: boolean) {
  isDark.value = dark
  document.documentElement.classList.toggle('dark', dark)
  // 兼容既有 dark-theme.scss 的 html[data-theme="dark"] 选择器
  document.documentElement.setAttribute('data-theme', dark ? 'dark' : 'light')
}

function resolveSavedTheme(): boolean {
  let saved = ''
  try {
    saved = (localStorage.getItem(STORAGE_KEY) || '').toLowerCase()
  } catch {
    saved = ''
  }
  if (saved === 'dark') return true
  if (saved === 'system' && typeof window.matchMedia === 'function') {
    return window.matchMedia('(prefers-color-scheme: dark)').matches
  }
  return false
}

/** 应用启动时初始化一次主题（挂在 html.dark 并同步 data-theme） */
export function initThemeMode() {
  if (initialized) return
  initialized = true
  applyTheme(resolveSavedTheme())
}

/** 切换亮/暗色模式，并持久化到 localStorage */
export function toggleThemeMode(): boolean {
  initThemeMode()
  const next = !isDark.value
  applyTheme(next)
  try {
    localStorage.setItem(STORAGE_KEY, next ? 'dark' : 'light')
  } catch {
    // 隐私模式下 localStorage 不可用时忽略持久化
  }
  return next
}

/** 供组件读取当前暗色状态 */
export function useThemeMode() {
  initThemeMode()
  return { isDark, toggleThemeMode }
}
