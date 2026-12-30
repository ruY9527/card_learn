<template>
  <div class="tutor-panel">
    <div class="tutor-toolbar">
      <el-select v-model="activeSessionId" placeholder="选择私教会话" size="small" style="flex: 1; min-width: 130px" @change="handleSessionChange">
        <el-option v-for="s in sessions" :key="s.sessionId" :label="s.title" :value="s.sessionId" />
      </el-select>
      <el-select v-model="newSessionMode" size="small" style="width: 96px">
        <el-option label="苏格拉底" value="SOCRATIC" />
        <el-option label="直接答疑" value="QA" />
        <el-option label="举例讲解" value="EXAMPLE" />
      </el-select>
      <el-button size="small" type="primary" @click="handleCreateSession">新建</el-button>
      <el-button v-if="activeSessionId" size="small" type="danger" plain @click="handleDeleteSession">清空</el-button>
    </div>

    <!-- v7.0 模型切换、L2 记忆摘要与全屏工作台直达 -->
    <div class="tutor-v7-bar">
      <el-select
        v-model="selectedProfileId"
        size="small"
        clearable
        placeholder="默认路由模型"
        style="flex: 1; min-width: 135px"
        @change="handleModelSwitch"
      >
        <el-option
          v-for="m in availableModels"
          :key="m.profileId"
          :label="`${m.profileName} (${m.modelName})`"
          :value="m.profileId"
        />
      </el-select>

      <el-popover v-if="activeSession" placement="bottom" :width="340" trigger="click">
        <template #reference>
          <el-button size="small" plain :type="activeSession.summaryText ? 'success' : 'info'">
            {{ activeSession.summaryText ? 'L2 记忆已启用' : 'L2 记忆' }}
          </el-button>
        </template>
        <div class="summary-popover">
          <div class="summary-title">
            <span>L2 滚动压缩记忆</span>
            <div class="summary-ops">
              <el-button size="small" type="primary" link :loading="summarizing" @click="handleSummarize">
                立即压缩
              </el-button>
              <el-button v-if="activeSession.summaryText" size="small" type="danger" link @click="handleClearSummary">
                清空
              </el-button>
            </div>
          </div>
          <div v-if="activeSession.summaryText" class="summary-body">{{ activeSession.summaryText }}</div>
          <div v-else class="summary-empty">多轮对话超过阈值后将自动压缩早期对话要点，也可随时手动压缩。</div>
        </div>
      </el-popover>

      <el-button size="small" type="primary" plain @click="openFullAiHub">
        全屏多AI台
      </el-button>
    </div>

    <div v-if="degradeTip" class="tutor-degrade">
      <el-alert type="warning" :closable="false" :title="degradeTip" show-icon />
    </div>

    <div ref="scrollRef" class="tutor-messages">
      <el-empty v-if="!activeSessionId" description="点击「新建」开启多轮苏格拉底私教" :image-size="60" />
      <template v-else>
        <div v-for="m in messages" :key="m.messageId" class="tutor-msg" :class="m.role === 'user' ? 'is-user' : 'is-assistant'">
          <div class="tutor-role">
            {{ m.role === 'user' ? '我' : 'AI 私教' }}
            <span v-if="m.role === 'assistant' && m.modelName" class="model-chip">{{ m.modelName }}</span>
          </div>
          <div class="tutor-bubble" v-html="renderSafeMarkdown(m.content)"></div>
          <div v-if="m.ragSources && m.ragSources.length > 0" class="tutor-sources">
            <span>引用：</span>
            <el-tag
              v-for="(src, i) in m.ragSources"
              :key="i"
              size="small"
              type="info"
              class="tutor-source-tag"
              @click="emit('jump-card', src.cardId)"
            >
              #{{ src.cardId }} {{ src.frontTitle }}
            </el-tag>
          </div>
        </div>
        <div v-if="sending" class="tutor-msg is-assistant">
          <div class="tutor-role">AI 私教 · 流式生成中</div>
          <div v-if="streamingText" class="tutor-bubble" v-html="renderSafeMarkdown(streamingText)"></div>
          <div v-else class="tutor-bubble tutor-placeholder">正在思考并组织苏格拉底式引导…</div>
        </div>
      </template>
    </div>

    <div v-if="activeSessionId" class="tutor-input">
      <el-input
        v-model="inputText"
        type="textarea"
        :rows="2"
        maxlength="2000"
        placeholder="针对不懂的细节继续追问，Ctrl + Enter 快速发送"
        :disabled="sending"
        @keyup.enter.ctrl="handleSend"
      />
      <div class="tutor-input-ops">
        <span class="tutor-hint">三层上下文记忆 · 支持中途切模型 · 每次消耗 1 配额</span>
        <el-button type="primary" size="small" :loading="sending" :disabled="!inputText.trim()" @click="handleSend">
          发送追问
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createTutorSession,
  deleteTutorSession,
  listTutorMessages,
  listTutorSessions,
  sendTutorMessage,
  type TutorMessageVO,
  type TutorSessionVO
} from '@/api/tutor'
import {
  clearTutorSessionSummary,
  listAvailableAiModels,
  streamTutorMessage,
  summarizeTutorSession,
  updateTutorSessionSettings,
  type AiModelProfileVO
} from '@/api/aiGateway'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import { readStoredStageCode } from '@/utils/stageWorkspace'

