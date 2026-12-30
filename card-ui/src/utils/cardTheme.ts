export type StaticCardThemeId = 'paper' | 'mint' | 'sky' | 'midnight' | 'indigo' | 'amber'
export type CardThemeId = StaticCardThemeId | 'auto'
export type CardTextureId = 'none' | 'dots' | 'grid'

export interface CardThemeSpec {
  id: StaticCardThemeId
  name: string
  desc: string
  tone: 'light' | 'dark'
  /** 专注模式外围画布色调：仅暮光暗夜为 dark，其余主题使用柔和同色系护眼画布 */
  zenTone: 'light' | 'dark'
  swatch: string
  zenPageBg: string
  zenSurfaceBg: string
  zenSurfaceBorder: string
  zenText: string
  zenMuted: string
  zenTrackBg: string
  zenAccent: string
  zenKeyBg: string
  frontBg: string
  frontBorder: string
  frontAccentBar: string
  frontText: string
  frontBadgeBg: string
  frontBadgeColor: string
  backBg: string
  backBorder: string
  backShadow: string
  backText: string
  backMutedText: string
  backBadgeBg: string
  backBadgeColor: string
  backCtaBg: string
  backCtaBorder: string
  backCtaColor: string
  backCtaHoverBg: string
  backCodeBg: string
  backCodeColor: string
  backQuoteBg: string
  backQuoteBorder: string
}

export interface CardThemeOption {
  id: CardThemeId
  name: string
  desc: string
  swatch: string
}

export const CARD_THEME_STORAGE_KEY = 'card_learn_flashcard_theme_v1'
export const CARD_TEXTURE_STORAGE_KEY = 'card_learn_flashcard_texture_v1'

