<template>
  <div class="qb-page">
    <!-- 顶栏 -->
    <header class="qb-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text @click="router.push('/learn/home')">
            <el-icon><ArrowLeft /></el-icon><span>返回学习中心</span>
          </el-button>
          <h1>题库与真题专练</h1>
          <el-tag type="danger" effect="light" round size="small">题源溯源 · 双向关联知识卡</el-tag>
        </div>
        <div class="nav-stats">
          <el-popover placement="bottom" :width="260" trigger="hover">
            <template #reference>
              <el-button size="small" plain round style="align-self: center">⌨️ 快捷键</el-button>
            </template>
            <div style="font-size: 12.5px; line-height: 1.9; color: #334155">
              <div><strong>A-D / 1-4</strong>：快速选择选项</div>
              <div><strong>Enter</strong>：提交当前作答</div>
              <div><strong>← / →</strong>：上一题 / 下一题</div>
              <div><strong>S</strong>：收藏 / 取消收藏本题</div>
              <div><strong>K</strong>：展开 / 收起全部关联卡背面</div>
            </div>
          </el-popover>
          <div class="mini-kpi">
            <span class="k-val">{{ stats.totalQuestions }}</span>
            <span class="k-lbl">总题库</span>
          </div>
          <div class="mini-kpi hot">
            <span class="k-val">{{ stats.realExamQuestions }}</span>
            <span class="k-lbl">历年真题</span>
          </div>
          <div class="mini-kpi ok">
            <span class="k-val">{{ stats.userAttemptedCount }}</span>
            <span class="k-lbl">我已刷</span>
          </div>
          <div class="mini-kpi err">
            <span class="k-val">{{ stats.userWrongCount }}</span>
            <span class="k-lbl">待攻克错题</span>
          </div>
        </div>
      </div>
    </header>

    <div class="qb-container">
      <!-- 多维筛选栏 -->
      <div class="qb-filter-card">
        <div class="filter-row">
          <el-select v-model="query.subjectId" placeholder="全部科目" clearable style="width: 155px" @change="handleSubjectChange">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
          <el-select v-model="query.sourceType" placeholder="题源类型" clearable style="width: 135px" @change="handleSearch">
            <el-option v-for="opt in SOURCE_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-select v-model="query.sourceId" placeholder="具体题源（真题/教材）" clearable filterable style="width: 225px" @change="handleSearch">
            <el-option
              v-for="src in sources"
              :key="src.sourceId"
              :label="`${src.sourceName} (${src.questionCount || 0})`"
              :value="src.sourceId"
            />
          </el-select>
          <el-select v-model="query.questionType" placeholder="全部题型" clearable style="width: 120px" @change="handleSearch">
            <el-option v-for="opt in QUESTION_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-input
            v-model="query.keyword"
            placeholder="搜索题干 / 考点 / 出处"
            clearable
            style="width: 210px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-tag v-if="query.cardId" closable type="primary" @close="clearCardFilter">
            限定知识卡 #{{ query.cardId }}
          </el-tag>
          <div class="spacer" />
          <el-radio-group v-model="query.userFilter" size="small" @change="handleUserFilterChange">
            <el-radio-button value="ALL">全部</el-radio-button>
            <el-radio-button value="UNATTEMPTED">未做</el-radio-button>
            <el-radio-button value="WRONG">错题</el-radio-button>
            <el-radio-button value="FAVORITED">收藏</el-radio-button>
          </el-radio-group>
          <el-dropdown trigger="click" @command="startTimedDrill">
            <el-button type="primary" size="small" :loading="launchingDrill">
              ⏱ 发起专项限时测验 ▾
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item :command="5">按当前筛选抽 5 题快测</el-dropdown-item>
                <el-dropdown-item :command="10">按当前筛选抽 10 题专练</el-dropdown-item>
                <el-dropdown-item :command="20">按当前筛选抽 20 题冲刺</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>

        <!-- 错因归因统计看板（有错题时展示，点选即可按错因筛选消灭） -->
        <div v-if="mistakeStats && mistakeStats.totalWrong > 0" class="mistake-stats-bar">
          <span class="ms-title">📊 错因归因看板（{{ mistakeStats.totalWrong }} 错题）：</span>
          <el-tag
            v-for="b in mistakeStats.byReason"
            :key="b.key"
            size="small"
            :type="query.mistakeReason === b.key ? 'danger' : 'warning'"
            :effect="query.mistakeReason === b.key ? 'dark' : 'light'"
            class="ms-chip"
            @click="toggleMistakeReasonFilter(b.key)"
          >
            {{ b.label }} ({{ b.count }})
          </el-tag>
          <el-button v-if="query.mistakeReason" link type="primary" size="small" @click="clearMistakeReasonFilter">
            清除错因筛选
          </el-button>
        </div>
      </div>

      <!-- 专项限时测验模式 -->
      <TimedDrillOverlay
        v-if="timedDrillActive"
        :questions="timedDrillQuestions"
        @exit="timedDrillActive = false"
        @finished="handleTimedDrillFinished"
        @jump-card="jumpToCard"
      />

      <!-- 主内容区：左侧题目目录 + 右侧沉浸刷题与知识卡溯源 -->
      <div v-else class="qb-workspace">
        <!-- 左侧题目列表 -->
        <aside class="qb-sidebar">
          <div class="sidebar-head">
            <span>筛选结果（{{ total }} 题）</span>
            <el-button link type="primary" size="small" @click="resetFilters">重置</el-button>
          </div>
          <div v-loading="loading" class="question-list">
            <el-empty v-if="!loading && questions.length === 0" description="暂无匹配题目" :image-size="64" />
            <div
              v-for="(item, idx) in questions"
              :key="item.questionId"
              class="q-list-item"
              :class="{ active: activeQuestion?.questionId === item.questionId }"
              @click="selectQuestion(item)"
            >
              <div class="q-item-top">
                <span class="q-no">#{{ (query.pageNum! - 1) * query.pageSize! + idx + 1 }}</span>
                <el-tag size="small" :type="getSourceTypeMeta(item.sourceType).tagType" effect="light">
                  {{ getSourceTypeMeta(item.sourceType).label }}
                </el-tag>
                <span class="q-type">{{ getQuestionTypeLabel(item.questionType) }}</span>
                <div class="spacer" />
                <span v-if="item.userStat?.favorited === 1" class="fav-star" title="已收藏">★</span>
                <span
                  class="state-dot"
                  :class="item.userStat?.lastIsCorrect === 1 ? 'ok' : item.userStat?.lastIsCorrect === 0 ? 'err' : 'idle'"
                />
              </div>
              <div class="q-item-stem">{{ stripText(item.stem, 52) }}</div>
              <div class="q-item-foot">
                <span>{{ formatSourceBadge(item) }}</span>
                <span v-if="item.cardLinks && item.cardLinks.length > 0" class="card-cnt">
                  🔗 {{ item.cardLinks.length }} 卡
                </span>
              </div>
            </div>
          </div>
          <div class="sidebar-pager">
            <el-pagination
              v-model:current-page="query.pageNum"
              :page-size="query.pageSize"
              :total="total"
              small
              background
              layout="prev, pager, next"
              @current-change="fetchQuestions"
            />
          </div>
        </aside>

        <!-- 右侧刷题与溯源主舞台 -->
        <main class="qb-stage">
          <div v-if="!activeQuestion" class="stage-empty">
            <el-empty description="请从左侧选择一道题目开始刷题" />
          </div>

          <template v-else>
            <!-- 题源与属性头 -->
            <div class="stage-card">
              <div class="provenance-bar">
                <div class="prov-left">
                  <el-tag :type="getSourceTypeMeta(activeQuestion.sourceType).tagType" effect="dark" round>
                    {{ getSourceTypeMeta(activeQuestion.sourceType).label }}
                  </el-tag>
                  <span class="prov-title">{{ formatSourceBadge(activeQuestion) }}</span>
                  <el-tag size="small" effect="plain">{{ activeQuestion.subjectName || '未分类' }}</el-tag>
                  <el-tag size="small" type="info">{{ getQuestionTypeLabel(activeQuestion.questionType) }}</el-tag>
                  <el-tag size="small" :type="activeQuestion.difficultyLevel >= 4 ? 'danger' : 'warning'" effect="plain">
                    难度 {{ activeQuestion.difficultyLevel }} 级
                  </el-tag>
                </div>
                <div class="prov-right">
                  <span v-if="activeQuestion.attemptCount" class="accuracy-chip">
                    全站正确率 {{ Number(activeQuestion.accuracyRate || 0).toFixed(0) }}%
                  </span>
                  <el-button
                    size="small"
                    :type="activeQuestion.userStat?.favorited === 1 ? 'warning' : 'default'"
                    plain
                    @click="toggleFavoriteQuestion"
                  >
                    {{ activeQuestion.userStat?.favorited === 1 ? '★ 已收藏' : '☆ 收藏本题' }}
                  </el-button>
                </div>
              </div>

              <div v-if="activeQuestion.organization || activeQuestion.sourceDetail" class="prov-meta">
                <span v-if="activeQuestion.organization">出题机构：{{ activeQuestion.organization }}</span>
                <span v-if="activeQuestion.editionOrRegion">版本/地区：{{ activeQuestion.editionOrRegion }}</span>
                <span v-if="activeQuestion.sourceDetail">定位出处：{{ activeQuestion.sourceDetail }}</span>
              </div>

              <!-- 共享病例/场景材料 -->
              <div v-if="activeQuestion.materialContent" class="material-panel">
                <div class="mat-header">📋 {{ activeQuestion.materialTitle || '案例/背景材料' }}</div>
                <div class="mat-content markdown-body" v-html="renderSafeMarkdown(activeQuestion.materialContent)" />
              </div>

              <!-- 题干 -->
              <div class="stage-stem markdown-body" v-html="renderSafeMarkdown(activeQuestion.stem)" />

              <!-- 客观题作答区 -->
              <div v-if="activeQuestion.options && activeQuestion.options.length > 0" class="stage-options">
                <div
                  v-for="opt in activeQuestion.options"
                  :key="opt.key"
                  class="stage-option"
                  :class="optionClass(opt.key)"
                  @click="handleOptionClick(opt.key)"
                >
                  <span class="opt-badge">{{ opt.key }}</span>
                  <div class="opt-body markdown-body" v-html="renderSafeMarkdown(opt.text)" />
                </div>
              </div>

              <div v-else-if="activeQuestion.questionType === 'JUDGE'" class="stage-judge">
                <el-button
                  v-for="val in ['正确', '错误']"
                  :key="val"
                  size="large"
                  :type="currentAnswer === val ? 'primary' : 'default'"
                  plain
                  @click="currentAnswer = val"
                >
                  {{ val }}
                </el-button>
              </div>

              <div v-else class="stage-textarea">
                <el-input
                  v-model="currentAnswer"
                  :type="activeQuestion.questionType === 'FILL_BLANK' ? 'text' : 'textarea'"
                  :rows="4"
                  :placeholder="activeQuestion.questionType === 'FILL_BLANK' ? '请输入你的答案' : '写下你的解题要点或伪代码，再对照参考答案自评'"
                />
              </div>

              <!-- 错因预选 + 提交栏 -->
              <div class="stage-submit-bar">
                <div class="submit-left">
                  <template v-if="isObjective(activeQuestion.questionType)">
                    <el-button type="primary" size="large" :loading="submitting" @click="handleSubmitAttempt()">
                      {{ attemptResult ? '再次提交作答' : '提交答案并判分' }}
                    </el-button>
                  </template>
                  <template v-else>
                    <el-button size="large" plain @click="subjectiveRevealed = !subjectiveRevealed">
                      {{ subjectiveRevealed ? '隐藏参考答案' : '展开参考答案' }}
                    </el-button>
                    <el-button v-if="subjectiveRevealed" type="success" size="large" :loading="submitting" @click="handleSubmitAttempt(1)">
                      自评：我答对了
                    </el-button>
                    <el-button v-if="subjectiveRevealed" type="danger" plain size="large" :loading="submitting" @click="handleSubmitAttempt(0)">
                      自评：需要复习
                    </el-button>
                  </template>
                </div>
                <div class="submit-nav">
                  <el-button :disabled="activeIndex <= 0" @click="switchByOffset(-1)">上一题</el-button>
                  <el-button :disabled="activeIndex < 0 || activeIndex >= questions.length - 1" @click="switchByOffset(1)">下一题</el-button>
                </div>
              </div>

              <!-- 判分反馈 & 解析 & 个人心得 -->
              <div v-if="attemptResult || subjectiveRevealed" class="feedback-panel">
                <div v-if="attemptResult" class="grade-banner" :class="attemptResult.isCorrect === 1 ? 'ok' : 'err'">
                  <div class="grade-left">
                    <span class="grade-icon">{{ attemptResult.isCorrect === 1 ? '✅' : '❌' }}</span>
                    <span>{{ attemptResult.isCorrect === 1 ? '回答正确，知识点很扎实！' : '回答有误，快看看下方解析与溯源知识卡吧' }}</span>
                  </div>
                  <div class="grade-std">标准答案：<strong>{{ attemptResult.correctAnswer }}</strong></div>
                </div>
                <div v-else class="grade-banner neutral">
                  <span>参考答案：<strong>{{ activeQuestion.answer }}</strong></span>
                </div>

                <!-- 假会预警 -->
                <el-alert
                  v-if="attemptResult?.fakeMasteryWarning"
                  type="warning"
                  show-icon
                  :closable="false"
                  style="margin-top: 10px"
                >
                  <template #title>
                    <span>⚠️ 假会预警：你曾将关联卡片「{{ attemptResult.fakeMasteryCardTitles.join('、') }}」标为已掌握，但刚做错了这道题！</span>
                  </template>
                  <div style="margin-top: 6px; display: flex; gap: 8px; flex-wrap: wrap">
                    <el-button
                      size="small"
                      type="danger"
                      plain
                      :loading="demotingFakeCards"
                      @click="demoteFakeMasteryCards(attemptResult.fakeMasteryCardIds)"
                    >
                      一键降级为「待巩固」并排入今日复习
                    </el-button>
                    <el-button
                      size="small"
                      type="warning"
                      @click="jumpToCard(attemptResult.fakeMasteryCardIds[0], activeQuestion.subjectId)"
                    >
                      立即回刷该知识卡 →
                    </el-button>
                  </div>
                </el-alert>

                <!-- 错因标签快速归因 -->
                <div v-if="attemptResult && attemptResult.isCorrect === 0" class="mistake-tags-row">
                  <span class="mt-label">标记错因：</span>
                  <el-tag
                    v-for="m in MISTAKE_REASON_OPTIONS"
                    :key="m.value"
                    size="small"
                    :type="selectedMistakeTag === m.value ? 'danger' : 'info'"
                    :effect="selectedMistakeTag === m.value ? 'dark' : 'plain'"
                    class="mt-tag"
                    @click="saveMistakeTag(m.value)"
                  >
                    {{ m.label }}
                  </el-tag>
                </div>

                <!-- 详细解析 -->
                <div v-if="activeQuestion.analysis" class="analysis-block">
                  <h4>详细解析</h4>
                  <div class="markdown-body" v-html="renderSafeMarkdown(activeQuestion.analysis)" />
                </div>

                <!-- 个人解题心得 -->
                <div class="personal-note-block">
                  <div class="note-head">
                    <span>📝 我的解题心得 / 避坑备忘</span>
                    <el-button size="small" type="primary" link :loading="savingNote" @click="savePersonalNote">
                      保存心得
                    </el-button>
                  </div>
                  <el-input
                    v-model="personalNoteDraft"
                    type="textarea"
                    :rows="2"
                    placeholder="记下这道题最容易踩的坑或速记口诀…"
                  />
                </div>

                <!-- 同考点 / 同母题变式强化切换 -->
                <div v-if="relatedQuestions.length > 0" class="related-q-block">
                  <div class="rq-head">🔁 同考点 / 变式题举一反三（杜绝背选项）：</div>
                  <div class="rq-list">
                    <div
                      v-for="rq in relatedQuestions"
                      :key="rq.questionId"
                      class="rq-chip"
                      @click="selectQuestion(rq)"
                    >
                      <el-tag size="small" :type="getSourceTypeMeta(rq.sourceType).tagType" effect="light">
                        {{ formatSourceBadge(rq) }}
                      </el-tag>
                      <span class="rq-stem">{{ stripText(rq.stem, 46) }}</span>
                      <span class="rq-go">换这题练 →</span>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <!-- 反向核心：本题关联知识卡片（双向溯源面板） -->
            <div class="linked-cards-panel">
              <div class="lc-head">
                <div class="lc-title">
                  <span>🔗 本题关联知识卡片（双向溯源）</span>
                  <el-tag size="small" effect="plain" round>{{ linkedCards.length }} 张</el-tag>
                </div>
                <div class="lc-actions">
                  <el-button
                    size="small"
                    type="warning"
                    plain
                    :loading="aiGeneratingCard"
                    @click="handleAiExtractCard"
                  >
                    ✨ AI 由本题提炼知识卡
                  </el-button>
                  <span class="lc-tip">按 K 可一键展开全部背面</span>
                </div>
              </div>

              <el-empty v-if="linkedCards.length === 0" description="本题暂未关联知识卡片" :image-size="52" />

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
                    <el-button link type="primary" size="small" @click="toggleCardPreview(lk.cardId)">
                      {{ expandedCardIds[lk.cardId] ? '收起答案' : '展开背面' }}
                    </el-button>
                    <el-button link type="primary" size="small" @click="jumpToCard(lk.cardId, lk.subjectId)">
                      去刷此卡 →
                    </el-button>
                  </div>
                  <div class="lc-front">{{ lk.cardFront || `知识卡片 #${lk.cardId}` }}</div>
                  <div v-if="lk.relationNote" class="lc-note">考点映射：{{ lk.relationNote }}</div>
                  <div v-if="expandedCardIds[lk.cardId] && lk.cardBack" class="lc-back markdown-body" v-html="renderSafeMarkdown(lk.cardBack)" />
                </div>
              </div>
            </div>
          </template>
        </main>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getSubjectList } from '@/api/learn'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import TimedDrillOverlay from './components/TimedDrillOverlay.vue'
