<template>
  <main class="qb-stage" :class="{ centered: sidebarCollapsed }">
    <div v-if="!question" class="stage-empty">
      <el-empty description="请从左侧目录选择一道题目开始刷题" />
    </div>

    <template v-else>
      <div class="stage-card">
        <!-- 题源与属性头 -->
        <div class="provenance-bar">
          <div class="prov-left">
            <span v-if="activeIndex >= 0" class="seq-badge">
              {{ activeIndex + 1 }} / {{ totalInPage }}
            </span>
            <el-tag :type="getSourceTypeMeta(question.sourceType).tagType" effect="dark" round size="small">
              {{ getSourceTypeMeta(question.sourceType).label }}
            </el-tag>
            <span class="prov-title">{{ formatSourceBadge(question) }}</span>
            <el-tag size="small" effect="plain">{{ question.subjectName || '未分类' }}</el-tag>
            <el-tag size="small" type="info">{{ getQuestionTypeLabel(question.questionType) }}</el-tag>
            <el-tag
              size="small"
              :type="question.difficultyLevel >= 4 ? 'danger' : question.difficultyLevel >= 3 ? 'warning' : 'success'"
              effect="plain"
            >
              难度 {{ question.difficultyLevel }} 级
            </el-tag>
          </div>
          <div class="prov-right">
            <span v-if="question.attemptCount" class="accuracy-chip">
              全站正确率 {{ Number(question.accuracyRate || 0).toFixed(0) }}%
            </span>
            <el-button
              size="small"
              :type="question.userStat?.favorited === 1 ? 'warning' : 'default'"
              plain
              @click="emit('toggle-favorite')"
            >
              {{ question.userStat?.favorited === 1 ? '★ 已收藏' : '☆ 收藏' }}
            </el-button>
          </div>
        </div>

        <div v-if="question.organization || question.sourceDetail || question.editionOrRegion || question.sourceUrl" class="prov-meta">
          <span v-if="question.organization">出题机构：{{ question.organization }}</span>
          <span v-if="question.editionOrRegion">版本/地区：{{ question.editionOrRegion }}</span>
          <span v-if="question.sourceDetail">定位出处：{{ question.sourceDetail }}</span>
          <a
            v-if="question.sourceUrl"
            :href="question.sourceUrl"
            target="_blank"
            rel="noopener noreferrer"
            class="source-ext-link"
          >
            🔗 原题外部溯源 ↗
          </a>
        </div>

        <!-- 共享病例/背景材料 -->
        <div v-if="question.materialContent" class="material-panel">
          <div class="mat-header">📋 {{ question.materialTitle || '案例 / 背景材料' }}</div>
          <div class="mat-content markdown-body" v-html="renderSafeMarkdown(question.materialContent)" />
        </div>

        <!-- 题干 -->
        <div class="stage-stem markdown-body" v-html="renderSafeMarkdown(question.stem)" />

        <!-- 客观题选项区（支持右键或按钮排除干扰项） -->
        <div v-if="question.options && question.options.length > 0" class="stage-options">
          <div
            v-for="opt in question.options"
            :key="opt.key"
            class="stage-option"
            :class="[optionStateClass(opt.key), { eliminated: eliminatedKeys[opt.key] }]"
            @click="onOptionSelect(opt.key)"
            @contextmenu.prevent="toggleEliminate(opt.key)"
          >
            <span class="opt-badge">{{ opt.key }}</span>
            <div class="opt-body markdown-body" v-html="renderSafeMarkdown(opt.text)" />
            <div class="opt-trail">
              <span v-if="isCorrectOption(opt.key)" class="opt-verdict ok">✓ 正确答案</span>
              <span v-else-if="isWrongSelected(opt.key)" class="opt-verdict err">✗ 你的选择</span>
              <button
                v-if="!attemptResult"
                type="button"
                class="elim-btn"
                :title="eliminatedKeys[opt.key] ? '取消排除' : '排除干扰项（或右键点击）'"
                @click.stop="toggleEliminate(opt.key)"
              >
                {{ eliminatedKeys[opt.key] ? '恢复' : '排除' }}
              </button>
            </div>
          </div>
          <div v-if="!attemptResult" class="options-hint">
            提示：按 1–4 / A–D 快速选答案，右键选项或点「排除」可划掉干扰项
          </div>
        </div>

        <div v-else-if="question.questionType === 'JUDGE'" class="stage-judge">
          <el-button
            v-for="val in ['正确', '错误']"
            :key="val"
            size="large"
            :type="currentAnswer === val ? 'primary' : 'default'"
            plain
            @click="emit('update:currentAnswer', val)"
          >
            {{ val }}
          </el-button>
        </div>

        <div v-else class="stage-textarea">
          <el-input
            :model-value="currentAnswer"
            :type="question.questionType === 'FILL_BLANK' ? 'text' : 'textarea'"
            :rows="4"
            :placeholder="question.questionType === 'FILL_BLANK' ? '请输入你的答案' : '写下你的解题要点或伪代码，再对照参考答案与采分点自评'"
            @update:model-value="emit('update:currentAnswer', $event)"
          />
          <!-- 主观题采分点逐条自评清单（v7.4 闭环） -->
          <div v-if="subjectiveRevealed && rubricItems.length > 0" class="rubric-box">
            <div class="rubric-head">
              <span>📋 采分点逐条自评（已勾选 {{ checkedRubricScore }} / {{ totalRubricScore }} 分）</span>
            </div>
            <div class="rubric-list">
              <el-checkbox
                v-for="(item, idx) in rubricItems"
                :key="idx"
                :model-value="!!checkedRubricMap[idx]"
                @update:model-value="(val: string | number | boolean) => { checkedRubricMap[idx] = Boolean(val) }"
              >
                <span class="rubric-point">{{ item.point }}</span>
                <el-tag v-if="item.score" size="small" type="warning" effect="plain" style="margin-left: 6px">
                  {{ item.score }} 分
                </el-tag>
              </el-checkbox>
            </div>
          </div>
        </div>

        <!-- 作答后反馈区：判分横幅 + 假会预警 + 结构化 Tab（解析 / 关联卡 / 变式 / 心得） -->
        <div v-if="attemptResult || subjectiveRevealed" class="feedback-panel">
          <div v-if="attemptResult" class="grade-banner" :class="attemptResult.isCorrect === 1 ? 'ok' : 'err'">
            <div class="grade-left">
              <span>{{ attemptResult.isCorrect === 1 ? '✅ 回答正确，知识点很扎实！' : '❌ 回答有误，结合解析与溯源知识卡巩固吧' }}</span>
              <el-tag v-if="attemptResult.expAwarded && attemptResult.expAwarded > 0" size="small" type="success" effect="dark" round>
                +{{ attemptResult.expAwarded }} EXP · 已打卡
              </el-tag>
            </div>
            <div class="grade-std">标准答案：<strong>{{ attemptResult.correctAnswer }}</strong></div>
          </div>
          <div v-else class="grade-banner neutral">
            <span>参考答案：<strong>{{ question.answer }}</strong></span>
          </div>

          <!-- 正向巩固提示（答对关联主考点卡片） -->
          <el-alert
            v-if="attemptResult?.reinforcedCardTitles && attemptResult.reinforcedCardTitles.length > 0"
            type="success"
            show-icon
            :closable="false"
            :title="`已正向巩固主考点知识卡：${attemptResult.reinforcedCardTitles.join('、')}`"
          />

          <!-- 选项级精准干扰卡预警（v7.4） -->
          <el-alert
            v-if="attemptResult?.matchedDistractorCards && attemptResult.matchedDistractorCards.length > 0"
            type="error"
            show-icon
            :closable="false"
          >
            <template #title>
              <span>🎯 精准错因命中：你误选了干扰项，对应易混知识卡如下：</span>
            </template>
            <div class="alert-actions">
              <el-button
                v-for="dc in attemptResult.matchedDistractorCards"
                :key="`${dc.cardId}-${dc.optionKey || ''}`"
                size="small"
                type="danger"
                plain
                @click="emit('jump-card', dc.cardId, dc.subjectId)"
              >
                去区分「{{ stripText(dc.cardFront || `卡片 #${dc.cardId}`, 22) }}」→
              </el-button>
            </div>
          </el-alert>

          <!-- 前置补基卡推荐（v7.4） -->
          <el-alert
            v-if="attemptResult && attemptResult.isCorrect === 0 && attemptResult.prerequisiteCards && attemptResult.prerequisiteCards.length > 0"
            type="info"
            show-icon
            :closable="false"
          >
            <template #title>
              <span>🧱 建议先补齐本题的前置基础知识卡：</span>
            </template>
            <div class="alert-actions">
              <el-button
                v-for="pc in attemptResult.prerequisiteCards"
                :key="pc.cardId"
                size="small"
                type="primary"
                plain
                @click="emit('jump-card', pc.cardId, pc.subjectId)"
              >
                先学前置卡「{{ stripText(pc.cardFront || `卡片 #${pc.cardId}`, 22) }}」→
              </el-button>
            </div>
          </el-alert>

          <el-alert
            v-if="attemptResult?.fakeMasteryWarning"
            type="warning"
            show-icon
            :closable="false"
          >
            <template #title>
              <span v-if="attemptResult.autoDemotedCardIds && attemptResult.autoDemotedCardIds.length > 0">
                ⚡ 假会预警已自动处理：关联知识卡「{{ attemptResult.fakeMasteryCardTitles.join('、') }}」已自动降级为「待巩固」并排入今日复习队列！
              </span>
              <span v-else>
                假会预警：关联知识卡「{{ attemptResult.fakeMasteryCardTitles.join('、') }}」此前标为已掌握，建议重新巩固！
              </span>
            </template>
            <div class="alert-actions">
              <el-button
                v-if="!attemptResult.autoDemotedCardIds || attemptResult.autoDemotedCardIds.length === 0"
                size="small"
                type="danger"
                plain
                :loading="demotingFakeCards"
                @click="emit('demote-fake-cards', attemptResult.fakeMasteryCardIds)"
              >
                一键降级为「待巩固」
              </el-button>
              <el-button
                size="small"
                type="warning"
                @click="emit('jump-card', attemptResult.fakeMasteryCardIds[0], question.subjectId)"
              >
                立即回刷该知识卡 →
              </el-button>
            </div>
          </el-alert>

          <div v-if="attemptResult && attemptResult.isCorrect === 0" class="mistake-tags-row">
            <span class="mt-label">标记错因：</span>
            <el-tag
              v-for="m in MISTAKE_REASON_OPTIONS"
              :key="m.value"
              size="small"
              :type="selectedMistakeTag === m.value ? 'danger' : 'info'"
              :effect="selectedMistakeTag === m.value ? 'dark' : 'plain'"
              class="mt-tag"
              @click="emit('save-mistake-tag', m.value)"
            >
              {{ m.label }}
            </el-tag>
          </div>

          <!-- 结构化反馈标签页 -->
          <el-tabs v-model="feedbackTab" class="feedback-tabs">
            <el-tab-pane label="详细解析" name="analysis">
              <div v-if="question.analysis" class="analysis-block">
                <div class="markdown-body" v-html="renderSafeMarkdown(question.analysis)" />
              </div>
              <el-empty v-else description="本题暂未补充文字解析" :image-size="48" />
            </el-tab-pane>

            <el-tab-pane :label="`关联知识卡 (${linkedCards.length})`" name="cards">
              <div class="tab-toolbar">
                <span class="tip-text">按 K 可一键展开 / 收起全部知识卡背面</span>
                <el-button
                  size="small"
                  type="warning"
                  plain
                  :loading="aiGeneratingCard"
                  @click="emit('ai-extract-card')"
                >
                  ✨ AI 由本题提炼知识卡
                </el-button>
              </div>
              <el-empty v-if="linkedCards.length === 0" description="本题暂未关联知识卡片" :image-size="48" />
              <div v-else class="lc-grid">
                <div v-for="lk in linkedCards" :key="`${lk.cardId}-${lk.optionKey || ''}`" class="lc-card">
                  <div class="lc-card-top">
                    <el-tag size="small" :type="getRelationRoleMeta(lk.relationRole).tagType" effect="light">
                      {{ getRelationRoleMeta(lk.relationRole).label }}
                    </el-tag>
                    <el-tag v-if="lk.optionKey" size="small" type="warning" effect="plain">选项 {{ lk.optionKey }}</el-tag>
                    <span class="mastery-pill" :class="masteryClass(lk.userMasteryStatus)">
                      {{ masteryLabel(lk.userMasteryStatus) }}
                    </span>
                    <div class="spacer" />
                    <el-button link type="primary" size="small" @click="emit('toggle-card-preview', lk.cardId)">
                      {{ expandedCardIds[lk.cardId] ? '收起背面' : '展开背面' }}
                    </el-button>
                    <el-button link type="primary" size="small" @click="emit('jump-card', lk.cardId, lk.subjectId)">
                      去刷此卡 →
                    </el-button>
                  </div>
                  <div class="lc-front">{{ lk.cardFront || `知识卡片 #${lk.cardId}` }}</div>
                  <div v-if="lk.relationNote" class="lc-note">考点映射：{{ lk.relationNote }}</div>
                  <div
                    v-if="expandedCardIds[lk.cardId] && lk.cardBack"
                    class="lc-back markdown-body"
                    v-html="renderSafeMarkdown(lk.cardBack)"
                  />
                </div>
              </div>
            </el-tab-pane>

            <el-tab-pane :label="`变式举一反三 (${relatedQuestions.length})`" name="related">
              <el-empty v-if="relatedQuestions.length === 0" description="暂无同考点或同母题变式" :image-size="48" />
              <div v-else class="rq-list">
                <div
                  v-for="rq in relatedQuestions"
                  :key="rq.questionId"
                  class="rq-chip"
                  @click="emit('select-related', rq)"
                >
                  <el-tag size="small" :type="getSourceTypeMeta(rq.sourceType).tagType" effect="light">
                    {{ formatSourceBadge(rq) }}
                  </el-tag>
                  <span class="rq-stem">{{ stripText(rq.stem, 58) }}</span>
                  <span class="rq-go">换这题练 →</span>
                </div>
              </div>
            </el-tab-pane>

            <el-tab-pane :label="personalNoteDraft.trim() ? '解题心得 ●' : '解题心得'" name="note">
              <div class="personal-note-block">
                <div class="note-head">
                  <span>记录易错坑点、速记口诀或思路总结</span>
                  <el-button size="small" type="primary" :loading="savingNote" @click="emit('save-note')">
                    保存心得
                  </el-button>
                </div>
                <el-input
                  :model-value="personalNoteDraft"
                  type="textarea"
                  :rows="3"
                  placeholder="记下这道题最容易踩的坑或速记口诀…"
                  @update:model-value="emit('update:personalNoteDraft', $event)"
                />
              </div>
            </el-tab-pane>
          </el-tabs>
        </div>

        <!-- 未提交前的轻量知识卡溯源折叠条（避免剧透，同时允许主动查阅） -->
        <div v-else class="pre-answer-cards-bar">
          <div class="pre-head" @click="prePeekCards = !prePeekCards">
            <span>🔗 本题关联 <strong>{{ linkedCards.length }}</strong> 张知识卡片（作答后自动展开解析）</span>
            <el-button link type="primary" size="small">
              {{ prePeekCards ? '收起提示' : '提前查看关联考点' }}
            </el-button>
          </div>
          <div v-if="prePeekCards" class="pre-body">
            <el-empty v-if="linkedCards.length === 0" description="本题暂未关联知识卡片" :image-size="40" />
            <div v-else class="lc-grid">
              <div v-for="lk in linkedCards" :key="`${lk.cardId}-${lk.optionKey || ''}`" class="lc-card">
                <div class="lc-card-top">
                  <el-tag size="small" :type="getRelationRoleMeta(lk.relationRole).tagType" effect="light">
                    {{ getRelationRoleMeta(lk.relationRole).label }}
                  </el-tag>
                  <span class="mastery-pill" :class="masteryClass(lk.userMasteryStatus)">
                    {{ masteryLabel(lk.userMasteryStatus) }}
                  </span>
                  <div class="spacer" />
                  <el-button link type="primary" size="small" @click="emit('toggle-card-preview', lk.cardId)">
                    {{ expandedCardIds[lk.cardId] ? '收起背面' : '展开背面' }}
                  </el-button>
                  <el-button link type="primary" size="small" @click="emit('jump-card', lk.cardId, lk.subjectId)">
                    去刷此卡 →
                  </el-button>
                </div>
                <div class="lc-front">{{ lk.cardFront || `知识卡片 #${lk.cardId}` }}</div>
                <div
                  v-if="expandedCardIds[lk.cardId] && lk.cardBack"
                  class="lc-back markdown-body"
                  v-html="renderSafeMarkdown(lk.cardBack)"
                />
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 吸底操作栏：随时一键提交 / 切题 -->
      <div class="sticky-action-bar">
        <div class="action-left">
          <template v-if="isObjective(question.questionType)">
            <el-button type="primary" :loading="submitting" @click="emit('submit')">
              {{ attemptResult ? '再次提交作答' : '提交答案并判分 (Enter)' }}
            </el-button>
          </template>
          <template v-else>
            <el-button plain @click="emit('toggle-subjective')">
              {{ subjectiveRevealed ? '隐藏参考答案' : '展开参考答案' }}
            </el-button>
            <el-button
              v-if="subjectiveRevealed"
              type="success"
              :loading="submitting"
              @click="emit('submit', 1)"
            >
              自评：我答对了
            </el-button>
            <el-button
              v-if="subjectiveRevealed"
              type="danger"
              plain
              :loading="submitting"
              @click="emit('submit', 0)"
            >
              自评：需要复习
            </el-button>
          </template>
        </div>

        <div class="action-right">
          <el-checkbox
            :model-value="autoDemoteOnWrong"
            size="small"
            class="auto-demote-chk"
            @update:model-value="emit('update:autoDemoteOnWrong', Boolean($event))"
          >
            错题自动降级假会卡
          </el-checkbox>
          <el-button size="small" plain type="warning" @click="emit('ask-ai')">
            🤖 AI 深挖本题
          </el-button>
          <el-button :disabled="activeIndex <= 0" @click="emit('switch-offset', -1)">← 上一题</el-button>
          <el-button :disabled="activeIndex < 0 || activeIndex >= totalInPage - 1" @click="emit('switch-offset', 1)">
            下一题 →
          </el-button>
        </div>
      </div>
    </template>
  </main>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import {
  MISTAKE_REASON_OPTIONS,
  formatSourceBadge,
  getQuestionTypeLabel,
  getRelationRoleMeta,
  getSourceTypeMeta
} from '@/api/questionBank'
import type {
  QuestionAttemptResultVO,
  QuestionCardLinkVO,
  QuestionVO
} from '@/api/questionBank'

