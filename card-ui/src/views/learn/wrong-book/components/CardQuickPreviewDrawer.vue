<template>
  <el-drawer
    :model-value="visible"
    :title="drawerTitle"
    size="520px"
    @update:model-value="emit('update:visible', $event)"
  >
    <div v-if="current" class="preview-wrap">
      <div class="preview-meta">
        <el-tag size="small" type="info">{{ current.subjectName || '知识点' }}</el-tag>
        <el-tag v-if="mode === 'wrong'" size="small" type="warning">连续失败 {{ current.failStreak || 0 }} 次</el-tag>
        <span class="preview-index">{{ index + 1 }} / {{ items.length }}</span>
      </div>

      <el-card shadow="never" class="preview-card">
        <div class="section-label">题目 / 正面</div>
        <div class="markdown-body" v-html="renderSafeMarkdown(current.frontContent)" />
      </el-card>

      <el-card shadow="never" class="preview-card answer-card">
        <div class="answer-head">
          <span class="section-label">参考答案 / 反面</span>
          <el-button link type="primary" size="small" @click="showAnswer = !showAnswer">
            {{ showAnswer ? '遮挡自测' : '显示答案' }}
          </el-button>
        </div>
        <div v-if="showAnswer" class="markdown-body" v-html="renderSafeMarkdown(current.backContent || '（暂无参考答案）')" />
        <div v-else class="masked-hint">答案已遮挡 · 先思考再点击显示</div>
      </el-card>

      <div v-if="mode === 'favorite' && current.remark" class="remark-box">
        个人备注：{{ current.remark }}
      </div>

      <div class="preview-actions">
        <el-button :disabled="index <= 0" @click="emit('navigate', index - 1)">上一张</el-button>
        <el-button v-if="mode === 'wrong'" type="success" @click="emit('dismiss', current)">已掌握·移出</el-button>
        <el-button v-if="mode === 'favorite'" type="primary" @click="emit('editRemark', current)">编辑备注</el-button>
        <el-button :disabled="index >= items.length - 1" @click="emit('navigate', index + 1)">下一张</el-button>
      </div>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'

export interface PreviewCardItem {
  cardId: number
  subjectName?: string
  frontContent: string
  backContent?: string
  failStreak?: number
  remark?: string
}

const props = defineProps<{
  visible: boolean
  mode: 'wrong' | 'favorite'
  items: PreviewCardItem[]
  index: number
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'navigate', nextIndex: number): void
  (e: 'dismiss', item: PreviewCardItem): void
  (e: 'editRemark', item: PreviewCardItem): void
}>()

const showAnswer = ref(true)
const current = computed(() => props.items[props.index] || null)
const drawerTitle = computed(() => (props.mode === 'wrong' ? '错题速览' : '收藏速览'))

watch(() => props.index, () => { showAnswer.value = true })
</script>

<style scoped lang="scss">
.preview-wrap { display: flex; flex-direction: column; gap: 14px; }
.preview-meta { display: flex; align-items: center; gap: 8px; }
.preview-index { margin-left: auto; font-size: 12px; color: #909399; }
.preview-card { border-radius: 12px; }
.answer-card { background: #fafbff; }
.answer-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.section-label { font-size: 12px; font-weight: 600; color: #4f63f0; margin-bottom: 6px; }
.masked-hint { padding: 16px 0; text-align: center; font-size: 13px; color: #909399; font-style: italic; }
.remark-box { font-size: 13px; color: #606266; padding: 10px 12px; background: #f4f4f5; border-radius: 8px; }
.preview-actions { display: flex; justify-content: space-between; gap: 8px; margin-top: 8px; }
</style>
