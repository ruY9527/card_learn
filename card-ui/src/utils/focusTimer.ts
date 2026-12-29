/**
 * v6.5 专注番茄钟纯逻辑工具（无副作用，便于 node --test 单测）。
 */

export const AUDIO_RATE_STORAGE_KEY = 'card_learn_audio_rate'

export interface FocusPreset {
  minutes: number
  label: string
}

export const FOCUS_DURATION_PRESETS: FocusPreset[] = [
  { minutes: 20, label: '20m 通用' },
  { minutes: 25, label: '25m 初中' },
  { minutes: 30, label: '30m 大学/考证' },
  { minutes: 40, label: '40m 高中' },
  { minutes: 50, label: '50m 考研' }
]

export function formatCountdownSeconds(seconds: number): string {
  const safe = Math.max(0, Math.floor(Number.isFinite(seconds) ? seconds : 0))
  const mm = String(Math.floor(safe / 60)).padStart(2, '0')
  const ss = String(safe % 60).padStart(2, '0')
  return `${mm}:${ss}`
}

export function formatFocusDocumentTitle(
  remainingSeconds: number,
  running: boolean,
  fallbackTitle = 'Card Learn — 全学段智能闪卡学习平台'
): string {
  if (!running) return fallbackTitle
  return `[${formatCountdownSeconds(remainingSeconds)}] 专注中 - Card Learn`
}

export function normalizeAudioRate(raw: unknown): number {
  const n = Number(raw)
  const allowed = [0.75, 0.8, 1.0, 1.25, 1.5]
  if (allowed.includes(n)) return n
  return 1.0
}

/** 播放柔和的双音完成提示（Web Audio API，零外部音频资源） */
export function playFocusDoneChime(): void {
  try {
    const AudioCtx = window.AudioContext || (window as any).webkitAudioContext
    if (!AudioCtx) return
    const ctx = new AudioCtx()
    const notes = [523.25, 659.25] // C5 -> E5
    notes.forEach((freq, idx) => {
      const osc = ctx.createOscillator()
      const gain = ctx.createGain()
      osc.type = 'sine'
      osc.frequency.value = freq
      const start = ctx.currentTime + idx * 0.22
      gain.gain.setValueAtTime(0.001, start)
      gain.gain.exponentialRampToValueAtTime(0.16, start + 0.04)
      gain.gain.exponentialRampToValueAtTime(0.001, start + 0.45)
      osc.connect(gain)
      gain.connect(ctx.destination)
      osc.start(start)
      osc.stop(start + 0.48)
    })
  } catch {
    // 浏览器禁用自动播放或不支持 Web Audio 时静默忽略
  }
}