const props = defineProps<{
  question: QuestionVO | null
  activeIndex: number
  totalInPage: number
  sidebarCollapsed: boolean
  currentAnswer: string
  submitting: boolean
  attemptResult: QuestionAttemptResultVO | null
  subjectiveRevealed: boolean
  selectedMistakeTag: string
  personalNoteDraft: string
  savingNote: boolean
  linkedCards: QuestionCardLinkVO[]
  expandedCardIds: Record<number, boolean>
  relatedQuestions: QuestionVO[]
  demotingFakeCards: boolean
  aiGeneratingCard: boolean
  autoDemoteOnWrong: boolean
}>()

const emit = defineEmits<{
  (e: 'update:currentAnswer', value: string): void
  (e: 'update:personalNoteDraft', value: string): void
  (e: 'update:autoDemoteOnWrong', value: boolean): void
  (e: 'option-click', key: string): void
  (e: 'submit', selfEval?: number): void
  (e: 'toggle-subjective'): void
  (e: 'toggle-favorite'): void
  (e: 'switch-offset', delta: number): void
  (e: 'save-mistake-tag', tag: string): void
  (e: 'save-note'): void
  (e: 'demote-fake-cards', cardIds: number[]): void
  (e: 'ai-extract-card'): void
  (e: 'ask-ai'): void
  (e: 'toggle-card-preview', cardId: number): void
  (e: 'jump-card', cardId?: number, subjectId?: number): void
  (e: 'select-related', q: QuestionVO): void
}>()

