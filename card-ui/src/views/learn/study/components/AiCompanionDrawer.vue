<template>
  <div>
    <!-- AI 伴学工具条（翻转到背面且 AI 已开启时显示） -->
    <div class="ai-companion-bar" v-if="showToolbar && cardId">
      <div class="ai-companion-actions">
        <button class="ai-companion-btn" @click="openAction('explain')">
          <span class="ai-dot"></span><span>深入讲解</span>
        </button>
        <button class="ai-companion-btn" @click="openAction('compare')">
          <span class="ai-dot"></span><span>易混对比</span>
        </button>
        <button class="ai-companion-btn" @click="openAction('feynman')">
          <span class="ai-dot"></span><span>费曼自测</span>
        </button>
        <button class="ai-companion-btn" @click="openAction('tutor')">
          <span class="ai-dot"></span><span>多轮追问</span>
        </button>
      </div>
      <span class="ai-quota" v-if="aiQuota">
        {{ aiQuota.dailyQuota <= 0 ? '今日 AI 不限次' : `今日剩余 ${aiQuota.remainingToday} / ${aiQuota.dailyQuota} 次` }}
      </span>
    </div>

    <!-- AI 深入讲解 / 易混对比 / 费曼批改抽屉 -->
    <el-drawer
      :model-value="modelValue"
      :title="drawerTitle"
      size="520px"
      destroy-on-close
      @update:model-value="emit('update:modelValue', $event)"
    >
      <div class="ai-drawer-body" :class="{ 'is-tutor': action === 'tutor' }">
        <TutorChatPanel v-if="action === 'tutor'" :card-id="cardId" @jump-card="emit('jump-card', $event)" />
        <template v-else-if="action === 'explain' || action === 'compare'">
          <div v-if="loading" class="ai-loading">
            <el-icon class="is-loading"><Loading /></el-icon>
            <span>AI 正在生成，请稍候…</span>
          </div>
          <el-alert v-else-if="errorMessage" type="error" :closable="false" :title="errorMessage" />
          <template v-else-if="result">
            <div class="ai-result-meta">
              <el-tag v-if="result.cacheHit" type="success" size="small">全站缓存命中</el-tag>
              <span class="model-name">模型：{{ result.modelName || '-' }}</span>
              <el-button v-if="isAdmin" link type="primary" size="small" :loading="loading" @click="loadResult(true)">
                强制刷新
              </el-button>
            </div>
            <div v-if="result.ragSources && result.ragSources.length > 0" class="rag-tags">
              <span>引用来源：</span>
              <el-tag v-for="(src, i) in result.ragSources" :key="i" size="small" type="info" style="margin-right: 6px">
                #{{ src.cardId }} {{ src.frontTitle }}（{{ src.relationType }}）
              </el-tag>
            </div>
            <div v-if="action === 'compare' && result.relatedCardIds && result.relatedCardIds.length > 0" class="related-tags">
              <span>对比卡片：</span>
              <el-tag v-for="id in result.relatedCardIds" :key="id" size="small" style="margin-right: 6px">#{{ id }}</el-tag>
            </div>
            <div class="markdown-body" v-html="renderSafeMarkdown(result.resultMarkdown)"></div>
          </template>
          <el-empty v-else description="暂无结果" />
        </template>

        <template v-else>
          <div class="feynman-form">
            <div class="feynman-label">用你自己的话复述这个知识点（10-1000 字）</div>
            <el-input
              v-model="feynmanAnswer"
              type="textarea"
              :rows="5"
              maxlength="1000"
              show-word-limit
              placeholder="不看答案，尝试用自己的语言把原理讲清楚…"
            />
            <div class="feynman-actions">
              <el-button type="primary" :loading="loading" :disabled="feynmanAnswer.trim().length < 10" @click="handleSubmitFeynman">
                提交 AI 批改
              </el-button>
            </div>
          </div>
          <template v-if="feynmanResult">
            <el-divider content-position="left">AI 批改结果</el-divider>
            <div class="score-row">
              <span class="score-label">综合评分</span>
              <el-progress :percentage="feynmanResult.score" :stroke-width="12" :color="scoreColor(feynmanResult.score)" />
            </div>
            <div class="adopt-row">
              <span>AI 建议掌握度：</span>
              <el-tag :type="statusTagType(feynmanResult.suggestedStatus)" size="small" effect="dark">
                {{ statusLabel(feynmanResult.suggestedStatus) }}
              </el-tag>
              <el-button type="success" size="small" @click="handleAdopt">一键采纳并评定</el-button>
            </div>
            <div class="markdown-body" v-html="renderSafeMarkdown(feynmanResult.feedbackMarkdown)"></div>
          </template>
        </template>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { Loading } from '@element-plus/icons-vue'
