<template>
  <el-drawer
    :model-value="modelValue"
    title="题目详情快速预览"
    size="560px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-if="question" class="qp-drawer">
      <!-- 顶部标签与题源 -->
      <div class="qp-meta-card">
        <div class="qp-tags">
          <el-tag size="small" effect="plain" round>{{ question.subjectName || '未分类' }}</el-tag>
          <el-tag size="small" type="info">{{ getQuestionTypeLabel(question.questionType) }}</el-tag>
          <el-tag size="small" :type="getSourceTypeMeta(question.sourceType).tagType" effect="light">
            {{ formatSourceBadge(question) }}
          </el-tag>
          <el-tag
            size="small"
            :type="question.difficultyLevel >= 4 ? 'danger' : question.difficultyLevel >= 3 ? 'warning' : 'success'"
            effect="plain"
          >
            难度 {{ question.difficultyLevel }} 级
          </el-tag>
        </div>
        <div v-if="question.organization || question.sourceDetail || question.editionOrRegion" class="qp-source-sub">
          <span v-if="question.organization">机构：{{ question.organization }}</span>
          <span v-if="question.editionOrRegion">版本：{{ question.editionOrRegion }}</span>
          <span v-if="question.sourceDetail">出处：{{ question.sourceDetail }}</span>
        </div>
      </div>

      <!-- 共享材料 -->
      <div v-if="question.materialContent" class="qp-section material">
        <div class="sec-title">📋 {{ question.materialTitle || '共享病例 / 背景材料' }}</div>
        <div class="markdown-body" v-html="renderSafeMarkdown(question.materialContent)" />
      </div>

      <!-- 题干 -->
      <div class="qp-section">
        <div class="sec-title">题干内容</div>
        <div class="qp-stem markdown-body" v-html="renderSafeMarkdown(question.stem)" />
      </div>

      <!-- 选项 -->
      <div v-if="question.options && question.options.length > 0" class="qp-section">
        <div class="sec-title">选项与标准答案</div>
        <div class="qp-options">
          <div
            v-for="opt in question.options"
            :key="opt.key"
            class="qp-opt"
            :class="{ correct: isCorrectOption(opt.key) }"
          >
            <span class="opt-k">{{ opt.key }}</span>
            <div class="opt-v markdown-body" v-html="renderSafeMarkdown(opt.text)" />
            <el-tag v-if="isCorrectOption(opt.key)" size="small" type="success" effect="dark">正解</el-tag>
          </div>
        </div>
      </div>

      <!-- 标准答案与解析 -->
      <div class="qp-section">
        <div class="sec-title">
          标准答案：<strong class="answer-val">{{ question.answer }}</strong>
        </div>
        <div v-if="question.analysis" class="qp-analysis markdown-body" v-html="renderSafeMarkdown(question.analysis)" />
        <div v-else class="muted-tip">暂无文字解析</div>
      </div>

      <!-- 关联知识卡 -->
      <div class="qp-section">
        <div class="sec-title">关联知识卡片（{{ (question.cardLinks || []).length }} 张）</div>
        <div v-if="question.cardLinks && question.cardLinks.length > 0" class="qp-links">
          <div v-for="lk in question.cardLinks" :key="`${lk.cardId}-${lk.optionKey || ''}`" class="qp-link-item">
            <div class="lk-top">
              <el-tag size="small" :type="getRelationRoleMeta(lk.relationRole).tagType" effect="light">
                {{ getRelationRoleMeta(lk.relationRole).label }}
              </el-tag>
              <el-tag v-if="lk.optionKey" size="small" type="warning" effect="plain">选项 {{ lk.optionKey }}</el-tag>
              <span class="lk-id">#{{ lk.cardId }}</span>
            </div>
            <div class="lk-front">{{ lk.cardFront || `知识卡片 #${lk.cardId}` }}</div>
            <div v-if="lk.relationNote" class="lk-note">{{ lk.relationNote }}</div>
          </div>
        </div>
        <div v-else class="muted-tip">暂未关联知识卡片</div>
      </div>
    </div>

    <template #footer>
      <div class="qp-footer">
        <el-button @click="emit('update:modelValue', false)">关闭</el-button>
        <el-button v-if="question" type="warning" plain @click="emit('suggest', question)">智能推卡</el-button>
        <el-button v-if="question" type="success" plain @click="emit('variant', question)">创建变式</el-button>
        <el-button v-if="question" type="primary" @click="emit('edit', question)">编辑题目</el-button>
      </div>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import {
  formatSourceBadge,
  getQuestionTypeLabel,
  getRelationRoleMeta,
  getSourceTypeMeta
} from '@/api/questionBank'
import type { QuestionVO } from '@/api/questionBank'

const props = defineProps<{
  modelValue: boolean
  question: QuestionVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'edit', q: QuestionVO): void
  (e: 'variant', q: QuestionVO): void
  (e: 'suggest', q: QuestionVO): void
}>()

const isCorrectOption = (key: string) => {
  const std = (props.question?.answer || '')
    .split(/[,\s]+/)
    .map((s) => s.trim().toUpperCase())
    .filter(Boolean)
  return std.includes(key.toUpperCase())
}
</script>

<style scoped lang="scss">
.qp-drawer {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.qp-meta-card {
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;

  .qp-tags {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .qp-source-sub {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.qp-section {
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  padding: 12px 14px;

  &.material {
    background: var(--el-color-warning-light-9);
    border-color: var(--el-color-warning-light-7);
  }

  .sec-title {
    font-size: 13px;
    font-weight: 700;
    color: var(--el-text-color-primary);
    margin-bottom: 8px;
  }

  .answer-val {
    color: var(--el-color-success);
  }
}

.qp-stem {
  font-size: 15px;
  line-height: 1.75;
  color: var(--el-text-color-primary);
}

.qp-options {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.qp-opt {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 8px;
  border: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter);

  &.correct {
    border-color: var(--el-color-success);
    background: var(--el-color-success-light-9);
  }

  .opt-k {
    width: 24px;
    height: 24px;
    border-radius: 50%;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 12px;
    flex-shrink: 0;
  }

  .opt-v {
    flex: 1;
    font-size: 13.5px;
    line-height: 1.6;
  }
}

.qp-analysis {
  font-size: 13.5px;
  line-height: 1.7;
  color: var(--el-text-color-regular);
}

.qp-links {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.qp-link-item {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 9px 11px;
  background: var(--el-fill-color-lighter);

  .lk-top {
    display: flex;
    align-items: center;
    gap: 6px;
    margin-bottom: 4px;
    .lk-id {
      font-size: 11.5px;
      color: var(--el-text-color-placeholder);
      margin-left: auto;
    }
  }

  .lk-front {
    font-size: 13px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  .lk-note {
    font-size: 12px;
    color: var(--el-color-primary);
    margin-top: 3px;
  }
}

.muted-tip {
  font-size: 12.5px;
  color: var(--el-text-color-placeholder);
}

.qp-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
