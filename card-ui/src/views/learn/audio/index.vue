<template>
  <div class="audio-page">
    <!-- 顶部粘性导航 -->
    <header class="audio-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text :icon="ArrowLeft" @click="$router.push('/learn/home')">
            返回学习中心
          </el-button>
          <h1>通勤语音听背（TTS）</h1>
          <span class="phase-pill" :class="{ playing, pause: phase === 'pause' && playing }">
            {{ statusPillText }}
          </span>
        </div>
        <div class="nav-right">
          <span v-if="sleepRemainingSec > 0" class="sleep-chip">
            定时停止 {{ formatClock(sleepRemainingSec) }}
          </span>
          <el-tag type="info" effect="plain" round>{{ currentSubjectName }}</el-tag>
        </div>
      </div>
    </header>

    <div class="page-body">
      <div class="audio-workbench">
        <!-- 左侧：沉浸式播放器主卡片 -->
        <section v-loading="loading" class="player-card">
          <template v-if="current">
            <!-- 顶部播控状态与进度条 -->
            <div class="player-top">
              <div class="track-meta">
                <span class="track-index">第 <strong>{{ currentIndex + 1 }}</strong> / {{ playlist.length }} 张</span>
                <span class="track-id">#{{ current.cardId }}</span>
                <span class="phase-badge" :class="phase">
                  {{ phase === 'front' ? '朗读题目' : phase === 'pause' ? `思考停顿 ${pauseCountdown}s` : '朗读答案' }}
                </span>
              </div>

              <!-- 播放动效音浪 -->
              <div class="wave-bars" :class="{ active: playing && phase !== 'pause' }" aria-hidden="true">
                <span /><span /><span /><span /><span />
              </div>
            </div>

            <el-progress
              :percentage="playlistProgress"
              :stroke-width="6"
              :show-text="false"
              color="#4f6ef7"
              class="playlist-progress"
            />

            <!-- 题目正文 -->
            <div class="speech-stage">
              <div class="speech-label q">题目</div>
              <div class="speech-front">{{ current.frontSpeech }}</div>

              <!-- 思考停顿倒计时条 -->
              <div v-if="phase === 'pause' && playing" class="pause-bar">
                <div class="pause-bar-text">先在脑海回忆答案，{{ pauseCountdown }} 秒后开始播报…</div>
                <el-progress
                  :percentage="pauseProgressPercent"
                  :stroke-width="5"
                  :show-text="false"
                  color="#f59e0b"
                />
              </div>

              <!-- 答案显示区 -->
              <div class="answer-toggle-row">
                <button type="button" class="toggle-answer-btn" @click="showAnswer = !showAnswer">
                  {{ showAnswer ? '隐藏答案文字 (A)' : '显示答案文字 (A)' }}
                </button>
              </div>
              <transition name="fade">
                <div v-if="showAnswer || phase === 'back'" class="speech-back">
                  <div class="speech-label a">参考答案</div>
                  <div class="back-text">{{ current.backSpeech || '暂无解析内容' }}</div>
                </div>
              </transition>
            </div>

            <!-- 播放主控制条 -->
            <div class="transport-bar">
              <el-button circle size="large" :disabled="!canPrev" title="上一张 (←)" @click="prev">
                <el-icon><ArrowLeft /></el-icon>
              </el-button>
              <button
                type="button"
                class="play-main-btn"
                :class="{ playing }"
                :title="playing ? '暂停 (Space)' : '开始听背 (Space)'"
                @click="togglePlay"
              >
                <el-icon class="play-icon">
                  <VideoPause v-if="playing" />
                  <VideoPlay v-else />
                </el-icon>
                <span>{{ playing ? '暂停听背' : '开始听背' }}</span>
              </button>
              <el-button circle size="large" :disabled="!canNext" title="下一张 (→)" @click="next">
                <el-icon><ArrowRight /></el-icon>
              </el-button>
              <el-button plain round size="small" :icon="RefreshRight" title="重读当前 (R)" @click="replayCurrent">
                重读本卡
              </el-button>
            </div>

            <!-- 底部 4 项通勤听背参数卡片 -->
            <div class="settings-grid">
              <div class="setting-tile">
                <label>播放模式</label>
                <el-select v-model="playMode" size="small" style="width: 100%">
                  <el-option label="顺序播放" value="seq" />
                  <el-option label="列表循环" value="loop" />
                  <el-option label="单卡循环" value="single" />
                  <el-option label="随机播单" value="shuffle" />
                </el-select>
              </div>
              <div class="setting-tile">
                <label>朗读语速</label>
                <el-select v-model="rate" size="small" style="width: 100%">
                  <el-option label="0.75x 慢速" :value="0.75" />
                  <el-option label="0.8x 舒缓" :value="0.8" />
                  <el-option label="1.0x 标准" :value="1.0" />
                  <el-option label="1.25x 轻快" :value="1.25" />
                  <el-option label="1.5x 倍速" :value="1.5" />
                </el-select>
              </div>
              <div class="setting-tile">
                <label>思考停顿</label>
                <el-select v-model="customPauseSec" size="small" style="width: 100%">
                  <el-option label="跟随默认" :value="0" />
                  <el-option label="2 秒思考" :value="2" />
                  <el-option label="4 秒思考" :value="4" />
                  <el-option label="6 秒思考" :value="6" />
                  <el-option label="10 秒思考" :value="10" />
                </el-select>
              </div>
              <div class="setting-tile">
                <label>定时停止</label>
                <el-select v-model="sleepMinutes" size="small" style="width: 100%" @change="applySleepTimer">
                  <el-option label="不限制" :value="0" />
                  <el-option label="10 分钟后" :value="10" />
                  <el-option label="20 分钟后" :value="20" />
                  <el-option label="30 分钟后" :value="30" />
                </el-select>
              </div>
            </div>

            <div class="shortcut-hint">
              <span>快捷键：<kbd>Space</kbd> 播放/暂停 · <kbd>←</kbd>/<kbd>→</kbd> 切换卡片 · <kbd>R</kbd> 重读本卡 · <kbd>A</kbd> 显隐答案</span>
              <span style="margin-left: 12px">
                <el-checkbox v-model="autoTrackReview" size="small">听完自动记录复习与打卡（已记 {{ recordedCount }} 张）</el-checkbox>
              </span>
            </div>
          </template>

          <el-empty v-else description="暂无可朗读卡片，请在右侧选择科目并点击「加载播单」" :image-size="96" />
        </section>

        <!-- 右侧：播单配置 + 音色选择 + 队列列表 -->
        <aside class="playlist-card">
          <div class="panel-head">
            <span class="panel-title">播单与音色设置</span>
            <el-tag size="small" type="info" effect="plain" round>{{ playlist.length }} 张</el-tag>
          </div>

          <div class="playlist-config">
            <el-select v-model="subjectId" placeholder="选择科目" filterable style="width: 100%">
              <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
            <div class="config-row">
              <el-select v-model="limit" style="flex: 1">
                <el-option label="加载 10 张" :value="10" />
                <el-option label="加载 20 张" :value="20" />
                <el-option label="加载 30 张" :value="30" />
                <el-option label="加载 50 张" :value="50" />
              </el-select>
              <el-button type="primary" :loading="loading" @click="loadPlaylist">加载播单</el-button>
            </div>
            <el-select
              v-if="voices.length > 0"
              v-model="selectedVoiceURI"
              placeholder="选择朗读音色"
              clearable
              style="width: 100%"
            >
              <el-option
                v-for="v in voices"
                :key="v.voiceURI"
                :label="`${v.name} (${v.lang})`"
                :value="v.voiceURI"
              />
            </el-select>
          </div>

          <div class="queue-header">
            <span class="queue-title">当前播单队列</span>
            <el-button link type="primary" size="small" :disabled="playlist.length <= 1" @click="shufflePlaylist">
              打乱顺序
            </el-button>
          </div>

          <div v-if="playlist.length > 0" class="queue-list">
            <button
              v-for="(item, idx) in playlist"
              :key="`${idx}-${item.cardId}`"
              type="button"
              class="queue-item"
              :class="{ active: idx === currentIndex }"
              @click="jumpToTrack(idx)"
            >
              <span class="q-num">{{ idx + 1 }}</span>
              <span class="q-text">{{ item.frontSpeech }}</span>
              <span v-if="idx === currentIndex && playing" class="q-playing-dot" />
            </button>
          </div>
          <el-empty v-else description="播单为空" :image-size="60" />
        </aside>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowLeft, ArrowRight, VideoPlay, VideoPause, RefreshRight } from '@element-plus/icons-vue'
