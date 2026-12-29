<template>
  <div class="tutor-panel">
    <div class="tutor-toolbar">
      <el-select v-model="activeSessionId" placeholder="选择私教会话" size="small" style="flex: 1" @change="loadMessages">
        <el-option v-for="s in sessions" :key="s.sessionId" :label="s.title" :value="s.sessionId" />
      </el-select>
      <el-select v-model="newSessionMode" size="small" style="width: 108px">
        <el-option label="苏格拉底" value="SOCRATIC" />
        <el-option label="直接答疑" value="QA" />
        <el-option label="举例讲解" value="EXAMPLE" />
      </el-select>
      <el-button size="small" type="primary" @click="handleCreateSession">新建</el-button>
      <el-button v-if="activeSessionId" size="small" type="danger" plain @click="handleDeleteSession">清空</el-button>
    </div>

    <div v-if="degradeTip" class="tutor-degrade">
      <el-alert type="warning" :closable="false" :title="degradeTip" show-icon />
    </div>

    <div ref="scrollRef" class="tutor-messages">
      <el-empty v-if="!activeSessionId" description="点击「新建」开启多轮苏格拉底私教" :image-size="60" />
      <template v-else>
        <div v-for="m in messages" :key="m.messageId" class="tutor-msg" :class="m.role === 'user' ? 'is-user' : 'is-assistant'">
          <div class="tutor-role">{{ m.role === 'user' ? '我' : 'AI 私教' }}</div>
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
          <div class="tutor-role">AI 私教</div>
          <div class="tutor-bubble tutor-placeholder">正在思考并组织苏格拉底式引导…</div>
        </div>
      </template>
    </div>

    <div v-if="activeSessionId" class="tutor-input">
      <el-input
        v-model="inputText"
        type="textarea"
        :rows="2"
        maxlength="2000"
        placeholder="针对不懂的细节继续追问，例如「为什么从这里开始？能举个数值例子吗？」"
        :disabled="sending"
        @keyup.enter.ctrl="handleSend"
      />
      <div class="tutor-input-ops">
        <span class="tutor-hint">仅保留最近 10 轮上下文 · 每次追问消耗 1 次 AI 配额</span>
        <el-button type="primary" size="small" :loading="sending" :disabled="!inputText.trim()" @click="handleSend">
          发送追问
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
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
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import { readStoredStageCode } from '@/utils/stageWorkspace'

const props = defineProps<{ cardId: number | null }>()
const emit = defineEmits<{ (e: 'jump-card', cardId: number): void }>()

const sessions = ref<TutorSessionVO[]>([])
const activeSessionId = ref<number | null>(null)
const messages = ref<TutorMessageVO[]>([])
const inputText = ref('')
const sending = ref(false)
const degradeTip = ref('')
const newSessionMode = ref('SOCRATIC')
const scrollRef = ref<HTMLElement | null>(null)

const scrollToBottom = async () => {
  await nextTick()
  if (scrollRef.value) {
    scrollRef.value.scrollTop = scrollRef.value.scrollHeight
  }
}

const loadSessions = async () => {
  try {
    const res = await listTutorSessions()
    sessions.value = res.data || []
    if (sessions.value.length > 0 && !activeSessionId.value) {
      activeSessionId.value = sessions.value[0].sessionId
      await loadMessages()
    }
  } catch {
    sessions.value = []
  }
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

const handleCreateSession = async () => {
  try {
    const res = await createTutorSession({ cardId: props.cardId, mode: newSessionMode.value })
    sessions.value.unshift(res.data)
    activeSessionId.value = res.data.sessionId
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
  degradeTip.value = ''
  try {
    const res = await sendTutorMessage(activeSessionId.value, content, readStoredStageCode() || undefined)
    inputText.value = ''
    messages.value.push(res.data.userMessage, res.data.assistantMessage)
    if (res.data.degraded) {
      degradeTip.value = res.data.degradeReason || 'AI 暂不可用，已降级提示'
    }
    await scrollToBottom()
  } catch {
    degradeTip.value = '追问发送失败，请稍后重试'
  } finally {
    sending.value = false
  }
}

onMounted(() => {
  loadSessions()
})
</script>

<style scoped lang="scss">
.tutor-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 460px;
  gap: 10px;
}
.tutor-toolbar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.tutor-messages {
  flex: 1;
  overflow-y: auto;
  padding: 8px 4px;
  max-height: 52vh;
}
.tutor-msg {
  margin-bottom: 14px;
  &.is-user { text-align: right; .tutor-bubble { background: #eef1ff; text-align: left; } }
  &.is-assistant { text-align: left; .tutor-bubble { background: #f5f7fa; } }
}
.tutor-role { font-size: 11px; color: #909399; margin-bottom: 4px; }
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
</style>