import {
  MISTAKE_REASON_OPTIONS,
  QUESTION_TYPE_OPTIONS,
  SOURCE_TYPE_OPTIONS,
  demoteCardForReview,
  drillLearnerQuestions,
  formatSourceBadge,
  generateLearnerCardFromQuestion,
  getLearnerMistakeStats,
  getLearnerQuestionStats,
  getQuestionLinkedCards,
  getQuestionTypeLabel,
  getRelatedQuestions,
  getRelationRoleMeta,
  getSourceTypeMeta,
  listLearnerSources,
  submitQuestionAttempt,
  updateQuestionUserStat
} from '@/api/questionBank'
import type {
  QuestionAttemptResultVO,
  QuestionBankStatsVO,
  QuestionCardLinkVO,
  QuestionMistakeStatsVO,
  QuestionQueryParams,
  QuestionSourceVO,
  QuestionVO
} from '@/api/questionBank'

const route = useRoute()
const router = useRouter()

const subjects = ref<Array<{ subjectId: number; subjectName: string }>>([])
const sources = ref<QuestionSourceVO[]>([])
const loading = ref(false)
const questions = ref<QuestionVO[]>([])
const total = ref(0)

const stats = reactive<QuestionBankStatsVO>({
  totalQuestions: 0,
  totalSources: 0,
  linkedQuestions: 0,
  unlinkedQuestions: 0,
  pendingRelCount: 0,
  realExamQuestions: 0,
  userAttemptedCount: 0,
  userWrongCount: 0,
  userFavoritedCount: 0
})