const feedbackTab = ref<'analysis' | 'cards' | 'related' | 'note'>('analysis')
const prePeekCards = ref(false)
const eliminatedKeys = reactive<Record<string, boolean>>({})
const checkedRubricMap = reactive<Record<number, boolean>>({})

interface RubricPoint {
  point: string
  score: number
}

const rubricItems = computed<RubricPoint[]>(() => {
  const raw = props.question?.scoringRubricJson
  if (!raw) return []
  try {
    const parsed = JSON.parse(raw) as unknown
    if (!Array.isArray(parsed)) return []
    return parsed
      .map((item) => {
        if (typeof item === 'string') return { point: item, score: 1 }
        if (item && typeof item === 'object') {
          const obj = item as Record<string, unknown>
          const text = String(obj.point || obj.criterion || obj.label || obj.text || '').trim()
          const score = Number(obj.score ?? obj.points ?? 1)
          return text ? { point: text, score: Number.isFinite(score) ? score : 1 } : null
        }
        return null
      })
      .filter((x): x is RubricPoint => x !== null)
  } catch {
    return []
  }
})

const totalRubricScore = computed(() =>
  rubricItems.value.reduce((sum, item) => sum + (item.score || 1), 0)
)

const checkedRubricScore = computed(() =>
  rubricItems.value.reduce((sum, item, idx) => sum + (checkedRubricMap[idx] ? (item.score || 1) : 0), 0)
)