import request from '@/api/request'
import { getSubjectList } from '@/api/content'
import { submitSimpleReview } from '@/api/learn'
import { useUserStore } from '@/store/user'
import { AUDIO_RATE_STORAGE_KEY, normalizeAudioRate } from '@/utils/focusTimer'
import { useLearnPlatformConfig } from '@/composables/useLearnPlatformConfig'

const { loadPlatformConfig } = useLearnPlatformConfig()

interface AudioItem {
  cardId: number
  frontSpeech: string
  backSpeech: string
  pauseSeconds: number
}

const loading = ref(false)
const subjects = ref<Array<{ subjectId: number; subjectName: string }>>([])
const subjectId = ref<number>(1)
const limit = ref<number>(20)
const playMode = ref<'seq' | 'loop' | 'single' | 'shuffle'>('seq')
const customPauseSec = ref<number>(0)
const showAnswer = ref(false)
const sleepMinutes = ref<number>(0)
const sleepRemainingSec = ref<number>(0)
const autoTrackReview = ref(true)
const recordedCount = ref(0)
const trackedCardIds = new Set<number>()
const userStore = useUserStore()

const recordListenedCard = async (cardId?: number) => {
  if (!autoTrackReview.value || !cardId || trackedCardIds.has(cardId)) return
  const userId = userStore.userInfo?.userId
  if (!userId) return
  trackedCardIds.add(cardId)
  try {
    await submitSimpleReview({ cardId, userId, status: 1, source: 'audio' })
    recordedCount.value++
  } catch {
    trackedCardIds.delete(cardId)
  }
}
let sleepTimer: number | null = null

