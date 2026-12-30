<template>
  <el-dialog
    :model-value="visible"
    title="AI 结合文章/视频扩展资料优化卡片"
    width="860px"
    destroy-on-close
    @update:model-value="emit('update:visible', $event)"
  >
    <div class="optimize-form">
      <div class="hint-row">
        <span class="label">优化侧重：</span>
        <el-tag
          v-for="preset in presets"
          :key="preset"
          class="preset-chip"
          :effect="focusHint === preset ? 'dark' : 'plain'"
          @click="focusHint = preset"
        >
          {{ preset }}
        </el-tag>
      </div>
      <el-input v-model="focusHint" placeholder="可选：自定义优化要求，例如“补充常见考法、精简冗余描述”" />
      <el-input
        v-model="extraUrlsText"
        type="textarea"
        :rows="2"
        placeholder="可选：额外粘贴临时参考的文章或视频 URL（每行一条，最多 5 条；将与本卡已挂载资料一起分析）"
      />
      <div class="action-row">
        <span class="attached-count">已挂载资料：{{ attachedCount }} 条</span>
        <el-button type="primary" :loading="optimizing" @click="runOptimize">
          开始 AI 融合优化
        </el-button>
      </div>
    </div>

    <div v-if="result" class="result-section">
      <el-alert
        v-if="result.degraded"
        :title="result.degradeReason || '已降级输出参考资料摘要建议'"
        type="warning"
        show-icon
        :closable="false"
        style="margin-bottom: 12px"
      />

      <div v-if="result.optimizationNotes?.length" class="notes-box">
        <div class="box-title">本次优化要点</div>
        <ul>
          <li v-for="(note, idx) in result.optimizationNotes" :key="idx">{{ note }}</li>
        </ul>
      </div>

      <div class="diff-grid">
        <div class="diff-col">
          <div class="box-title">原卡片内容</div>
          <div class="sub-label">正面</div>
          <div class="md-box" v-html="renderSafeMarkdown(result.originalFrontContent)" />
          <div class="sub-label">反面</div>
          <div class="md-box" v-html="renderSafeMarkdown(result.originalBackContent)" />
        </div>
        <div class="diff-col optimized">
          <div class="box-title">AI 优化建议</div>
          <div class="sub-label">正面（可微调）</div>
          <el-input v-model="editableFront" type="textarea" :rows="3" />
          <div class="sub-label">反面（可微调）</div>
          <el-input v-model="editableBack" type="textarea" :rows="7" />
        </div>
      </div>

      <div v-if="result.suggestedTags?.length" class="tags-row">
        <span class="label">推荐标签：</span>
        <el-tag v-for="t in result.suggestedTags" :key="t" size="small" effect="plain">{{ t }}</el-tag>
      </div>

      <div v-if="result.suggestedSubCards?.length" class="subcards-box">
        <div class="box-title">建议拆分的关联子卡片（{{ result.suggestedSubCards.length }} 张）</div>
        <div v-for="(sub, idx) in result.suggestedSubCards" :key="idx" class="subcard-item">
          <div class="subcard-q">Q{{ idx + 1 }}：{{ sub.frontContent }}</div>
          <div class="subcard-a">{{ sub.backContent }}</div>
        </div>
      </div>
    </div>

    <template #footer>
      <el-button @click="emit('update:visible', false)">关闭</el-button>
      <el-button type="success" :disabled="!result" @click="applyOptimization">
        采纳优化后的正反面
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { optimizeCardWithAi } from '@/api/ai'
import type { AiCardOptimizeVO } from '@/api/ai'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'

const props = defineProps<{
  visible: boolean
  cardId?: number
  frontContent: string
  backContent: string
  attachedCount: number
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'apply', payload: { frontContent: string; backContent: string }): void
}>()

const presets = ['补充高频考点与易错陷阱', '精简为高密度速记要点', '补充生活/工程类比与例子']
const focusHint = ref(presets[0])
const extraUrlsText = ref('')
const optimizing = ref(false)
const result = ref<AiCardOptimizeVO | null>(null)
const editableFront = ref('')
const editableBack = ref('')

watch(() => props.visible, (open) => {
  if (open) {
    result.value = null
  }
})

const runOptimize = async () => {
  const extraUrls = extraUrlsText.value
    .split(/[\r\n]+/)
    .map((line) => line.trim())
    .filter((line) => line.length > 0)
    .slice(0, 5)

  optimizing.value = true
  try {
    const res = await optimizeCardWithAi({
      cardId: props.cardId,
      frontContent: props.frontContent,
      backContent: props.backContent,
      extraUrls: extraUrls.length ? extraUrls : undefined,
      focusHint: focusHint.value.trim() || undefined
    })
    result.value = res.data
    editableFront.value = res.data.optimizedFrontContent || props.frontContent
    editableBack.value = res.data.optimizedBackContent || props.backContent
    ElMessage.success(res.data.degraded ? '已生成降级优化建议' : 'AI 优化完成，请确认后采纳')
  } finally {
    optimizing.value = false
  }
}

const applyOptimization = () => {
  emit('apply', {
    frontContent: editableFront.value,
    backContent: editableBack.value
  })
  emit('update:visible', false)
  ElMessage.success('已回填优化内容，点击弹窗「确定」即可保存')
}
</script>

<style scoped lang="scss">
.optimize-form {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 14px;
}

.hint-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.preset-chip {
  cursor: pointer;
}

.action-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.attached-count {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.notes-box,
.subcards-box {
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--el-fill-color-lighter);
  margin-bottom: 12px;

  ul {
    margin: 6px 0 0;
    padding-left: 18px;
    font-size: 13px;
    color: var(--el-text-color-regular);
  }
}

.box-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  margin-bottom: 6px;
}

.diff-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-bottom: 12px;
}

.diff-col {
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px solid var(--el-border-color-lighter);
  background: var(--el-bg-color);

  &.optimized {
    border-color: var(--el-color-primary-light-5);
    background: var(--el-color-primary-light-9);
  }
}

.sub-label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin: 8px 0 4px;
}

.md-box {
  font-size: 13px;
  line-height: 1.6;
  max-height: 180px;
  overflow-y: auto;
  padding: 8px;
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-primary);
}

.tags-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 10px;
}

.subcard-item {
  padding: 8px;
  border-radius: 6px;
  background: var(--el-bg-color);
  margin-top: 6px;
  font-size: 12px;
}

.subcard-q {
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.subcard-a {
  margin-top: 4px;
  color: var(--el-text-color-regular);
}

@media (max-width: 768px) {
  .diff-grid {
    grid-template-columns: 1fr;
  }
}
</style>