watch(
  () => props.question?.questionId,
  () => {
    feedbackTab.value = 'analysis'
    prePeekCards.value = false
    Object.keys(eliminatedKeys).forEach((k) => delete eliminatedKeys[k])
    Object.keys(checkedRubricMap).forEach((k) => delete checkedRubricMap[Number(k)])
  }
)

const isObjective = (type: string) => ['SINGLE', 'MULTIPLE', 'JUDGE', 'FILL_BLANK'].includes(type)

const stripText = (text?: string, maxLen = 58) => {
  if (!text) return ''
  const clean = text.replace(/[#*`>$\n\r]/g, ' ').replace(/\s+/g, ' ').trim()
  return clean.length > maxLen ? `${clean.slice(0, maxLen)}…` : clean
}

const masteryLabel = (status?: number | null) => {
  if (status === 2) return '已掌握'
  if (status === 1) return '模糊'
  return '待巩固'
}

const masteryClass = (status?: number | null) => {
  if (status === 2) return 'm-ok'
  if (status === 1) return 'm-warn'
  return 'm-idle'
}

const getSelectedSet = () =>
  new Set(
    props.currentAnswer
      .split(',')
      .map((s) => s.trim().toUpperCase())
      .filter(Boolean)
  )

const getCorrectSet = () =>
  new Set(
    (props.attemptResult?.correctAnswer || '')
      .split(/[,\s]+/)
      .map((s) => s.trim().toUpperCase())
      .filter(Boolean)
  )

const isCorrectOption = (key: string) => {
  if (!props.attemptResult) return false
  return getCorrectSet().has(key.toUpperCase())
}

const isWrongSelected = (key: string) => {
  if (!props.attemptResult) return false
  const upper = key.toUpperCase()
  return getSelectedSet().has(upper) && !getCorrectSet().has(upper)
}

const optionStateClass = (key: string) => {
  const selected = getSelectedSet().has(key.toUpperCase())
  if (!props.attemptResult) return { selected }
  return {
    selected,
    correct: isCorrectOption(key),
    wrong: isWrongSelected(key)
  }
}

const onOptionSelect = (key: string) => {
  if (eliminatedKeys[key]) {
    eliminatedKeys[key] = false
  }
  emit('option-click', key)
}

const toggleEliminate = (key: string) => {
  if (props.attemptResult) return
  eliminatedKeys[key] = !eliminatedKeys[key]
}
</script>

<style scoped lang="scss">
.qb-stage {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;

  &.centered {
    max-width: 960px;
    width: 100%;
    margin: 0 auto;
  }
}

.stage-empty {
  background: var(--el-bg-color);
  border-radius: 14px;
  padding: 56px 0;
  border: 1px solid var(--el-border-color-lighter);
}

.stage-card {
  background: var(--el-bg-color);
  border-radius: 16px;
  border: 1px solid var(--el-border-color-lighter);
  padding: 20px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.provenance-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;

  .prov-left,
  .prov-right {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
  }

  .seq-badge {
    font-size: 12px;
    font-weight: 700;
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
    padding: 2px 8px;
    border-radius: 6px;
  }

  .prov-title {
    font-weight: 700;
    color: var(--el-text-color-primary);
    font-size: 14px;
  }

  .accuracy-chip {
    font-size: 12px;
    color: var(--el-text-color-secondary);
    background: var(--el-fill-color-light);
    padding: 3px 10px;
    border-radius: 999px;
  }
}

.prov-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  padding: 7px 12px;
  border-radius: 8px;
}

.material-panel {
  background: var(--el-color-warning-light-9);
  border: 1px solid var(--el-color-warning-light-7);
  border-left: 4px solid var(--el-color-warning);
  border-radius: 10px;
  padding: 12px 16px;

  .mat-header {
    font-weight: 700;
    color: var(--el-color-warning-dark-2);
    margin-bottom: 6px;
    font-size: 13.5px;
  }

  .mat-content {
    color: var(--el-text-color-primary);
    font-size: 14px;
    line-height: 1.7;
  }
}

.stage-stem {
  font-size: 16.5px;
  line-height: 1.8;
  color: var(--el-text-color-primary);
}

.stage-options {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.stage-option {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 12px 15px;
  border-radius: 12px;
  border: 1.5px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: all 0.15s;

  &:hover {
    border-color: var(--el-color-primary-light-5);
    background: var(--el-color-primary-light-9);

    .elim-btn {
      opacity: 1;
    }
  }

  &.selected {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
  }

  &.correct {
    border-color: var(--el-color-success);
    background: var(--el-color-success-light-9);
  }

  &.wrong {
    border-color: var(--el-color-danger);
    background: var(--el-color-danger-light-9);
  }

  &.eliminated {
    opacity: 0.48;
    .opt-body {
      text-decoration: line-through;
    }
    .elim-btn {
      opacity: 1;
    }
  }

  .opt-badge {
    width: 28px;
    height: 28px;
    border-radius: 50%;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 13px;
    color: var(--el-text-color-primary);
    flex-shrink: 0;
  }

  &.selected .opt-badge {
    background: var(--el-color-primary);
    border-color: var(--el-color-primary);
    color: #fff;
  }

  &.correct .opt-badge {
    background: var(--el-color-success);
    border-color: var(--el-color-success);
    color: #fff;
  }

  &.wrong .opt-badge {
    background: var(--el-color-danger);
    border-color: var(--el-color-danger);
    color: #fff;
  }

  .opt-body {
    flex: 1;
    font-size: 14.5px;
    line-height: 1.65;
    color: var(--el-text-color-primary);
  }

  .opt-trail {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-shrink: 0;
  }

  .opt-verdict {
    font-size: 12px;
    font-weight: 600;
    padding: 2px 8px;
    border-radius: 999px;
    &.ok {
      color: var(--el-color-success-dark-2);
      background: var(--el-color-success-light-8);
    }
    &.err {
      color: var(--el-color-danger-dark-2);
      background: var(--el-color-danger-light-8);
    }
  }

  .elim-btn {
    opacity: 0;
    border: 1px solid var(--el-border-color);
    background: var(--el-bg-color);
    color: var(--el-text-color-secondary);
    border-radius: 6px;
    font-size: 11.5px;
    padding: 2px 8px;
    cursor: pointer;
    transition: opacity 0.15s;

    &:hover {
      color: var(--el-color-danger);
      border-color: var(--el-color-danger-light-5);
    }
  }
}

.options-hint {
  font-size: 12px;
  color: var(--el-text-color-placeholder);
  margin-top: -2px;
}

.stage-judge {
  display: flex;
  gap: 12px;
}

.feedback-panel {
  border-top: 1px solid var(--el-border-color-extra-light);
  padding-top: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.grade-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 11px 16px;
  border-radius: 10px;
  font-size: 14px;

  &.ok {
    background: var(--el-color-success-light-9);
    color: var(--el-color-success-dark-2);
    border: 1px solid var(--el-color-success-light-5);
  }

  &.err {
    background: var(--el-color-danger-light-9);
    color: var(--el-color-danger-dark-2);
    border: 1px solid var(--el-color-danger-light-5);
  }

  &.neutral {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary-dark-2);
    border: 1px solid var(--el-color-primary-light-5);
  }

  .grade-left {
    font-weight: 600;
  }
}

.alert-actions {
  margin-top: 6px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.mistake-tags-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;

  .mt-label {
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }

  .mt-tag {
    cursor: pointer;
  }
}

.feedback-tabs {
  :deep(.el-tabs__header) {
    margin-bottom: 12px;
  }
}

.analysis-block {
  background: var(--el-fill-color-lighter);
  border-radius: 10px;
  padding: 14px 16px;
  font-size: 14px;
  line-height: 1.75;
  color: var(--el-text-color-primary);
}

.tab-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;

  .tip-text {
    font-size: 12px;
    color: var(--el-text-color-placeholder);
  }
}