const voices = ref<SpeechSynthesisVoice[]>([])
const selectedVoiceURI = ref<string>('')

const readStoredRate = () => {
  try { return normalizeAudioRate(localStorage.getItem(AUDIO_RATE_STORAGE_KEY)) } catch { return 1.0 }
}
const rate = ref(readStoredRate())
watch(rate, (v) => {
  try { localStorage.setItem(AUDIO_RATE_STORAGE_KEY, String(normalizeAudioRate(v))) } catch { /* 静默 */ }
})

const playlist = ref<AudioItem[]>([])
const currentIndex = ref(0)
const playing = ref(false)
const phase = ref<'front' | 'pause' | 'back'>('front')
const pauseCountdown = ref(0)
const pauseTotal = ref(5)
let pauseTimer: number | null = null
let pauseTickTimer: number | null = null

const current = computed(() => playlist.value[currentIndex.value] || null)

const currentSubjectName = computed(() => {
  const s = subjects.value.find((item) => item.subjectId === subjectId.value)
  return s?.subjectName || `科目 #${subjectId.value}`
})

const playlistProgress = computed(() => {
  if (playlist.value.length === 0) return 0
  return Math.round(((currentIndex.value + 1) / playlist.value.length) * 100)
})

const pauseProgressPercent = computed(() => {
  if (pauseTotal.value <= 0) return 100
  return Math.max(0, Math.min(100, Math.round(((pauseTotal.value - pauseCountdown.value) / pauseTotal.value) * 100)))
})

