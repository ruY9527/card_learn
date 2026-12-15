<template>
  <el-drawer
    :model-value="modelValue"
    :title="drawerTitle"
    size="520px"
    destroy-on-close
    @update:model-value="handleVisibleChange"
  >
    <div class="ai-drawer-body">
      <!-- 深入讲解 / 易混对比 -->
      <template v-if="action === 'explain' || action === 'compare'">
        <div v-if="loading" class="ai-loading">
          <el-icon class="is-loading"><Loading /></el-icon>
          <span>AI 正在生成，请稍候…</span>
        </div>
        <el-alert v-else-if="errorMessage" type="error" :closable="false" :title="errorMessage" />
        <template v-else-if="result">
          <div class="ai-result-meta">
            <el-tag v-if="result.cacheHit" type="success" size="small">全站缓存命中</el-tag>
            <span class="model-name">模型：{{ result.modelName || '-' }}</span>
            <el-button
              v-if="isAdmin"
              link
              type="primary"
              size="small"
              :loading="loading"
              @click="loadResult(true)"
            >
              强制刷新
            </el-button>
          </div>
          <div
            v-if="action === 'compare' && result.relatedCardIds && result.relatedCardIds.length > 0"
            class="related-tags"
          >
            <span>对比卡片：</span>
            <el-tag v-for="id in result.relatedCardIds" :key="id" size="small" style="margin-right: 6px">
              #{{ id }}
            </el-tag>
          </div>
          <div class="markdown-body" v-html="renderSafeMarkdown(result.resultMarkdown)"></div>
        </template>
        <el-empty v-else description="暂无结果" />
      </template>

      <!-- 费曼自测 -->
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
            <el-button
              type="primary"
              :loading="loading"
              :disabled="feynmanAnswer.trim().length < 10"
              @click="handleSubmitFeynman"
            >
              提交 AI 批改
            </el-button>
          </div>
        </div>

        <template v-if="feynmanResult">
          <el-divider content-position="left">AI 批改结果</el-divider>
          <div class="score-bars">
            <div class="score-row">
              <span class="score-label">综合评分</span>
              <el-progress :percentage="feynmanResult.score" :stroke-width="12" :color="scoreColor(feynmanResult.score)" />
            </div>
            <div class="score-row">
              <span class="score-label">准确性</span>
              <el-progress :percentage="feynmanResult.accuracyScore" :stroke-width="12" :color="scoreColor(feynmanResult.accuracyScore)" />
            </div>
            <div class="score-row">
              <span class="score-label">完整性</span>
              <el-progress :percentage="feynmanResult.completenessScore" :stroke-width="12" :color="scoreColor(feynmanResult.completenessScore)" />
            </div>
          </div>
          <div class="adopt-row">
            <span>AI 建议掌握度：</span>
            <el-tag :type="statusTagType(feynmanResult.suggestedStatus)" size="small" effect="dark">
              {{ statusLabel(feynmanResult.suggestedStatus) }}
            </el-tag>
            <el-button type="success" size="small" @click="handleAdopt">
              一键采纳并评定
            </el-button>
          </div>
          <div class="markdown-body" v-html="renderSafeMarkdown(feynmanResult.feedbackMarkdown)"></div>
        </template>

        <template v-if="history.length > 0">
          <el-divider content-position="left">历史自测记录</el-divider>
          <div class="history-list">
            <div class="history-item" v-for="item in history" :key="item.id">
              <div class="history-head">
                <span class="history-score">综合 {{ item.score }} 分</span>
                <span class="history-meta">准确性 {{ item.accuracyScore }} · 完整性 {{ item.completenessScore }}</span>
                <span class="history-time">{{ item.createTime }}</span>
              </div>
              <div class="history-answer">{{ item.userAnswer }}</div>
            </div>
          </div>
        </template>
      </template>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { Loading } from '@element-plus/icons-vue'
import {
  explainCard,
  compareCard,
  submitFeynman,
  getFeynmanHistory
} from '@/api/ai'
import type { AiCompanionVO, FeynmanRecordVO } from '@/api/ai'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import { useUserStore } from '@/store/user'

type AiAction = 'explain' | 'compare' | 'feynman'

const props = defineProps<{
  modelValue: boolean
  cardId: number | null
  action: AiAction
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'adopt-status', status: number): void
}>()

const userStore = useUserStore()
const isAdmin = computed(() => userStore.isAdmin)

const loading = ref(false)
const errorMessage = ref('')
const result = ref<AiCompanionVO | null>(null)
const feynmanAnswer = ref('')
const feynmanResult = ref<FeynmanRecordVO | null>(null)
const history = ref<FeynmanRecordVO[]>([])

