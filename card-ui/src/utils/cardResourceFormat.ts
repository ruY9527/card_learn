export type SplitPaneMode = 'embed' | 'reader'
export type SplitRatioKey = '50-50' | '40-60' | '60-40'

export const SPLIT_RATIO_GRID_MAP: Record<SplitRatioKey, string> = {
  '50-50': 'minmax(0, 1fr) minmax(0, 1fr)',
  '40-60': 'minmax(0, 4fr) minmax(0, 6fr)',
  '60-40': 'minmax(0, 6fr) minmax(0, 4fr)'
}

/** 已知严格禁止第三方 iframe 嵌套（X-Frame-Options/CSP）的常见站点 */
const IFRAME_RESTRICTED_PLATFORMS = new Set(['ZHIHU', 'GITHUB', 'CSDN', 'JUEJIN'])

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
 * - 有受信任视频 embedUrl（B站/YouTube）→ 优先 embed 播放
 * - 已知屏蔽 iframe 的文章平台且存在摘要 → 优先 reader 纯净伴读（避免白屏报错，仍可一键切 iframe）
 * - 其余链接 → 默认 embed 内嵌浏览
 */
export const resolveDefaultPaneMode = (resource?: {
  embedUrl?: string | null
  platform?: string | null
  extractedSummary?: string | null
} | null): SplitPaneMode => {
  if (!resource) return 'reader'
  if (resource.embedUrl) return 'embed'
  const platform = String(resource.platform || 'WEB').toUpperCase()
  if (IFRAME_RESTRICTED_PLATFORMS.has(platform) && resource.extractedSummary) {
    return 'reader'
  }
  return 'embed'
}