const statusPillText = computed(() => {
  if (!playing.value) return '待播放'
  if (phase.value === 'front') return '朗读题目中'
  if (phase.value === 'pause') return '思考回忆中'
  return '朗读答案中'
})

const canPrev = computed(() => currentIndex.value > 0 || playMode.value === 'loop' || playMode.value === 'shuffle')
const canNext = computed(() => currentIndex.value < playlist.value.length - 1 || playMode.value === 'loop' || playMode.value === 'shuffle')

const formatClock = (sec: number) => {
  const m = String(Math.floor(sec / 60)).padStart(2, '0')
  const s = String(sec % 60).padStart(2, '0')
  return `${m}:${s}`
}

const loadVoices = () => {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return
  const all = window.speechSynthesis.getVoices() || []
  const zh = all.filter((v) => v.lang.toLowerCase().includes('zh'))
  voices.value = zh.length > 0 ? zh : all.slice(0, 12)
  if (!selectedVoiceURI.value && voices.value.length > 0) {
    selectedVoiceURI.value = voices.value[0].voiceURI
  }
}

const clearPauseTimers = () => {
  if (pauseTimer !== null) { window.clearTimeout(pauseTimer); pauseTimer = null }
  if (pauseTickTimer !== null) { window.clearInterval(pauseTickTimer); pauseTickTimer = null }
}

const stopSpeech = () => {
  clearPauseTimers()
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel()
  }
}

const clearSleepTimer = () => {
  if (sleepTimer !== null) { window.clearInterval(sleepTimer); sleepTimer = null }
  sleepRemainingSec.value = 0
}

const applySleepTimer = (mins: number) => {
  clearSleepTimer()
  if (!mins || mins <= 0) return
  sleepRemainingSec.value = mins * 60
  sleepTimer = window.setInterval(() => {
    sleepRemainingSec.value = Math.max(0, sleepRemainingSec.value - 1)
    if (sleepRemainingSec.value === 0) {
      clearSleepTimer()
      sleepMinutes.value = 0
      playing.value = false
      stopSpeech()
      ElMessage.info('已到定时停止时间，听背已自动暂停')
    }
  }, 1000)
}

const speakText = (text: string, onEnd: () => void) => {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
    ElMessage.warning('当前浏览器不支持原生语音朗读')
    playing.value = false
    return
  }
  const utter = new SpeechSynthesisUtterance(text)
  utter.lang = 'zh-CN'
  utter.rate = rate.value
  const matchedVoice = voices.value.find((v) => v.voiceURI === selectedVoiceURI.value)
  if (matchedVoice) utter.voice = matchedVoice
  utter.onend = () => { if (playing.value) onEnd() }
  utter.onerror = () => { if (playing.value) onEnd() }
  window.speechSynthesis.speak(utter)
}

const advanceTrack = () => {
  if (playlist.value.length === 0) return
  if (playMode.value === 'single') {
    playCurrent()
    return
  }
  if (playMode.value === 'shuffle' && playlist.value.length > 1) {
    let nextIdx = currentIndex.value
    while (nextIdx === currentIndex.value) {
      nextIdx = Math.floor(Math.random() * playlist.value.length)
    }
    currentIndex.value = nextIdx
    playCurrent()
    return
  }
  if (currentIndex.value < playlist.value.length - 1) {
    currentIndex.value++
    playCurrent()
  } else if (playMode.value === 'loop') {
    currentIndex.value = 0
    playCurrent()
  } else {
    playing.value = false
    ElMessage.success('本轮听背已完成')
  }
}