const query = reactive<QuestionQueryParams>({
  subjectId: undefined,
  sourceType: undefined,
  sourceId: undefined,
  questionType: undefined,
  cardId: undefined,
  keyword: '',
  userFilter: 'ALL',
  pageNum: 1,
  pageSize: 12
})

const activeQuestion = ref<QuestionVO | null>(null)
const currentAnswer = ref('')
const submitting = ref(false)
const attemptResult = ref<QuestionAttemptResultVO | null>(null)
const subjectiveRevealed = ref(false)
const selectedMistakeTag = ref('')
const personalNoteDraft = ref('')
const savingNote = ref(false)
const expandedCardIds = reactive<Record<number, boolean>>({})
const mistakeStats = ref<QuestionMistakeStatsVO | null>(null)
const relatedQuestions = ref<QuestionVO[]>([])
const timedDrillActive = ref(false)
const timedDrillQuestions = ref<QuestionVO[]>([])
const launchingDrill = ref(false)
const demotingFakeCards = ref(false)
const aiGeneratingCard = ref(false)
let questionEnteredAt = Date.now()

const activeIndex = computed(() => {
  if (!activeQuestion.value) return -1
  return questions.value.findIndex((q) => q.questionId === activeQuestion.value?.questionId)
})

const linkedCards = computed<QuestionCardLinkVO[]>(() => {
  if (attemptResult.value?.linkedCards && attemptResult.value.linkedCards.length > 0) {
    return attemptResult.value.linkedCards
  }
  return activeQuestion.value?.cardLinks || []
})