export const STATIC_CARD_THEMES: Record<StaticCardThemeId, CardThemeSpec> = {
  paper: {
    id: 'paper',
    name: '柔光暖纸',
    desc: '米白纸张护眼质感，久刷不累',
    tone: 'light',
    zenTone: 'light',
    swatch: 'linear-gradient(135deg, #fff8e7 0%, #f3dfb8 100%)',
    zenPageBg: 'radial-gradient(circle at 50% 0%, #fcf7eb 0%, #f4ebda 58%, #ece0ca 100%)',
    zenSurfaceBg: 'rgba(255, 253, 247, 0.88)',
    zenSurfaceBorder: '#e5d6b8',
    zenText: '#2c2215',
    zenMuted: '#786348',
    zenTrackBg: 'rgba(146, 64, 14, 0.14)',
    zenAccent: 'linear-gradient(90deg, #d97706 0%, #f59e0b 100%)',
    zenKeyBg: 'rgba(146, 64, 14, 0.09)',
    frontBg: 'linear-gradient(180deg, #fffefb 0%, #fffaf0 100%)',
    frontBorder: '#ede2ca',
    frontAccentBar: 'linear-gradient(90deg, #d97706 0%, #f59e0b 100%)',
    frontText: '#2c2215',
    frontBadgeBg: '#fef3c7',
    frontBadgeColor: '#92400e',
    backBg: 'linear-gradient(145deg, #fffdf7 0%, #faf0da 100%)',
    backBorder: '#e8d7b4',
    backShadow: '0 12px 34px rgba(180, 130, 50, 0.14)',
    backText: '#2d2316',
    backMutedText: '#786244',
    backBadgeBg: 'rgba(180, 83, 9, 0.11)',
    backBadgeColor: '#92400e',
    backCtaBg: 'rgba(180, 83, 9, 0.08)',
    backCtaBorder: 'rgba(180, 83, 9, 0.28)',
    backCtaColor: '#92400e',
    backCtaHoverBg: 'rgba(180, 83, 9, 0.16)',
    backCodeBg: 'rgba(146, 64, 14, 0.08)',
    backCodeColor: '#7c2d12',
    backQuoteBg: 'rgba(217, 119, 6, 0.07)',
    backQuoteBorder: '#d97706'
  },
  mint: {
    id: 'mint',
    name: '薄荷森氧',
    desc: '清凉淡绿舒缓视疲劳，适合背诵',
    tone: 'light',
    zenTone: 'light',
    swatch: 'linear-gradient(135deg, #dcfce7 0%, #86efac 100%)',
    zenPageBg: 'radial-gradient(circle at 50% 0%, #effaf4 0%, #e1f3e9 58%, #d4ebd8 100%)',
    zenSurfaceBg: 'rgba(252, 255, 253, 0.88)',
    zenSurfaceBorder: '#bfe3cf',
    zenText: '#112e22',
    zenMuted: '#3f6b58',
    zenTrackBg: 'rgba(4, 120, 87, 0.14)',
    zenAccent: 'linear-gradient(90deg, #059669 0%, #34d399 100%)',
    zenKeyBg: 'rgba(4, 120, 87, 0.09)',
    frontBg: 'linear-gradient(180deg, #fcfffd 0%, #f2fbf6 100%)',
    frontBorder: '#cdebd9',
    frontAccentBar: 'linear-gradient(90deg, #059669 0%, #34d399 100%)',
    frontText: '#112e22',
    frontBadgeBg: '#dcfce7',
    frontBadgeColor: '#047857',
    backBg: 'linear-gradient(145deg, #f0fdf6 0%, #d8f5e6 100%)',
    backBorder: '#a7e3c5',
    backShadow: '0 12px 34px rgba(16, 150, 100, 0.14)',
    backText: '#123526',
    backMutedText: '#3f6b58',
    backBadgeBg: 'rgba(4, 120, 87, 0.12)',
    backBadgeColor: '#047857',
    backCtaBg: 'rgba(4, 120, 87, 0.08)',
    backCtaBorder: 'rgba(4, 120, 87, 0.28)',
    backCtaColor: '#047857',
    backCtaHoverBg: 'rgba(4, 120, 87, 0.16)',
    backCodeBg: 'rgba(4, 120, 87, 0.09)',
    backCodeColor: '#065f46',
    backQuoteBg: 'rgba(16, 185, 129, 0.08)',
    backQuoteBorder: '#10b981'
  },
  sky: {
    id: 'sky',
    name: '海盐晴空',
    desc: '通透冰蓝清爽理性，理工首选',
    tone: 'light',
    zenTone: 'light',
    swatch: 'linear-gradient(135deg, #dbeafe 0%, #7dd3fc 100%)',
    zenPageBg: 'radial-gradient(circle at 50% 0%, #eff7ff 0%, #e2eefc 58%, #d6e6fa 100%)',
    zenSurfaceBg: 'rgba(255, 255, 255, 0.88)',
    zenSurfaceBorder: '#c4dbf8',
    zenText: '#122645',
    zenMuted: '#44628c',
    zenTrackBg: 'rgba(37, 99, 235, 0.14)',
    zenAccent: 'linear-gradient(90deg, #2563eb 0%, #38bdf8 100%)',
    zenKeyBg: 'rgba(37, 99, 235, 0.09)',
    frontBg: 'linear-gradient(180deg, #ffffff 0%, #f3f8ff 100%)',
    frontBorder: '#d2e4fb',
    frontAccentBar: 'linear-gradient(90deg, #2563eb 0%, #38bdf8 100%)',
    frontText: '#122645',
    frontBadgeBg: '#dbeafe',
    frontBadgeColor: '#1d4ed8',
    backBg: 'linear-gradient(145deg, #f0f7ff 0%, #dcecff 100%)',
    backBorder: '#b6d5fa',
    backShadow: '0 12px 34px rgba(37, 99, 235, 0.13)',
    backText: '#132a4c',
    backMutedText: '#44628c',
    backBadgeBg: 'rgba(29, 78, 216, 0.11)',
    backBadgeColor: '#1d4ed8',
    backCtaBg: 'rgba(29, 78, 216, 0.08)',
    backCtaBorder: 'rgba(29, 78, 216, 0.28)',
    backCtaColor: '#1d4ed8',
    backCtaHoverBg: 'rgba(29, 78, 216, 0.16)',
    backCodeBg: 'rgba(29, 78, 216, 0.08)',
    backCodeColor: '#1e3a8a',
    backQuoteBg: 'rgba(59, 130, 246, 0.08)',
    backQuoteBorder: '#3b82f6'
  },
  amber: {
    id: 'amber',
    name: '霞光琥珀',
    desc: '轻暖桃橙提神活力，拒绝犯困',
    tone: 'light',
    zenTone: 'light',
    swatch: 'linear-gradient(135deg, #ffedd5 0%, #fda4af 100%)',
    zenPageBg: 'radial-gradient(circle at 50% 0%, #fff5ee 0%, #fae8db 58%, #f4dccb 100%)',
    zenSurfaceBg: 'rgba(255, 253, 251, 0.88)',
    zenSurfaceBorder: '#f0cdb6',
    zenText: '#331b12',
    zenMuted: '#7d4c39',
    zenTrackBg: 'rgba(234, 88, 12, 0.14)',
    zenAccent: 'linear-gradient(90deg, #ea580c 0%, #fb7185 100%)',
    zenKeyBg: 'rgba(234, 88, 12, 0.09)',
    frontBg: 'linear-gradient(180deg, #fffdfb 0%, #fff4ed 100%)',
    frontBorder: '#f6d8c5',
    frontAccentBar: 'linear-gradient(90deg, #ea580c 0%, #fb7185 100%)',
    frontText: '#331b12',
    frontBadgeBg: '#ffedd5',
    frontBadgeColor: '#c2410c',
    backBg: 'linear-gradient(145deg, #fff5ee 0%, #ffe4d6 100%)',
    backBorder: '#f5c4aa',
    backShadow: '0 12px 34px rgba(234, 88, 12, 0.14)',
    backText: '#351c12',
    backMutedText: '#7d4c39',
    backBadgeBg: 'rgba(194, 65, 12, 0.11)',
    backBadgeColor: '#c2410c',
    backCtaBg: 'rgba(194, 65, 12, 0.08)',
    backCtaBorder: 'rgba(194, 65, 12, 0.28)',
    backCtaColor: '#c2410c',
    backCtaHoverBg: 'rgba(194, 65, 12, 0.16)',
    backCodeBg: 'rgba(194, 65, 12, 0.09)',
    backCodeColor: '#9a3412',
    backQuoteBg: 'rgba(249, 115, 22, 0.08)',
    backQuoteBorder: '#f97316'
  },
  midnight: {
    id: 'midnight',
    name: '暮光暗夜',
    desc: '深石板蓝黑护眼，夜间刷卡不刺眼',
    tone: 'dark',
    zenTone: 'dark',
    swatch: 'linear-gradient(135deg, #334155 0%, #0f172a 100%)',
    zenPageBg: 'radial-gradient(circle at 50% 0%, #1e293b 0%, #0f172a 62%, #090f1d 100%)',
    zenSurfaceBg: 'rgba(30, 41, 59, 0.78)',
    zenSurfaceBorder: 'rgba(148, 163, 184, 0.24)',
    zenText: '#f1f5f9',
    zenMuted: '#94a3b8',
    zenTrackBg: 'rgba(148, 163, 184, 0.22)',
    zenAccent: 'linear-gradient(90deg, #38bdf8 0%, #818cf8 100%)',
    zenKeyBg: 'rgba(148, 163, 184, 0.18)',
    frontBg: 'linear-gradient(160deg, #1e293b 0%, #162033 100%)',
    frontBorder: '#334155',
    frontAccentBar: 'linear-gradient(90deg, #38bdf8 0%, #818cf8 100%)',
    frontText: '#f1f5f9',
    frontBadgeBg: 'rgba(56, 189, 248, 0.16)',
    frontBadgeColor: '#7dd3fc',
    backBg: 'linear-gradient(145deg, #182338 0%, #0f172a 100%)',
    backBorder: '#334155',
    backShadow: '0 14px 38px rgba(15, 23, 42, 0.36)',
    backText: '#f1f5f9',
    backMutedText: '#94a3b8',
    backBadgeBg: 'rgba(148, 163, 184, 0.18)',
    backBadgeColor: '#e2e8f0',
    backCtaBg: 'rgba(255, 255, 255, 0.1)',
    backCtaBorder: 'rgba(255, 255, 255, 0.28)',
    backCtaColor: '#f8fafc',
    backCtaHoverBg: 'rgba(255, 255, 255, 0.2)',
    backCodeBg: 'rgba(148, 163, 184, 0.18)',
    backCodeColor: '#bae6fd',
    backQuoteBg: 'rgba(56, 189, 248, 0.12)',
    backQuoteBorder: '#38bdf8'
  },
  indigo: {
    id: 'indigo',
    name: '经典靛紫',
    desc: '柔和蓝紫渐变，延续经典质感',
    tone: 'dark',
    zenTone: 'light',
    swatch: 'linear-gradient(135deg, #5b6ef5 0%, #764ba2 100%)',
    zenPageBg: 'radial-gradient(circle at 50% 0%, #f2f4ff 0%, #e7ebfc 58%, #dde3f9 100%)',
    zenSurfaceBg: 'rgba(255, 255, 255, 0.88)',
    zenSurfaceBorder: '#d6ddf5',
    zenText: '#1e2240',
    zenMuted: '#5b6388',
    zenTrackBg: 'rgba(79, 99, 240, 0.15)',
    zenAccent: 'linear-gradient(90deg, #5b6ef5 0%, #8b5cf6 100%)',
    zenKeyBg: 'rgba(79, 99, 240, 0.09)',
    frontBg: '#ffffff',
    frontBorder: '#e2e6f5',
    frontAccentBar: 'linear-gradient(90deg, #5b6ef5 0%, #8b5cf6 100%)',
    frontText: '#1a1a2e',
    frontBadgeBg: '#eef1ff',
    frontBadgeColor: '#4f63f0',
    backBg: 'linear-gradient(135deg, #4f5fe2 0%, #6d479c 100%)',
    backBorder: 'rgba(255, 255, 255, 0.14)',
    backShadow: '0 12px 36px rgba(91, 110, 245, 0.26)',
    backText: '#ffffff',
    backMutedText: 'rgba(255, 255, 255, 0.8)',
    backBadgeBg: 'rgba(255, 255, 255, 0.2)',
    backBadgeColor: '#ffffff',
    backCtaBg: 'rgba(255, 255, 255, 0.18)',
    backCtaBorder: 'rgba(255, 255, 255, 0.42)',
    backCtaColor: '#ffffff',
    backCtaHoverBg: 'rgba(255, 255, 255, 0.3)',
    backCodeBg: 'rgba(15, 23, 42, 0.26)',
    backCodeColor: '#e0e7ff',
    backQuoteBg: 'rgba(255, 255, 255, 0.12)',
    backQuoteBorder: 'rgba(255, 255, 255, 0.55)'
  }
}