const props = defineProps<{ cardId: number | null }>()
const emit = defineEmits<{ (e: 'jump-card', cardId: number): void }>()
const router = useRouter()

const sessions = ref<TutorSessionVO[]>([])
const activeSessionId = ref<number | null>(null)
const messages = ref<TutorMessageVO[]>([])
const availableModels = ref<AiModelProfileVO[]>([])
const selectedProfileId = ref<number | null>(null)
const inputText = ref('')
const sending = ref(false)
const streamingText = ref('')
const summarizing = ref(false)
const degradeTip = ref('')
const newSessionMode = ref('SOCRATIC')
const scrollRef = ref<HTMLElement | null>(null)

const activeSession = computed(() => sessions.value.find((s) => s.sessionId === activeSessionId.value) || null)

const scrollToBottom = async () => {
  await nextTick()
  if (scrollRef.value) {
    scrollRef.value.scrollTop = scrollRef.value.scrollHeight
  }
}

const loadModels = async () => {
  try {
    const res = await listAvailableAiModels()
    availableModels.value = res.data || []
  } catch {
    availableModels.value = []
  }
}

const syncActiveSessionMeta = () => {
  const s = activeSession.value
  selectedProfileId.value = s?.profileId ?? null
}

const loadSessions = async () => {
  try {
    const res = await listTutorSessions()
    sessions.value = res.data || []
    if (sessions.value.length > 0 && !activeSessionId.value) {
      activeSessionId.value = sessions.value[0].sessionId
      syncActiveSessionMeta()
      await loadMessages()
    }
  } catch {
    sessions.value = []
  }
}

const handleSessionChange = async () => {
  syncActiveSessionMeta()
  await loadMessages()
}

const loadMessages = async () => {
  if (!activeSessionId.value) return
  degradeTip.value = ''
  try {
    const res = await listTutorMessages(activeSessionId.value)
    messages.value = res.data || []
    await scrollToBottom()
  } catch {
    messages.value = []
  }
}

const handleModelSwitch = async (profileId: number | null) => {
  if (!activeSessionId.value) return
  try {
    const res = await updateTutorSessionSettings(activeSessionId.value, { profileId: profileId || 0 })
    const idx = sessions.value.findIndex((s) => s.sessionId === activeSessionId.value)
    if (idx >= 0) sessions.value[idx] = res.data
    ElMessage.success('已切换本会话模型，历史上下文无损保留')
  } catch {
    // 忽略提示
  }
}

const handleSummarize = async () => {
  if (!activeSessionId.value) return
  summarizing.value = true
  try {
    const res = await summarizeTutorSession(activeSessionId.value)
    const idx = sessions.value.findIndex((s) => s.sessionId === activeSessionId.value)
    if (idx >= 0) sessions.value[idx] = res.data
    ElMessage.success('L2 上下文记忆摘要已更新')
  } finally {
    summarizing.value = false
  }
}

const handleClearSummary = async () => {
  if (!activeSessionId.value) return
  const res = await clearTutorSessionSummary(activeSessionId.value)
  const idx = sessions.value.findIndex((s) => s.sessionId === activeSessionId.value)
  if (idx >= 0) sessions.value[idx] = res.data
  ElMessage.success('已清空 L2 摘要记忆')
}

const handleCreateSession = async () => {
  try {
    const res = await createTutorSession({
      cardId: props.cardId,
      mode: newSessionMode.value,
      profileId: selectedProfileId.value
    })
    sessions.value.unshift(res.data)
    activeSessionId.value = res.data.sessionId
    syncActiveSessionMeta()
    messages.value = []
    degradeTip.value = ''
    ElMessage.success('私教会话已创建')
  } catch {
    ElMessage.error('创建会话失败，请稍后重试')
  }
}