const isObjective = (type: string) => ['SINGLE', 'MULTIPLE', 'JUDGE', 'FILL_BLANK'].includes(type)

const stripText = (text?: string, maxLen = 50) => {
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

const fetchStats = async () => {
  try {
    const [statsRes, mistakeRes] = await Promise.all([
      getLearnerQuestionStats(),
      getLearnerMistakeStats().catch(() => ({ data: null }))
    ])
    if (statsRes.data) Object.assign(stats, statsRes.data)
    mistakeStats.value = mistakeRes.data || null
  } catch {
    // ignore
  }
}

const loadRelatedQuestions = async (questionId: number) => {
  try {
    const res = await getRelatedQuestions(questionId, 4)
    relatedQuestions.value = res.data || []
  } catch {
    relatedQuestions.value = []
  }
}

const handleUserFilterChange = () => {
  if (query.userFilter !== 'WRONG') {
    query.mistakeReason = undefined
  }
  handleSearch()
}

const toggleMistakeReasonFilter = (reasonKey: string) => {
  if (query.mistakeReason === reasonKey) {
    query.mistakeReason = undefined
  } else {
    query.userFilter = 'WRONG'
    query.mistakeReason = reasonKey
  }
  handleSearch()
}

const clearMistakeReasonFilter = () => {
  query.mistakeReason = undefined
  handleSearch()
}

const startTimedDrill = async (count: number) => {
  launchingDrill.value = true
  try {
    const res = await drillLearnerQuestions({
      ...query,
      pageNum: 1,
      pageSize: count
    })
    const picked = res.data?.records || []
    if (picked.length === 0) {
      ElMessage.warning('当前筛选条件下暂无可抽取的题目')
      return
    }
    timedDrillQuestions.value = picked
    timedDrillActive.value = true
  } finally {
    launchingDrill.value = false
  }
}

const handleTimedDrillFinished = () => {
  fetchStats()
  fetchQuestions()
}

const demoteFakeMasteryCards = async (cardIds: number[]) => {
  if (!cardIds || cardIds.length === 0) return
  demotingFakeCards.value = true
  try {
    await Promise.all(cardIds.map((cid) => demoteCardForReview(cid)))
    ElMessage.success(`已将 ${cardIds.length} 张假会知识卡降级为「待巩固」并排入今日复习`)
  } finally {
    demotingFakeCards.value = false
  }
}

const handleAiExtractCard = async () => {
  if (!activeQuestion.value) return
  aiGeneratingCard.value = true
  try {
    const res = await generateLearnerCardFromQuestion({
      questionId: activeQuestion.value.questionId,
      cardType: 'QA',
      persist: true
    })
    ElMessage.success(`AI 已由本题提炼知识卡 #${res.data?.cardId || ''} 并自动关联`)
    const linkRes = await getQuestionLinkedCards(activeQuestion.value.questionId)
    if (linkRes.data) {
      activeQuestion.value.cardLinks = linkRes.data
      if (attemptResult.value) {
        attemptResult.value.linkedCards = linkRes.data
      }
    }
  } finally {
    aiGeneratingCard.value = false
  }
}

const fetchSubjects = async () => {
  try {
    const res = await getSubjectList()
    subjects.value = (res.data || []) as Array<{ subjectId: number; subjectName: string }>
  } catch {
    subjects.value = []
  }
}

const fetchSources = async () => {
  try {
    const res = await listLearnerSources({
      subjectId: query.subjectId || undefined,
      sourceType: query.sourceType || undefined
    })
    sources.value = res.data || []
  } catch {
    sources.value = []
  }
}

const selectQuestion = (item: QuestionVO) => {
  activeQuestion.value = item
  currentAnswer.value = ''
  attemptResult.value = null
  subjectiveRevealed.value = false
  selectedMistakeTag.value = item.userStat?.lastMistakeReason || ''
  personalNoteDraft.value = item.userStat?.personalNote || ''
  questionEnteredAt = Date.now()
  Object.keys(expandedCardIds).forEach((k) => delete expandedCardIds[Number(k)])
  loadRelatedQuestions(item.questionId)
}

const fetchQuestions = async () => {
  loading.value = true
  try {
    const res = await drillLearnerQuestions(query)
    questions.value = res.data?.records || []
    total.value = res.data?.total || 0
    if (questions.value.length > 0) {
      const keep = activeQuestion.value && questions.value.find((q) => q.questionId === activeQuestion.value?.questionId)
      selectQuestion(keep || questions.value[0])
    } else {
      activeQuestion.value = null
    }
  } finally {
    loading.value = false
  }
}

const handleSubjectChange = () => {
  query.sourceId = undefined
  fetchSources()
  handleSearch()
}

const handleSearch = () => {
  query.pageNum = 1
  fetchQuestions()
}

const clearCardFilter = () => {
  query.cardId = undefined
  router.replace({ query: {} })
  handleSearch()
}

const resetFilters = () => {
  query.subjectId = undefined
  query.sourceType = undefined
  query.sourceId = undefined
  query.questionType = undefined
  query.cardId = undefined
  query.keyword = ''
  query.userFilter = 'ALL'
  query.mistakeReason = undefined
  query.pageNum = 1
  router.replace({ query: {} })
  fetchSources()
  fetchQuestions()
}

const handleOptionClick = (key: string) => {
  if (!activeQuestion.value) return
  if (activeQuestion.value.questionType === 'MULTIPLE') {
    const arr = currentAnswer.value.split(',').map((s) => s.trim()).filter(Boolean)
    const idx = arr.indexOf(key)
    if (idx >= 0) arr.splice(idx, 1)
    else arr.push(key)
    arr.sort()
    currentAnswer.value = arr.join(',')
  } else {
    currentAnswer.value = key
  }
}

const optionClass = (key: string) => {
  const selected = currentAnswer.value.split(',').map((s) => s.trim().toUpperCase()).includes(key.toUpperCase())
  if (!attemptResult.value) return { selected }
  const stdList = (attemptResult.value.correctAnswer || '').split(/[,\s]+/).map((s) => s.trim().toUpperCase())
  const isStd = stdList.includes(key.toUpperCase())
  return {
    selected,
    correct: isStd,
    wrong: selected && !isStd
  }
}

const handleSubmitAttempt = async (selfEval?: number) => {
  if (!activeQuestion.value) return
  if (isObjective(activeQuestion.value.questionType) && !currentAnswer.value.trim()) {
    ElMessage.warning('请先选择或填写你的答案')
    return
  }
  const spent = Math.max(1, Math.round((Date.now() - questionEnteredAt) / 1000))
  submitting.value = true
  try {
    const res = await submitQuestionAttempt(activeQuestion.value.questionId, {
      sourceCardId: query.cardId || null,
      practiceScene: query.userFilter === 'WRONG' ? 'WRONG_RETRY' : 'BANK_DRILL',
      userAnswer: currentAnswer.value.trim() || (selfEval === 1 ? '已掌握' : '未掌握'),
      selfEvalCorrect: selfEval,
      spentSeconds: spent,
      mistakeReasonTag: selectedMistakeTag.value || undefined
    })
    if (res.data) {
      attemptResult.value = res.data
      activeQuestion.value.userStat = res.data.userStat || activeQuestion.value.userStat
      activeQuestion.value.cardLinks = res.data.linkedCards || activeQuestion.value.cardLinks
      fetchStats()
    }
  } finally {
    submitting.value = false
  }
}

const toggleFavoriteQuestion = async () => {
  if (!activeQuestion.value) return
  const nextVal = activeQuestion.value.userStat?.favorited === 1 ? 0 : 1
  const res = await updateQuestionUserStat(activeQuestion.value.questionId, { favorited: nextVal })
  if (res.data) {
    activeQuestion.value.userStat = res.data
    ElMessage.success(nextVal === 1 ? '已加入题目收藏' : '已取消收藏')
    fetchStats()
  }
}

const saveMistakeTag = async (tag: string) => {
  if (!activeQuestion.value) return
  selectedMistakeTag.value = tag
  const res = await updateQuestionUserStat(activeQuestion.value.questionId, { lastMistakeReason: tag })
  if (res.data) {
    activeQuestion.value.userStat = res.data
    ElMessage.success('已记录错因归类')
  }
}

const savePersonalNote = async () => {
  if (!activeQuestion.value) return
  savingNote.value = true
  try {
    const res = await updateQuestionUserStat(activeQuestion.value.questionId, { personalNote: personalNoteDraft.value })
    if (res.data) {
      activeQuestion.value.userStat = res.data
      ElMessage.success('解题心得已保存')
    }
  } finally {
    savingNote.value = false
  }
}

const toggleCardPreview = (cardId: number) => {
  expandedCardIds[cardId] = !expandedCardIds[cardId]
}

const jumpToCard = (cardId?: number, subjectId?: number) => {
  if (!cardId) return
  router.push({
    path: '/learn/study',
    query: {
      cardId: String(cardId),
      ...(subjectId ? { subjectId: String(subjectId) } : {})
    }
  })
}

const switchByOffset = (delta: number) => {
  const nextIdx = activeIndex.value + delta
  if (nextIdx >= 0 && nextIdx < questions.value.length) {
    selectQuestion(questions.value[nextIdx])
  }
}

const handleKeydown = (e: KeyboardEvent) => {
  if (timedDrillActive.value || !activeQuestion.value) return
  const target = e.target as HTMLElement | null
  if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT')) return
  if (e.ctrlKey || e.metaKey || e.altKey) return

  const key = e.key
  if (key === 'ArrowLeft') {
    e.preventDefault()
    switchByOffset(-1)
    return
  }
  if (key === 'ArrowRight') {
    e.preventDefault()
    switchByOffset(1)
    return
  }
  if (key === 's' || key === 'S') {
    e.preventDefault()
    toggleFavoriteQuestion()
    return
  }
  if (key === 'k' || key === 'K') {
    e.preventDefault()
    const anyCollapsed = linkedCards.value.some((lk) => !expandedCardIds[lk.cardId])
    linkedCards.value.forEach((lk) => {
      expandedCardIds[lk.cardId] = anyCollapsed
    })
    return
  }
  if (key === 'Enter' && isObjective(activeQuestion.value.questionType) && currentAnswer.value.trim()) {
    e.preventDefault()
    handleSubmitAttempt()
    return
  }
  const opts = activeQuestion.value.options || []
  if (opts.length > 0) {
    const upper = key.toUpperCase()
    const numMap: Record<string, string> = { '1': 'A', '2': 'B', '3': 'C', '4': 'D', '5': 'E' }
    const mapped = numMap[key] || upper
    if (opts.some((o) => o.key.toUpperCase() === mapped)) {
      e.preventDefault()
      handleOptionClick(mapped)
    }
  }
}

onMounted(async () => {
  window.addEventListener('keydown', handleKeydown)
  const cardIdParam = Number(route.query.cardId)
  if (cardIdParam > 0) query.cardId = cardIdParam
  const subjectIdParam = Number(route.query.subjectId)
  if (subjectIdParam > 0) query.subjectId = subjectIdParam
  await Promise.all([fetchStats(), fetchSubjects(), fetchSources()])
  await fetchQuestions()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<style scoped lang="scss">
.qb-page {
  min-height: 100vh;
  background: #f5f7fb;
  padding-bottom: 40px;
}

.qb-nav {
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  position: sticky;
  top: 0;
  z-index: 20;
  .nav-inner {
    max-width: 1440px;
    margin: 0 auto;
    padding: 12px 24px;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
  }
  .nav-left {
    display: flex;
    align-items: center;
    gap: 12px;
    h1 {
      margin: 0;
      font-size: 19px;
      color: #1e293b;
    }
  }
  .nav-stats {
    display: flex;
    gap: 16px;
  }
  .mini-kpi {
    display: flex;
    flex-direction: column;
    align-items: center;
    min-width: 58px;
    .k-val { font-size: 17px; font-weight: 700; color: #334155; }
    .k-lbl { font-size: 11px; color: #94a3b8; }
    &.hot .k-val { color: #ef4444; }
    &.ok .k-val { color: #10b981; }
    &.err .k-val { color: #f59e0b; }
  }
}

.qb-container {
  max-width: 1440px;
  margin: 18px auto 0;
  padding: 0 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.qb-filter-card {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #ebeef5;
  padding: 14px 16px;
  .filter-row {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
  }
}

.spacer { flex: 1; }

.qb-workspace {
  display: grid;
  grid-template-columns: 350px 1fr;
  gap: 18px;
  align-items: start;
}

.qb-sidebar {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #ebeef5;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  .sidebar-head {
    padding: 12px 14px;
    border-bottom: 1px solid #f1f5f9;
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-size: 13.5px;
    font-weight: 600;
    color: #334155;
  }
  .question-list {
    max-height: calc(100vh - 280px);
    overflow-y: auto;
    padding: 8px;
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .sidebar-pager {
    padding: 10px;
    border-top: 1px solid #f1f5f9;
    display: flex;
    justify-content: center;
  }
}

.q-list-item {
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 10px 12px;
  cursor: pointer;
  transition: all 0.15s;
  background: #fff;
  &:hover { border-color: #818cf8; background: #fafbff; }
  &.active { border-color: #4f46e5; background: #eef2ff; }
  .q-item-top {
    display: flex;
    align-items: center;
    gap: 6px;
    margin-bottom: 6px;
    .q-no { font-weight: 700; font-size: 12px; color: #4f46e5; }
    .q-type { font-size: 11.5px; color: #64748b; }
    .fav-star { color: #f59e0b; font-size: 13px; }
    .state-dot {
      width: 8px;
      height: 8px;
      border-radius: 50%;
      &.ok { background: #10b981; }
      &.err { background: #ef4444; }
      &.idle { background: #cbd5e1; }
    }
  }
  .q-item-stem {
    font-size: 13px;
    color: #1e293b;
    line-height: 1.45;
    margin-bottom: 6px;
  }
  .q-item-foot {
    display: flex;
    justify-content: space-between;
    font-size: 11.5px;
    color: #94a3b8;
    .card-cnt { color: #4f46e5; font-weight: 600; }
  }
}

.qb-stage {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.stage-empty {
  background: #fff;
  border-radius: 14px;
  padding: 48px 0;
  border: 1px solid #ebeef5;
}

.stage-card {
  background: #fff;
  border-radius: 16px;
  border: 1px solid #ebeef5;
  padding: 22px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.provenance-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  .prov-left, .prov-right {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
  }
  .prov-title {
    font-weight: 700;
    color: #1e293b;
    font-size: 14.5px;
  }
  .accuracy-chip {
    font-size: 12.5px;
    color: #64748b;
    background: #f1f5f9;
    padding: 3px 10px;
    border-radius: 999px;
  }
}

.prov-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 12.5px;
  color: #64748b;
  background: #f8fafc;
  padding: 8px 12px;
  border-radius: 8px;
}

.material-panel {
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-radius: 12px;
  padding: 14px 16px;
  .mat-header {
    font-weight: 700;
    color: #92400e;
    margin-bottom: 6px;
    font-size: 14px;
  }
  .mat-content {
    color: #78350f;
    font-size: 14px;
    line-height: 1.7;
  }
}

.stage-stem {
  font-size: 16px;
  line-height: 1.75;
  color: #0f172a;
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
  padding: 12px 16px;
  border-radius: 12px;
  border: 1.5px solid #e2e8f0;
  background: #f8fafc;
  cursor: pointer;
  transition: all 0.15s;
  &:hover { border-color: #818cf8; background: #eef2ff; }
  &.selected { border-color: #4f46e5; background: #eef2ff; }
  &.correct { border-color: #10b981; background: #ecfdf5; }
  &.wrong { border-color: #ef4444; background: #fef2f2; }
  .opt-badge {
    width: 28px;
    height: 28px;
    border-radius: 50%;
    background: #fff;
    border: 1px solid #cbd5e1;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 13px;
    flex-shrink: 0;
  }
  &.selected .opt-badge { background: #4f46e5; border-color: #4f46e5; color: #fff; }
  &.correct .opt-badge { background: #10b981; border-color: #10b981; color: #fff; }
  &.wrong .opt-badge { background: #ef4444; border-color: #ef4444; color: #fff; }
  .opt-body { flex: 1; font-size: 14.5px; line-height: 1.6; }
}

.stage-judge {
  display: flex;
  gap: 12px;
}

.stage-submit-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 6px;
  .submit-left, .submit-nav {
    display: flex;
    gap: 10px;
  }
}

.feedback-panel {
  border-top: 1px solid #f1f5f9;
  padding-top: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.grade-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-radius: 10px;
  font-size: 14px;
  &.ok { background: #ecfdf5; color: #047857; border: 1px solid #a7f3d0; }
  &.err { background: #fef2f2; color: #b91c1c; border: 1px solid #fecaca; }
  &.neutral { background: #eef2ff; color: #3730a3; border: 1px solid #c7d2fe; }
  .grade-left { display: flex; align-items: center; gap: 8px; font-weight: 600; }
}

.mistake-tags-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  .mt-label { font-size: 13px; color: #64748b; }
  .mt-tag { cursor: pointer; }
}

.analysis-block {
  background: #f8fafc;
  border-radius: 10px;
  padding: 14px 16px;
  h4 { margin: 0 0 8px; font-size: 14px; color: #1e293b; }
  font-size: 14px;
  line-height: 1.7;
  color: #334155;
}

.personal-note-block {
  background: #fefce8;
  border: 1px solid #fef08a;
  border-radius: 10px;
  padding: 12px 14px;
  .note-head {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 8px;
    font-size: 13px;
    font-weight: 600;
    color: #854d0e;
  }
}

.linked-cards-panel {
  background: #fff;
  border-radius: 16px;
  border: 1px solid #ebeef5;
  padding: 18px 22px;
  .lc-head {
    display: flex;
    justify-content: space-between;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
    margin-bottom: 14px;
    .lc-title {
      display: flex;
      align-items: center;
      gap: 8px;
      font-size: 15px;
      font-weight: 700;
      color: #1e293b;
    }
    .lc-tip { font-size: 12px; color: #94a3b8; }
  }
}

.lc-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 12px;
}

.lc-card {
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 12px 14px;
  background: #fafbff;
  display: flex;
  flex-direction: column;
  gap: 8px;
  .lc-card-top {
    display: flex;
    align-items: center;
    gap: 6px;
    flex-wrap: wrap;
  }
  .mastery-pill {
    font-size: 11px;
    padding: 2px 8px;
    border-radius: 999px;
    &.m-ok { background: #ecfdf5; color: #059669; }
    &.m-warn { background: #fffbeb; color: #d97706; }
    &.m-idle { background: #f1f5f9; color: #64748b; }
  }
  .lc-front {
    font-size: 14px;
    font-weight: 600;
    color: #0f172a;
    line-height: 1.5;
  }
  .lc-note {
    font-size: 12.5px;
    color: #4f46e5;
    background: #eef2ff;
    padding: 5px 8px;
    border-radius: 6px;
  }
  .lc-back {
    font-size: 13px;
    line-height: 1.65;
    color: #334155;
    background: #fff;
    border: 1px dashed #cbd5e1;
    border-radius: 8px;
    padding: 10px 12px;
  }
}

@media (max-width: 1024px) {
  .qb-workspace {
    grid-template-columns: 1fr;
  }
}

.mistake-stats-bar {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed #e2e8f0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  .ms-title {
    font-size: 12.5px;
    font-weight: 600;
    color: #475569;
  }
  .ms-chip {
    cursor: pointer;
  }
}

.related-q-block {
  background: #f0f9ff;
  border: 1px solid #bae6fd;
  border-radius: 10px;
  padding: 12px 14px;
  .rq-head {
    font-size: 13px;
    font-weight: 700;
    color: #0369a1;
    margin-bottom: 8px;
  }
  .rq-list {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .rq-chip {
    display: flex;
    align-items: center;
    gap: 8px;
    background: #fff;
    padding: 7px 10px;
    border-radius: 8px;
    border: 1px solid #e0f2fe;
    cursor: pointer;
    transition: border-color 0.15s;
    &:hover { border-color: #0284c7; }
    .rq-stem { flex: 1; font-size: 13px; color: #1e293b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .rq-go { font-size: 12px; color: #0284c7; font-weight: 600; flex-shrink: 0; }
  }
}

.lc-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
</style>