export const AUTO_ROTATE_THEME_POOL: StaticCardThemeId[] = [
  'paper',
  'sky',
  'mint',
  'amber',
  'indigo',
  'midnight'
]

export const CARD_THEME_OPTIONS: CardThemeOption[] = [
  {
    id: 'paper',
    name: STATIC_CARD_THEMES.paper.name,
    desc: STATIC_CARD_THEMES.paper.desc,
    swatch: STATIC_CARD_THEMES.paper.swatch
  },
  {
    id: 'mint',
    name: STATIC_CARD_THEMES.mint.name,
    desc: STATIC_CARD_THEMES.mint.desc,
    swatch: STATIC_CARD_THEMES.mint.swatch
  },
  {
    id: 'sky',
    name: STATIC_CARD_THEMES.sky.name,
    desc: STATIC_CARD_THEMES.sky.desc,
    swatch: STATIC_CARD_THEMES.sky.swatch
  },
  {
    id: 'amber',
    name: STATIC_CARD_THEMES.amber.name,
    desc: STATIC_CARD_THEMES.amber.desc,
    swatch: STATIC_CARD_THEMES.amber.swatch
  },
  {
    id: 'midnight',
    name: STATIC_CARD_THEMES.midnight.name,
    desc: STATIC_CARD_THEMES.midnight.desc,
    swatch: STATIC_CARD_THEMES.midnight.swatch
  },
  {
    id: 'indigo',
    name: STATIC_CARD_THEMES.indigo.name,
    desc: STATIC_CARD_THEMES.indigo.desc,
    swatch: STATIC_CARD_THEMES.indigo.swatch
  },
  {
    id: 'auto',
    name: '智能换色',
    desc: '按科目/卡片自动轮换多彩皮肤',
    swatch: 'conic-gradient(from 45deg, #f59e0b, #10b981, #38bdf8, #6366f1, #f43f5e, #f59e0b)'
  }
]