const playCurrent = () => {
  stopSpeech()
  if (!current.value || !playing.value) return
  phase.value = 'front'
  showAnswer.value = false
  speakText(current.value.frontSpeech, () => {
    const waitSec = customPauseSec.value > 0 ? customPauseSec.value : (current.value?.pauseSeconds || 5)
    phase.value = 'pause'
    pauseTotal.value = waitSec
    pauseCountdown.value = waitSec
    pauseTickTimer = window.setInterval(() => {
      pauseCountdown.value = Math.max(0, pauseCountdown.value - 1)
    }, 1000)
    pauseTimer = window.setTimeout(() => {
      clearPauseTimers()
      if (!playing.value || !current.value) return
      phase.value = 'back'
      const finishingCardId = current.value.cardId
      speakText(current.value.backSpeech || '暂无解析内容', () => {
        void recordListenedCard(finishingCardId)
        advanceTrack()
      })
    }, waitSec * 1000)
  })
}

const togglePlay = () => {
  if (!current.value) return
  playing.value = !playing.value
  if (playing.value) playCurrent()
  else stopSpeech()
}

const replayCurrent = () => {
  if (!current.value) return
  playing.value = true
  playCurrent()
}

const jumpToTrack = (idx: number) => {
  if (idx < 0 || idx >= playlist.value.length) return
  currentIndex.value = idx
  phase.value = 'front'
  showAnswer.value = false
  if (playing.value) playCurrent()
}

const prev = () => {
  if (playlist.value.length === 0) return
  if (currentIndex.value > 0) currentIndex.value--
  else if (playMode.value === 'loop' || playMode.value === 'shuffle') currentIndex.value = playlist.value.length - 1
  phase.value = 'front'
  showAnswer.value = false
  if (playing.value) playCurrent()
}

const next = () => {
  if (playlist.value.length === 0) return
  if (playMode.value === 'shuffle' && playlist.value.length > 1) {
    let nextIdx = currentIndex.value
    while (nextIdx === currentIndex.value) nextIdx = Math.floor(Math.random() * playlist.value.length)
    currentIndex.value = nextIdx
  } else if (currentIndex.value < playlist.value.length - 1) {
    currentIndex.value++
  } else if (playMode.value === 'loop') {
    currentIndex.value = 0
  }
  phase.value = 'front'
  showAnswer.value = false
  if (playing.value) playCurrent()
}

const shufflePlaylist = () => {
  if (playlist.value.length <= 1) return
  const arr = [...playlist.value]
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[arr[i], arr[j]] = [arr[j], arr[i]]
  }
  playlist.value = arr
  currentIndex.value = 0
  phase.value = 'front'
  showAnswer.value = false
  if (playing.value) playCurrent()
  ElMessage.success('已随机打乱播单顺序')
}

const loadPlaylist = async () => {
  stopSpeech()
  playing.value = false
  loading.value = true
  try {
    const res = await request.get<any, { data: AudioItem[] }>('/learning/audio-playlist', {
      params: { subjectId: subjectId.value, limit: limit.value }
    })
    playlist.value = res.data || []
    currentIndex.value = 0
    phase.value = 'front'
    showAnswer.value = false
  } finally {
    loading.value = false
  }
}

const handleKeydown = (e: KeyboardEvent) => {
  const tag = (e.target as HTMLElement | null)?.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return
  if (e.code === 'Space') { e.preventDefault(); togglePlay() }
  else if (e.key === 'ArrowLeft') prev()
  else if (e.key === 'ArrowRight') next()
  else if (e.key === 'r' || e.key === 'R') replayCurrent()
  else if (e.key === 'a' || e.key === 'A') showAnswer.value = !showAnswer.value
}

onMounted(async () => {
  window.addEventListener('keydown', handleKeydown)
  loadVoices()
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.onvoiceschanged = loadVoices
  }
  try {
    const [sRes, cfg] = await Promise.all([getSubjectList(), loadPlatformConfig()])
    if (cfg.audio) {
      limit.value = cfg.audio.defaultLimit || 20
      if (!localStorage.getItem(AUDIO_RATE_STORAGE_KEY) && cfg.audio.defaultRate) {
        rate.value = normalizeAudioRate(cfg.audio.defaultRate)
      }
    }
    subjects.value = (sRes.data || []).filter(
      (s): s is { subjectId: number; subjectName: string } => s.subjectId != null
    )
    if (subjects.value.length > 0 && !subjects.value.some((s) => s.subjectId === subjectId.value)) {
      subjectId.value = subjects.value[0].subjectId
    }
  } catch {
    subjects.value = []
  }
  await loadPlaylist()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
  stopSpeech()
  clearSleepTimer()
})
</script>

