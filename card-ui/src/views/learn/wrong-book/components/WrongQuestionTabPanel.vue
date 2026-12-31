<template>
  <div class="wq-panel">
    <div class="wq-toolbar">
      <div class="wq-left">
        <div class="wq-kpi">
          <span class="lbl">待攻克错题</span>
          <strong class="num danger">{{ total }}</strong>
        </div>
        <el-select v-model="query.subjectId" placeholder="全部科目" clearable style="width: 150px" @change="handleSearch">
          <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
        </el-select>
        <el-select v-model="query.mistakeReason" placeholder="全部错因" clearable style="width: 150px" @change="handleSearch">
          <el-option v-for="m in MISTAKE_REASON_OPTIONS" :key="m.value" :label="m.label" :value="m.value" />
        </el-select>
      </div>
      <div class="wq-right">
        <el-button
          type="primary"
          size="small"
          @click="router.push({ path: '/learn/question-bank', query: { userFilter: 'WRONG' } })"
        >
          进入题库错题专练 →
        </el-button>
      </div>
    </div>

    <el-table v-loading="loading" :data="questions" border stripe class="wq-table">
      <el-table-column prop="questionId" label="ID" width="70" align="center" />
      <el-table-column label="题干与题源" min-width="320">
        <template #default="{ row }">
          <div class="wq-stem-cell">
            <div class="wq-badges">
              <el-tag size="small" effect="plain" round>{{ row.subjectName || '未分类' }}</el-tag>
              <el-tag size="small" :type="getSourceTypeMeta(row.sourceType).tagType" effect="light">
                {{ formatSourceBadge(row) }}
              </el-tag>
              <el-tag size="small" type="info">{{ getQuestionTypeLabel(row.questionType) }}</el-tag>
            </div>
            <div class="wq-stem">{{ stripText(row.stem, 96) }}</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="最近错因" width="128" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.userStat?.lastMistakeReason" size="small" type="danger" effect="light">
            {{ mistakeLabel(row.userStat.lastMistakeReason) }}
          </el-tag>
          <span v-else class="muted">未归类</span>
        </template>
      </el-table-column>
      <el-table-column label="关联知识卡（溯源补弱）" min-width="230">
        <template #default="{ row }">
          <div v-if="row.cardLinks && row.cardLinks.length > 0" class="wq-cards">
            <el-tag
              v-for="lk in row.cardLinks.slice(0, 2)"
              :key="`${lk.cardId}-${lk.optionKey || ''}`"
              size="small"
              type="primary"
              effect="plain"
              class="card-link-tag"
              @click="jumpToCard(lk.cardId, lk.subjectId)"
            >
              {{ stripText(lk.cardFront || `卡片 #${lk.cardId}`, 18) }} →
            </el-tag>
          </div>
          <span v-else class="muted">暂未关联卡片</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="goPracticeQuestion(row)">重做此题</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="wq-pager">
      <el-pagination
        v-model:current-page="query.pageNum"
        :page-size="query.pageSize"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="loadWrongQuestions"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  MISTAKE_REASON_OPTIONS,
  drillLearnerQuestions,
  formatSourceBadge,
  getQuestionTypeLabel,
  getSourceTypeMeta
} from '@/api/questionBank'
import type { QuestionQueryParams, QuestionVO } from '@/api/questionBank'

defineProps<{
  subjects: Array<{ subjectId: number; subjectName: string }>
}>()

const emit = defineEmits<{
  (e: 'total-change', total: number): void
}>()

const router = useRouter()
const loading = ref(false)
const questions = ref<QuestionVO[]>([])
const total = ref(0)

const query = reactive<QuestionQueryParams>({
  subjectId: undefined,
  mistakeReason: undefined,
  userFilter: 'WRONG',
  pageNum: 1,
  pageSize: 12
})

const stripText = (text?: string, maxLen = 96) => {
  if (!text) return ''
  const clean = text.replace(/[#*`>$\n\r]/g, ' ').replace(/\s+/g, ' ').trim()
  return clean.length > maxLen ? `${clean.slice(0, maxLen)}…` : clean
}

const mistakeLabel = (code?: string) => {
  if (!code) return '未归类'
  return MISTAKE_REASON_OPTIONS.find((m) => m.value === code)?.label || code
}

const loadWrongQuestions = async () => {
  loading.value = true
  try {
    const res = await drillLearnerQuestions(query)
    questions.value = res.data?.records || []
    total.value = res.data?.total || 0
    emit('total-change', total.value)
  } catch {
    questions.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.pageNum = 1
  loadWrongQuestions()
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

const goPracticeQuestion = (q: QuestionVO) => {
  router.push({
    path: '/learn/question-bank',
    query: {
      userFilter: 'WRONG',
      ...(q.subjectId ? { subjectId: String(q.subjectId) } : {})
    }
  })
}

onMounted(() => {
  loadWrongQuestions()
})

defineExpose({ reload: loadWrongQuestions })
</script>

<style scoped lang="scss">
.wq-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.wq-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;

  .wq-left,
  .wq-right {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
  }

  .wq-kpi {
    display: flex;
    align-items: baseline;
    gap: 6px;
    .lbl { font-size: 13px; color: var(--el-text-color-secondary); }
    .num.danger { font-size: 18px; color: var(--el-color-danger); }
  }
}

.wq-stem-cell {
  display: flex;
  flex-direction: column;
  gap: 5px;

  .wq-badges {
    display: flex;
    flex-wrap: wrap;
    gap: 5px;
  }

  .wq-stem {
    font-size: 13px;
    color: var(--el-text-color-primary);
    line-height: 1.5;
  }
}

.wq-cards {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.card-link-tag {
  cursor: pointer;
}

.muted {
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}

.wq-pager {
  display: flex;
  justify-content: flex-end;
}
</style>