export const CARD_TEXTURE_OPTIONS: Array<{ id: CardTextureId; label: string }> = [
  { id: 'none', label: '纯净' },
  { id: 'dots', label: '点阵' },
  { id: 'grid', label: '方格' }
]

export function isValidCardThemeId(value: unknown): value is CardThemeId {
  return typeof value === 'string' && (value === 'auto' || value in STATIC_CARD_THEMES)
}

export function isValidCardTextureId(value: unknown): value is CardTextureId {
  return value === 'none' || value === 'dots' || value === 'grid'
}

/**
 * 解析当前卡片应渲染的具体主题（当 themeId === 'auto' 时按 cardId/subjectId 确定性映射多套和谐配色）
 */
export function resolveCardTheme(
  themeId: CardThemeId,
  card?: { cardId?: number | null; subjectId?: number | null; subjectName?: string | null } | null
): CardThemeSpec {
  if (themeId !== 'auto') {
    return STATIC_CARD_THEMES[themeId] || STATIC_CARD_THEMES.paper
  }
  // 优先用 cardId 让刷连续卡片时每张都有轻盈变化；无 cardId 时回退 subjectId/subjectName
  let seed = 0
  if (card?.cardId != null && Number.isFinite(Number(card.cardId))) {
    seed = Math.abs(Math.trunc(Number(card.cardId)))
  } else if (card?.subjectId != null && Number.isFinite(Number(card.subjectId))) {
    seed = Math.abs(Math.trunc(Number(card.subjectId)))
  } else if (card?.subjectName) {
    for (let i = 0; i < card.subjectName.length; i++) {
      seed = (seed * 31 + card.subjectName.charCodeAt(i)) & 0x7fffffff
    }
  }
  // 自动模式优先选用 4 套护眼浅色 + 经典靛紫（避免夜间黑底突然闪烁）
  const autoPool: StaticCardThemeId[] = ['paper', 'sky', 'mint', 'amber', 'indigo']
  const picked = autoPool[seed % autoPool.length]
  return STATIC_CARD_THEMES[picked]
}