.lc-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 10px;
}

.lc-card {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  padding: 11px 13px;
  background: var(--el-fill-color-lighter);
  display: flex;
  flex-direction: column;
  gap: 7px;

  .lc-card-top {
    display: flex;
    align-items: center;
    gap: 6px;
    flex-wrap: wrap;
  }

  .spacer {
    flex: 1;
  }

  .mastery-pill {
    font-size: 11px;
    padding: 2px 7px;
    border-radius: 999px;
    &.m-ok {
      background: var(--el-color-success-light-9);
      color: var(--el-color-success-dark-2);
    }
    &.m-warn {
      background: var(--el-color-warning-light-9);
      color: var(--el-color-warning-dark-2);
    }
    &.m-idle {
      background: var(--el-fill-color);
      color: var(--el-text-color-secondary);
    }
  }

  .lc-front {
    font-size: 13.5px;
    font-weight: 600;
    color: var(--el-text-color-primary);
    line-height: 1.5;
  }

  .lc-note {
    font-size: 12px;
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
    padding: 4px 8px;
    border-radius: 6px;
  }

  .lc-back {
    font-size: 13px;
    line-height: 1.65;
    color: var(--el-text-color-regular);
    background: var(--el-bg-color);
    border: 1px dashed var(--el-border-color);
    border-radius: 8px;
    padding: 9px 11px;
  }
}