const drawerTitle = computed(() => {
  if (props.action === 'explain') return 'AI 深入讲解'
  if (props.action === 'compare') return 'AI 易混对比'
  return '费曼自测'
})

const handleVisibleChange = (value: boolean) => {
  emit('update:modelValue', value)
}

const loadResult = async (forceRefresh = false) => {
  if (!props.cardId) return
  loading.value = true
  errorMessage.value = ''
  result.value = null
  try {
    const res =
      props.action === 'explain'
        ? await explainCard({ cardId: props.cardId, forceRefresh })
        : await compareCard({ cardId: props.cardId })
    result.value = res.data
  } catch {
    errorMessage.value = 'AI 生成失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

const loadHistory = async () => {
  if (!props.cardId) return
  try {
    const res = await getFeynmanHistory(props.cardId, 10)
    history.value = res.data || []
  } catch {
    history.value = []
  }
}

const handleSubmitFeynman = async () => {
  if (!props.cardId) return
  loading.value = true
  try {
    const res = await submitFeynman({
      cardId: props.cardId,
      userAnswer: feynmanAnswer.value.trim()
    })
    feynmanResult.value = res.data
    history.value = [res.data].concat(history.value)
    feynmanAnswer.value = ''
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}

const handleAdopt = () => {
  if (!feynmanResult.value) return
  emit('adopt-status', feynmanResult.value.suggestedStatus)
  emit('update:modelValue', false)
}

const scoreColor = (score: number): string => {
  if (score >= 80) return '#67c23a'
  if (score >= 60) return '#e6a23c'
  return '#f56c6c'
}

const statusLabel = (status: number): string => {
  if (status === 2) return '掌握'
  if (status === 1) return '模糊'
  return '不熟'
}

const statusTagType = (status: number): 'success' | 'warning' | 'danger' => {
  if (status === 2) return 'success'
  if (status === 1) return 'warning'
  return 'danger'
}

const resetState = () => {
  errorMessage.value = ''
  result.value = null
  feynmanResult.value = null
  history.value = []
  feynmanAnswer.value = ''
}

watch(
  () => [props.modelValue, props.action, props.cardId],
  () => {
    if (!props.modelValue) return
    resetState()
    if (!props.cardId) return
    if (props.action === 'feynman') {
      loadHistory()
    } else {
      loadResult(false)
    }
  }
)
</script>

<style scoped lang="scss">
.ai-drawer-body {
  .ai-loading {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 40px 0;
    color: #606266;
    justify-content: center;
  }

  .ai-result-meta {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 12px;

    .model-name {
      font-size: 12px;
      color: #909399;
    }
  }

  .related-tags {
    font-size: 12px;
    color: #909399;
    margin-bottom: 12px;
  }

  .markdown-body {
    line-height: 1.8;
    word-break: break-word;
    font-size: 14px;
    color: #303133;

    :deep(h2) {
      font-size: 16px;
      margin: 16px 0 8px;
      padding-left: 8px;
      border-left: 3px solid #4f63f0;
    }

    :deep(table) {
      border-collapse: collapse;
      width: 100%;
      margin: 10px 0;

      th,
      td {
        border: 1px solid #dcdfe6;
        padding: 6px 10px;
        font-size: 13px;
      }

      th {
        background: #f5f7fa;
      }
    }
  }

  .feynman-form {
    .feynman-label {
      font-size: 13px;
      color: #606266;
      margin-bottom: 8px;
    }

    .feynman-actions {
      margin-top: 12px;
      display: flex;
      justify-content: flex-end;
    }
  }

  .score-bars {
    .score-row {
      display: flex;
      align-items: center;
      gap: 12px;
      margin-bottom: 10px;

      .score-label {
        width: 64px;
        flex-shrink: 0;
        font-size: 13px;
        color: #606266;
      }

      .el-progress {
        flex: 1;
      }
    }
  }

  .adopt-row {
    display: flex;
    align-items: center;
    gap: 10px;
    margin: 14px 0;
    font-size: 13px;
    color: #606266;
  }

  .history-list {
    .history-item {
      padding: 10px 12px;
      border-radius: 8px;
      background: #fafafa;
      margin-bottom: 10px;

      .history-head {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: 10px;
        font-size: 12px;
        color: #909399;

        .history-score {
          color: #4f63f0;
          font-weight: 600;
        }

        .history-time {
          margin-left: auto;
        }
      }

      .history-answer {
        margin-top: 6px;
        font-size: 13px;
        color: #606266;
        line-height: 1.6;
      }
    }
  }
}
</style>