export function buildCardThemeCssVars(spec: CardThemeSpec): Record<string, string> {
  return {
    '--fc-front-bg': spec.frontBg,
    '--fc-front-border': spec.frontBorder,
    '--fc-front-accent': spec.frontAccentBar,
    '--fc-front-text': spec.frontText,
    '--fc-front-badge-bg': spec.frontBadgeBg,
    '--fc-front-badge-color': spec.frontBadgeColor,
    '--fc-back-bg': spec.backBg,
    '--fc-back-border': spec.backBorder,
    '--fc-back-shadow': spec.backShadow,
    '--fc-back-text': spec.backText,
    '--fc-back-muted': spec.backMutedText,
    '--fc-back-badge-bg': spec.backBadgeBg,
    '--fc-back-badge-color': spec.backBadgeColor,
    '--fc-back-cta-bg': spec.backCtaBg,
    '--fc-back-cta-border': spec.backCtaBorder,
    '--fc-back-cta-color': spec.backCtaColor,
    '--fc-back-cta-hover-bg': spec.backCtaHoverBg,
    '--fc-back-code-bg': spec.backCodeBg,
    '--fc-back-code-color': spec.backCodeColor,
    '--fc-back-quote-bg': spec.backQuoteBg,
    '--fc-back-quote-border': spec.backQuoteBorder
  }
}

export function buildZenBackdropCssVars(spec: CardThemeSpec): Record<string, string> {
  return {
    '--zen-page-bg': spec.zenPageBg,
    '--zen-surface-bg': spec.zenSurfaceBg,
    '--zen-surface-border': spec.zenSurfaceBorder,
    '--zen-text': spec.zenText,
    '--zen-muted': spec.zenMuted,
    '--zen-track-bg': spec.zenTrackBg,
    '--zen-accent': spec.zenAccent,
    '--zen-key-bg': spec.zenKeyBg
  }
}

export function loadStoredCardTheme(defaultTheme: CardThemeId = 'paper'): CardThemeId {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return defaultTheme
    const raw = window.localStorage.getItem(CARD_THEME_STORAGE_KEY)
    return isValidCardThemeId(raw) ? raw : defaultTheme
  } catch {
    return defaultTheme
  }
}

export function saveStoredCardTheme(themeId: CardThemeId): void {
  try {
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.setItem(CARD_THEME_STORAGE_KEY, themeId)
    }
  } catch {
    // 忽略隐私模式存储限制
  }
}

export function loadStoredCardTexture(defaultTexture: CardTextureId = 'none'): CardTextureId {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return defaultTexture
    const raw = window.localStorage.getItem(CARD_TEXTURE_STORAGE_KEY)
    return isValidCardTextureId(raw) ? raw : defaultTexture
  } catch {
    return defaultTexture
  }
}

export function saveStoredCardTexture(textureId: CardTextureId): void {
  try {
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.setItem(CARD_TEXTURE_STORAGE_KEY, textureId)
    }
  } catch {
    // 忽略隐私模式存储限制
  }
}