.rq-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.rq-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  background: var(--el-fill-color-lighter);
  padding: 9px 12px;
  border-radius: 9px;
  border: 1px solid var(--el-border-color-lighter);
  cursor: pointer;
  transition: border-color 0.15s;

  &:hover {
    border-color: var(--el-color-primary);
  }

  .rq-stem {
    flex: 1;
    font-size: 13px;
    color: var(--el-text-color-primary);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .rq-go {
    font-size: 12px;
    color: var(--el-color-primary);
    font-weight: 600;
    flex-shrink: 0;
  }
}

.personal-note-block {
  background: var(--el-color-warning-light-9);
  border: 1px solid var(--el-color-warning-light-7);
  border-radius: 10px;
  padding: 12px 14px;

  .note-head {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 8px;
    font-size: 13px;
    color: var(--el-color-warning-dark-2);
    font-weight: 600;
  }
}

.pre-answer-cards-bar {
  border-top: 1px dashed var(--el-border-color-lighter);
  padding-top: 12px;

  .pre-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    cursor: pointer;
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }

  .pre-body {
    margin-top: 10px;
  }
}

.sticky-action-bar {
  position: sticky;
  bottom: 12px;
  z-index: 15;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 14px;
  padding: 10px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  box-shadow: var(--el-box-shadow-light);

  .action-left,
  .action-right {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
  }
}

.source-ext-link {
  color: var(--el-color-primary);
  text-decoration: none;
  font-weight: 600;
  &:hover {
    text-decoration: underline;
  }
}

.rubric-box {
  margin-top: 10px;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid var(--el-color-warning-light-7);
  background: var(--el-color-warning-light-9);

  .rubric-head {
    font-size: 13px;
    font-weight: 600;
    color: var(--el-color-warning-dark-2);
    margin-bottom: 8px;
  }

  .rubric-list {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  .rubric-point {
    font-size: 13px;
    color: var(--el-text-color-primary);
    white-space: normal;
  }
}
</style>
