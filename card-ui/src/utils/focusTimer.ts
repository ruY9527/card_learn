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

export type AmbientSoundKind = 'off' | 'rain' | 'brown' | 'breeze'

export interface AmbientSoundOption {
  value: AmbientSoundKind
  label: string
  hint: string
}

export const AMBIENT_SOUND_OPTIONS: AmbientSoundOption[] = [
  { value: 'off', label: '静音无背景音', hint: '保持安静专注' },
  { value: 'rain', label: '窗外细雨', hint: '柔和粉红雨声' },
  { value: 'brown', label: '书房褐噪', hint: '低频舒缓白噪' },
  { value: 'breeze', label: '微风林声', hint: '轻柔带通气流' }
]

export function formatEstimatedEndTime(remainingSeconds: number, nowMs = Date.now()): string {
  const safeSec = Math.max(0, Math.floor(Number.isFinite(remainingSeconds) ? remainingSeconds : 0))
  const target = new Date(nowMs + safeSec * 1000)
  const hh = String(target.getHours()).padStart(2, '0')
  const mm = String(target.getMinutes()).padStart(2, '0')
  return `${hh}:${mm}`
}

export function formatMinutesHuman(totalMinutes: number): string {
  const safe = Math.max(0, Math.round(Number.isFinite(totalMinutes) ? totalMinutes : 0))
  if (safe < 60) return `${safe} 分钟`
  const h = Math.floor(safe / 60)
  const m = safe % 60
  return m > 0 ? `${h} 小时 ${m} 分` : `${h} 小时`
}

export function formatSessionTime(raw?: string | null): string {
  if (!raw) return '--'
  const normalized = raw.replace('T', ' ').trim()
  if (normalized.length >= 16) {
    return normalized.slice(5, 16)
  }
  return normalized
}

export interface AmbientSoundController {
  start: (kind: AmbientSoundKind) => void
  stop: () => void
  setVolume: (volume: number) => void
}

/** 轻量 Web Audio API 环境白噪音生成器（零外链音频资源） */
export function createAmbientSoundController(): AmbientSoundController {
  let ctx: AudioContext | null = null
  let source: AudioBufferSourceNode | null = null
  let gainNode: GainNode | null = null
  let volume = 0.22

  const stop = () => {
    try {
      if (source) {
        source.stop()
        source.disconnect()
      }
      if (gainNode) gainNode.disconnect()
      if (ctx) void ctx.close()
    } catch {
      // 忽略已释放节点
    } finally {
      source = null
      gainNode = null
      ctx = null
    }
  }

  const start = (kind: AmbientSoundKind) => {
    stop()
    if (kind === 'off') return
    try {
      const AudioCtx = window.AudioContext || (window as any).webkitAudioContext
      if (!AudioCtx) return
      ctx = new AudioCtx()
      const sampleRate = ctx.sampleRate
      const length = sampleRate * 3
      const buffer = ctx.createBuffer(1, length, sampleRate)
      const data = buffer.getChannelData(0)

      if (kind === 'brown') {
        let lastOut = 0
        for (let i = 0; i < length; i++) {
          const white = Math.random() * 2 - 1
          data[i] = (lastOut + 0.02 * white) / 1.02
          lastOut = data[i]
          data[i] *= 2.4
        }
      } else {
        // Pink-like noise for rain / breeze
        let b0 = 0, b1 = 0, b2 = 0
        for (let i = 0; i < length; i++) {
          const white = Math.random() * 2 - 1
          b0 = 0.99765 * b0 + white * 0.099046
          b1 = 0.963 * b1 + white * 0.2965164
          b2 = 0.57 * b2 + white * 1.0526913
          data[i] = (b0 + b1 + b2 + white * 0.1848) * 0.16
        }
      }

      source = ctx.createBufferSource()
      source.buffer = buffer
      source.loop = true

      const filter = ctx.createBiquadFilter()
      if (kind === 'rain') {
        filter.type = 'lowpass'
        filter.frequency.value = 1400
      } else if (kind === 'breeze') {
        filter.type = 'bandpass'
        filter.frequency.value = 480
        filter.Q.value = 0.9
      } else {
        filter.type = 'lowpass'
        filter.frequency.value = 360
      }

      gainNode = ctx.createGain()
      gainNode.gain.setValueAtTime(0.001, ctx.currentTime)
      gainNode.gain.linearRampToValueAtTime(volume, ctx.currentTime + 0.5)

      source.connect(filter)
      filter.connect(gainNode)
      gainNode.connect(ctx.destination)
      source.start()
    } catch {
      stop()
    }
  }

  const setVolume = (v: number) => {
    volume = Math.max(0.02, Math.min(0.6, v))
    if (gainNode && ctx) {
      gainNode.gain.setTargetAtTime(volume, ctx.currentTime, 0.1)
    }
  }

  return { start, stop, setVolume }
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