<style scoped lang="scss">
.audio-page {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}

.audio-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--el-bg-color, #fff);
  border-bottom: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.nav-inner {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 28px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.nav-left,
.nav-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.nav-left h1 {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
  color: var(--el-text-color-primary, #1a1a2e);
}

.phase-pill {
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--el-fill-color-lighter, #eef2f6);
  color: var(--el-text-color-secondary, #64748b);

  &.playing {
    background: rgba(79, 110, 247, 0.14);
    color: #4f63f0;
  }

  &.pause {
    background: rgba(245, 158, 11, 0.14);
    color: #d97706;
  }
}

.sleep-chip {
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  padding: 4px 12px;
  border-radius: 999px;
  background: rgba(139, 92, 246, 0.12);
  color: #6d28d9;
}

.page-body {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 22px 28px 56px;
}

.audio-workbench {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) clamp(320px, 28vw, 420px);
  gap: 20px;
  align-items: start;
}

.player-card,
.playlist-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 18px;
  padding: 24px 28px;
  box-shadow: 0 6px 24px rgba(15, 23, 42, 0.04);
}

.player-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.track-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 13.5px;
  color: var(--el-text-color-secondary, #6b7280);

  strong { color: var(--el-text-color-primary, #1a1a2e); }
}

.track-id {
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--el-fill-color-lighter, #f3f4f6);
}

.phase-badge {
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 10px;
  border-radius: 999px;

  &.front { background: rgba(79, 110, 247, 0.14); color: #4f63f0; }
  &.pause { background: rgba(245, 158, 11, 0.16); color: #d97706; }
  &.back { background: rgba(16, 185, 129, 0.14); color: #059669; }
}

.wave-bars {
  display: flex;
  align-items: flex-end;
  gap: 3px;
  height: 20px;

  span {
    width: 3px;
    height: 6px;
    border-radius: 999px;
    background: #cbd5e1;
    transition: height 0.2s ease, background 0.2s ease;
  }

  &.active span {
    background: linear-gradient(180deg, #4f6ef7, #8b5cf6);
    animation: waveBounce 0.9s ease-in-out infinite alternate;

    &:nth-child(2) { animation-delay: 0.15s; }
    &:nth-child(3) { animation-delay: 0.3s; }
    &:nth-child(4) { animation-delay: 0.45s; }
    &:nth-child(5) { animation-delay: 0.2s; }
  }
}

@keyframes waveBounce {
  from { height: 5px; }
  to { height: 20px; }
}

.playlist-progress {
  margin-bottom: 22px;
}

.speech-stage {
  min-height: 220px;
  padding: 22px 24px;
  border-radius: 14px;
  background: var(--el-fill-color-lighter, #f8f9fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
  margin-bottom: 22px;
}

.speech-label {
  display: inline-block;
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 6px;
  margin-bottom: 10px;

  &.q { background: rgba(79, 110, 247, 0.14); color: #4f63f0; }
  &.a { background: rgba(16, 185, 129, 0.14); color: #059669; }
}

.speech-front {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.65;
  color: var(--el-text-color-primary, #1a1a2e);
}

.pause-bar {
  margin-top: 16px;
  padding: 12px 14px;
  border-radius: 10px;
  background: rgba(245, 158, 11, 0.09);

  .pause-bar-text {
    font-size: 12.5px;
    font-weight: 600;
    color: #b45309;
    margin-bottom: 8px;
  }
}

.answer-toggle-row {
  margin-top: 18px;
}

.toggle-answer-btn {
  padding: 6px 14px;
  border-radius: 999px;
  border: 1px solid var(--el-color-primary-light-5, #a5b4fc);
  background: var(--el-bg-color, #fff);
  color: var(--el-color-primary, #4f63f0);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;

  &:hover {
    background: var(--el-color-primary-light-9, #eef1ff);
  }
}

.speech-back {
  margin-top: 14px;
  padding: 16px 18px;
  border-radius: 12px;
  background: var(--el-bg-color, #fff);
  border-left: 4px solid #10b981;

  .back-text {
    font-size: 15px;
    line-height: 1.75;
    color: var(--el-text-color-primary, #1f2937);
    white-space: pre-wrap;
  }
}

.transport-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 14px;
  margin-bottom: 22px;
}

.play-main-btn {
  height: 48px;
  padding: 0 28px;
  border-radius: 999px;
  border: none;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  color: #fff;
  font-size: 15px;
  font-weight: 700;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  box-shadow: 0 6px 18px rgba(79, 110, 247, 0.3);
  transition: transform 0.16s ease, box-shadow 0.16s ease;

  .play-icon { font-size: 20px; }

  &:hover {
    transform: translateY(-1px);
    box-shadow: 0 10px 24px rgba(79, 110, 247, 0.38);
  }

  &.playing {
    background: linear-gradient(135deg, #f59e0b 0%, #ea580c 100%);
    box-shadow: 0 6px 18px rgba(245, 158, 11, 0.32);
  }
}

.settings-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.setting-tile {
  padding: 10px 12px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
  display: flex;
  flex-direction: column;
  gap: 6px;

  label {
    font-size: 11.5px;
    font-weight: 600;
    color: var(--el-text-color-secondary, #6b7280);
  }
}

.shortcut-hint {
  margin-top: 14px;
  text-align: center;
  font-size: 12px;
  color: var(--el-text-color-secondary, #8c93a3);

  kbd {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    font-size: 11px;
    padding: 1px 5px;
    border-radius: 4px;
    border: 1px solid var(--el-border-color, #d1d5db);
    background: var(--el-fill-color-lighter, #f3f4f6);
    color: var(--el-text-color-primary, #374151);
  }
}

.playlist-card {
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.panel-head,
.queue-header {
  display: flex;
  justify-content: space-between;
  align-items: center;

  .panel-title,
  .queue-title {
    font-size: 14.5px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1f2937);
  }
}

.playlist-config {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--el-border-color-extra-light, #edf0f7);

  .config-row {
    display: flex;
    gap: 8px;
  }
}

.queue-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 440px;
  overflow-y: auto;
  padding-right: 4px;
}

.queue-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: var(--el-fill-color-lighter, #f7f8fc);
  color: var(--el-text-color-regular, #374151);
  cursor: pointer;
  text-align: left;
  transition: all 0.15s ease;

  &:hover {
    border-color: #a5b4fc;
    background: var(--el-color-primary-light-9, #eef1ff);
  }

  &.active {
    border-color: #4f6ef7;
    background: var(--el-color-primary-light-9, #eef1ff);
    color: #4f63f0;
    font-weight: 600;
  }
}

.q-num {
  width: 24px;
  height: 24px;
  border-radius: 7px;
  background: var(--el-bg-color, #fff);
  font-size: 11.5px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.q-text {
  flex: 1;
  min-width: 0;
  font-size: 12.5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.q-playing-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #4f6ef7;
  flex-shrink: 0;
  animation: pulseDot 1s ease-in-out infinite alternate;
}

@keyframes pulseDot {
  from { opacity: 0.4; transform: scale(0.8); }
  to { opacity: 1; transform: scale(1.2); }
}

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

@media (max-width: 1020px) {
  .audio-workbench { grid-template-columns: 1fr; }
  .settings-grid { grid-template-columns: repeat(2, 1fr); }
}

@media (max-width: 640px) {
  .nav-inner, .page-body { padding-left: 12px; padding-right: 12px; }
  .speech-front { font-size: 18px; }
}
</style>
