<template>
  <div class="audio-page">
    <div class="subpage-header">
      <el-button link @click="$router.push('/learn/home')">返回学习中心</el-button>
      <h2>通勤语音听背（TTS）</h2>
      <div class="header-ops">
        <el-input-number v-model="subjectId" :min="1" size="small" placeholder="科目ID" style="width: 120px" />
        <el-select v-model="rate" size="small" style="width: 96px">
          <el-option label="0.75x" :value="0.75" />
          <el-option label="0.8x" :value="0.8" />
          <el-option label="1.0x" :value="1.0" />
          <el-option label="1.25x" :value="1.25" />
          <el-option label="1.5x" :value="1.5" />
        </el-select>
        <el-button type="primary" size="small" @click="loadPlaylist">加载播单</el-button>
      </div>
    </div>

    <el-card v-loading="loading" style="margin-bottom: 16px">
      <template v-if="current">
        <div class="player-meta">
          <span>第 {{ currentIndex + 1 }} / {{ playlist.length }} 张</span>
          <el-tag size="small">{{ phase === 'front' ? '朗读题目' : phase === 'pause' ? '思考停顿' : '朗读答案' }}</el-tag>
        </div>
        <div class="speech-front">{{ current.frontSpeech }}</div>
        <div v-if="phase === 'back'" class="speech-back">{{ current.backSpeech }}</div>
        <div class="controls">
          <el-button @click="prev">上一张</el-button>
          <el-button type="primary" @click="togglePlay">{{ playing ? '暂停' : '开始听背' }}</el-button>
          <el-button @click="next">下一张</el-button>
        </div>
      </template>
      <el-empty v-else description="暂无可朗读卡片，请点击「加载播单」" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/api/request'
import { AUDIO_RATE_STORAGE_KEY, normalizeAudioRate } from '@/utils/focusTimer'

interface AudioItem {
  cardId: number
  frontSpeech: string
  backSpeech: string
  pauseSeconds: number
}

const loading = ref(false)
const subjectId = ref<number>(1)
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
let pauseTimer: number | null = null

const current = computed(() => playlist.value[currentIndex.value] || null)

const stopSpeech = () => {
  if (pauseTimer !== null) {
    window.clearTimeout(pauseTimer)
    pauseTimer = null
  }
  if ('speechSynthesis' in window) {
    window.speechSynthesis.cancel()
  }
}

const speakText = (text: string, onEnd: () => void) => {
  if (!('speechSynthesis' in window)) {
    ElMessage.warning('当前浏览器不支持原生语音朗读')
    playing.value = false
    return
  }
  const utter = new SpeechSynthesisUtterance(text)
  utter.lang = 'zh-CN'
  utter.rate = rate.value
  utter.onend = () => {
    if (playing.value) onEnd()
  }
  window.speechSynthesis.speak(utter)
}

const playCurrent = () => {
  stopSpeech()
  if (!current.value || !playing.value) return
  phase.value = 'front'
  speakText(current.value.frontSpeech, () => {
    phase.value = 'pause'
    pauseTimer = window.setTimeout(() => {
      if (!playing.value || !current.value) return
      phase.value = 'back'
      speakText(current.value.backSpeech || '无解析内容', () => {
        if (currentIndex.value < playlist.value.length - 1) {
          currentIndex.value++
          playCurrent()
        } else {
          playing.value = false
          ElMessage.success('本轮听背已完成')
        }
      })
    }, (current.value.pauseSeconds || 5) * 1000)
  })
}

const togglePlay = () => {
  playing.value = !playing.value
  if (playing.value) playCurrent()
  else stopSpeech()
}

const prev = () => {
  if (currentIndex.value > 0) {
    currentIndex.value--
    if (playing.value) playCurrent()
  }
}

const next = () => {
  if (currentIndex.value < playlist.value.length - 1) {
    currentIndex.value++
    if (playing.value) playCurrent()
  }
}

const loadPlaylist = async () => {
  loading.value = true
  try {
    const res = await request.get<any, { data: AudioItem[] }>('/learning/audio-playlist', {
      params: { subjectId: subjectId.value, limit: 20 }
    })
    playlist.value = res.data || []
    currentIndex.value = 0
    phase.value = 'front'
  } finally {
    loading.value = false
  }
}

onMounted(loadPlaylist)
onBeforeUnmount(stopSpeech)
</script>

<style scoped>
.audio-page { padding: 4px 0; }
.subpage-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.header-ops { display: flex; gap: 8px; align-items: center; }
.player-meta { display: flex; justify-content: space-between; margin-bottom: 12px; color: var(--el-text-color-secondary); }
.speech-front { font-size: 18px; font-weight: 600; line-height: 1.6; margin-bottom: 14px; }
.speech-back { font-size: 15px; line-height: 1.6; padding: 12px; background: var(--el-fill-color-light); border-radius: 8px; margin-bottom: 16px; }
.controls { display: flex; gap: 12px; justify-content: center; margin-top: 12px; }
</style>
