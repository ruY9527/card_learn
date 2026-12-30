export type SplitPaneMode = 'embed' | 'reader'
export type SplitRatioKey = '50-50' | '40-60' | '60-40'

export const SPLIT_PERCENT_MIN = 28
export const SPLIT_PERCENT_MAX = 72
export const SPLIT_PERCENT_DEFAULT = 50
export const SPLIT_PERCENT_STORAGE_KEY = 'card_learn_split_left_percent_v1'

export const SPLIT_RATIO_GRID_MAP: Record<SplitRatioKey, string> = {
  '50-50': 'minmax(0, 1fr) minmax(0, 1fr)',
  '40-60': 'minmax(0, 4fr) minmax(0, 6fr)',
  '60-40': 'minmax(0, 6fr) minmax(0, 4fr)'
}

export const SPLIT_RATIO_TO_PERCENT: Record<SplitRatioKey, number> = {
  '60-40': 60,
  '50-50': 50,
  '40-60': 40
}

export const clampSplitPercent = (value: number): number => {
  if (!Number.isFinite(value)) return SPLIT_PERCENT_DEFAULT
  const clamped = Math.min(SPLIT_PERCENT_MAX, Math.max(SPLIT_PERCENT_MIN, value))
  return Math.round(clamped * 10) / 10
}

/**
 * 构建带中间 12px 拖拽分隔条轨道的 CSS Grid 列模板
 */
export const buildSplitGridTemplate = (leftPercent: number): string => {
  const left = clampSplitPercent(leftPercent)
  const right = Math.round((100 - left) * 10) / 10
  return `minmax(0, ${left}fr) 12px minmax(0, ${right}fr)`
}

/**
 * 判断当前左栏百分比是否命中快捷预设比例（容差 1%）
 */
export const matchSplitRatioKey = (leftPercent: number): SplitRatioKey | '' => {
  const p = clampSplitPercent(leftPercent)
  if (Math.abs(p - 60) <= 1) return '60-40'
  if (Math.abs(p - 50) <= 1) return '50-50'
  if (Math.abs(p - 40) <= 1) return '40-60'
  return ''
}

export const loadStoredSplitPercent = (): number => {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return SPLIT_PERCENT_DEFAULT
    const raw = window.localStorage.getItem(SPLIT_PERCENT_STORAGE_KEY)
    if (!raw) return SPLIT_PERCENT_DEFAULT
    return clampSplitPercent(Number(raw))
  } catch {
    return SPLIT_PERCENT_DEFAULT
  }
}

export const saveStoredSplitPercent = (percent: number): void => {
  try {
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.setItem(SPLIT_PERCENT_STORAGE_KEY, String(clampSplitPercent(percent)))
    }
  } catch {
    // 忽略隐私模式存储限制
  }
}

/** 已知严格禁止第三方 iframe 嵌套（X-Frame-Options/CSP）或需登录的平台 */
const IFRAME_RESTRICTED_PLATFORMS = new Set(['ZHIHU', 'GITHUB', 'CSDN', 'JUEJIN', 'MDN'])

/** 实测国内直连稳定、无 X-Frame-Options 拦截、适合默认分屏内嵌阅读的站点白名单 */
const IFRAME_FRIENDLY_HOST_SUFFIXES = [
  'oi-wiki.org',
  'xiaolincoding.com',
  'runoob.com',
  'yixue.com',
  'w3school.com.cn'
]

export const isIframeFriendlyUrl = (rawUrl?: string | null): boolean => {
  if (!rawUrl || !rawUrl.trim()) return false
  try {
    const parsed = new URL(rawUrl.trim())
    const host = parsed.hostname.toLowerCase()
    return IFRAME_FRIENDLY_HOST_SUFFIXES.some(
      (suffix) => host === suffix || host.endsWith('.' + suffix)
    )
  } catch {
    return false
  }
}

export const formatResourceTimestamp = (seconds?: number | null): string => {
  if (!seconds || seconds <= 0) return ''
  const total = Math.floor(seconds)
  const h = Math.floor(total / 3600)
  const m = Math.floor((total % 3600) / 60)
  const s = total % 60
  const pad = (n: number) => String(n).padStart(2, '0')
  return h > 0 ? `${h}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`
}

export const resourceTypeLabel = (type?: string): string => {
  const upper = String(type || 'ARTICLE').toUpperCase()
  if (upper === 'VIDEO') return '视频'
  if (upper === 'DOC') return '文档'
  return '文章'
}

export const platformLabel = (platform?: string): string => {
  const map: Record<string, string> = {
    BILIBILI: 'B站',
    YOUTUBE: 'YouTube',
    ZHIHU: '知乎',
    JUEJIN: '掘金',
    CSDN: 'CSDN',
    GITHUB: 'GitHub',
    MDN: 'MDN',
    DOCS: '文档',
    WEB: '网页'
  }
  const key = String(platform || 'WEB').toUpperCase()
  return map[key] || key
}

/**
 * 为分屏伴读面板智能选择初始模式：
 * - 有受信任视频 embedUrl（B站 BV 播放器 / YouTube）→ 优先 embed 播放
 * - 命中国内直连稳定且允许 iframe 的文档站点白名单 → 优先 embed 内嵌网页
 * - 其余站点若有要点摘要 → 优先 reader 纯净伴读（避免白屏/风控质询/X-Frame-Options 拦截，仍可一键切 iframe 或新标签打开）
 * - 无摘要且非明确禁止平台 → 尝试 embed
 */
export const resolveDefaultPaneMode = (resource?: {
  url?: string | null
  jumpUrl?: string | null
  embedUrl?: string | null
  platform?: string | null
  extractedSummary?: string | null
} | null): SplitPaneMode => {
  if (!resource) return 'reader'
  if (resource.embedUrl) return 'embed'
  const targetUrl = resource.jumpUrl || resource.url
  if (isIframeFriendlyUrl(targetUrl)) {
    return 'embed'
  }
  const platform = String(resource.platform || 'WEB').toUpperCase()
  if (resource.extractedSummary && resource.extractedSummary.trim().length > 0) {
    return 'reader'
  }
  if (IFRAME_RESTRICTED_PLATFORMS.has(platform)) {
    return 'reader'
  }
  return 'embed'
}