const handleDeleteSession = async () => {
  if (!activeSessionId.value) return
  try {
    await ElMessageBox.confirm('确定清空当前私教会话及全部消息？', '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteTutorSession(activeSessionId.value)
    sessions.value = sessions.value.filter((s) => s.sessionId !== activeSessionId.value)
    activeSessionId.value = sessions.value.length > 0 ? sessions.value[0].sessionId : null
    syncActiveSessionMeta()
    messages.value = []
    degradeTip.value = ''
    if (activeSessionId.value) await loadMessages()
    ElMessage.success('会话已清空')
  } catch {
    ElMessage.error('清空会话失败')
  }
}

const handleSend = async () => {
  const content = inputText.value.trim()
  if (!content || !activeSessionId.value || sending.value) return
  sending.value = true
  streamingText.value = ''
  degradeTip.value = ''
  const sessionId = activeSessionId.value
  const stageCode = readStoredStageCode() || undefined
  inputText.value = ''

  let finishedViaStream = false
  try {
    await streamTutorMessage(
      sessionId,
      { content, stageCode, profileId: selectedProfileId.value, useRag: true },
      {
        onDelta: (chunk) => {
          streamingText.value += chunk
          scrollToBottom()
        },
        onDone: (reply) => {
          finishedViaStream = true
          messages.value.push(reply.userMessage, reply.assistantMessage)
          if (reply.degraded) {
            degradeTip.value = reply.degradeReason || 'AI 暂不可用，已降级提示'
          }
          if (reply.summaryText && activeSession.value) {
            activeSession.value.summaryText = reply.summaryText
          }
          scrollToBottom()
        },
        onError: (msg) => {
          degradeTip.value = msg
        }
      }
    )
    if (!finishedViaStream && !degradeTip.value) {
      await loadMessages()
    }
  } catch {
    // 降级到同步 JSON 接口兜底
    try {
      const res = await sendTutorMessage(sessionId, content, stageCode, selectedProfileId.value, true)
      messages.value.push(res.data.userMessage, res.data.assistantMessage)
      if (res.data.degraded) {
        degradeTip.value = res.data.degradeReason || 'AI 暂不可用，已降级提示'
      }
      await scrollToBottom()
    } catch {
      degradeTip.value = '追问发送失败，请稍后重试'
    }
  } finally {
    sending.value = false
    streamingText.value = ''
  }
}

const openFullAiHub = () => {
  router.push({ path: '/learn/ai-hub', query: props.cardId ? { cardId: String(props.cardId) } : {} })
}

onMounted(() => {
  loadModels()
  loadSessions()
})
</script>

<style scoped lang="scss">
.tutor-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 460px;
  gap: 8px;
}
.tutor-toolbar { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.tutor-v7-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  padding-bottom: 6px;
  border-bottom: 1px dashed #e2e8f0;
}
.tutor-messages {
  flex: 1;
  overflow-y: auto;
  padding: 8px 4px;
  max-height: 50vh;
}
.tutor-msg {
  margin-bottom: 14px;
  &.is-user { text-align: right; .tutor-bubble { background: #eef1ff; text-align: left; } }
  &.is-assistant { text-align: left; .tutor-bubble { background: #f5f7fa; } }
}
.tutor-role {
  font-size: 11px;
  color: #909399;
  margin-bottom: 4px;
  display: flex;
  align-items: center;
  gap: 6px;
}
.tutor-msg.is-user .tutor-role {
  justify-content: flex-end;
}
.model-chip {
  padding: 1px 6px;
  border-radius: 10px;
  background: #e0e7ff;
  color: #4338ca;
  font-size: 10px;
}
.tutor-bubble {
  display: inline-block;
  max-width: 92%;
  padding: 10px 12px;
  border-radius: 10px;
  font-size: 14px;
  line-height: 1.7;
  color: #303133;
  word-break: break-word;
  text-align: left;
}
.tutor-placeholder { color: #909399; font-style: italic; }
.tutor-sources { margin-top: 6px; font-size: 11px; color: #909399; }
.tutor-source-tag { cursor: pointer; margin: 2px 4px 2px 0; }
.tutor-input {
  border-top: 1px solid #ebeef5;
  padding-top: 10px;
  .tutor-input-ops { display: flex; align-items: center; justify-content: space-between; margin-top: 8px; }
  .tutor-hint { font-size: 11px; color: #909399; }
}
.summary-popover {
  .summary-title {
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-weight: 600;
    margin-bottom: 8px;
  }
  .summary-body {
    font-size: 12px;
    line-height: 1.65;
    color: #334155;
    white-space: pre-wrap;
    max-height: 220px;
    overflow-y: auto;
  }
  .summary-empty {
    font-size: 12px;
    color: #94a3b8;
    line-height: 1.6;
  }
}
</style>