import { explainCard, compareCard, submitFeynman } from '@/api/ai'
import type { AiCompanionVO, AiQuotaVO, FeynmanRecordVO } from '@/api/ai'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import { useUserStore } from '@/store/user'
import TutorChatPanel from './TutorChatPanel.vue'

type AiAction = 'explain' | 'compare' | 'feynman' | 'tutor'

const props = defineProps<{
  modelValue: boolean
  cardId: number | null
  action: AiAction
  showToolbar: boolean
  aiQuota: AiQuotaVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'open-action', action: AiAction): void
  (e: 'adopt-status', status: number): void
  (e: 'jump-card', cardId: number): void
}>()

const userStore = useUserStore()
const isAdmin = computed(() => userStore.isAdmin)
const loading = ref(false)
const errorMessage = ref('')
const result = ref<AiCompanionVO | null>(null)
const feynmanAnswer = ref('')
const feynmanResult = ref<FeynmanRecordVO | null>(null)

const drawerTitle = computed(() => props.action === 'explain' ? 'AI 深入讲解'
  : props.action === 'compare' ? 'AI 易混对比' : props.action === 'tutor' ? '多轮苏格拉底私教' : '费曼自测')
const openAction = (action: AiAction) => emit('open-action', action)

const loadResult = async (forceRefresh = false) => {
  if (!props.cardId) return
  loading.value = true
  errorMessage.value = ''
  result.value = null
  try {
    const res = props.action === 'explain'
      ? await explainCard({ cardId: props.cardId, forceRefresh })
      : await compareCard({ cardId: props.cardId })
    result.value = res.data
  } catch {
    errorMessage.value = 'AI 生成失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

const handleSubmitFeynman = async () => {
  if (!props.cardId) return
  loading.value = true
  try {
    const res = await submitFeynman({ cardId: props.cardId, userAnswer: feynmanAnswer.value.trim() })
    feynmanResult.value = res.data
    feynmanAnswer.value = ''
  } finally {
    loading.value = false
  }
}

const handleAdopt = () => {
  if (!feynmanResult.value) return
  emit('adopt-status', feynmanResult.value.suggestedStatus)
  emit('update:modelValue', false)
}

const scoreColor = (score: number): string => score >= 80 ? '#67c23a' : score >= 60 ? '#e6a23c' : '#f56c6c'
const statusLabel = (status: number): string => status === 2 ? '掌握' : status === 1 ? '模糊' : '不熟'
const statusTagType = (status: number): 'success' | 'warning' | 'danger' => status === 2 ? 'success' : status === 1 ? 'warning' : 'danger'

watch(
  () => [props.modelValue, props.action, props.cardId],
  () => {
    if (!props.modelValue || !props.cardId) return
    errorMessage.value = ''
    result.value = null
    feynmanResult.value = null
    feynmanAnswer.value = ''
    if (props.action === 'explain' || props.action === 'compare') loadResult(false)
  }
)
</script>

<style scoped lang="scss">
.ai-companion-bar {
  max-width: 600px;
  margin: 0 auto 8px;
  padding: 0 32px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;

  .ai-companion-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }

  .ai-companion-btn {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 8px 14px;
    border-radius: 999px;
    border: 1px solid #d9def0;
    background: #fff;
    color: #4f63f0;
    font-size: 13px;
    font-weight: 500;
    cursor: pointer;
    transition: all 0.2s ease;

    &:hover { background: #eef1ff; border-color: #4f63f0; }
    .ai-dot { width: 6px; height: 6px; border-radius: 50%; background: #4f63f0; }
  }

  .ai-quota { font-size: 12px; color: #909399; }
}

.ai-drawer-body {
  &.is-tutor { height: 100%; }
  .ai-loading { display: flex; align-items: center; justify-content: center; gap: 8px; padding: 40px 0; color: #606266; }
  .ai-result-meta { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; .model-name { font-size: 12px; color: #909399; } }
  .rag-tags, .related-tags { font-size: 12px; color: #909399; margin-bottom: 12px; }
  .markdown-body { line-height: 1.8; font-size: 14px; color: #303133; word-break: break-word; }
  .feynman-form { .feynman-label { font-size: 13px; color: #606266; margin-bottom: 8px; } .feynman-actions { margin-top: 12px; display: flex; justify-content: flex-end; } }
  .score-row { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; .score-label { width: 64px; flex-shrink: 0; font-size: 13px; color: #606266; } .el-progress { flex: 1; } }
  .adopt-row { display: flex; align-items: center; gap: 10px; margin: 14px 0; font-size: 13px; color: #606266; }
}
</style>
