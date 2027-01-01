<template>
  <div class="fav-q-section">
    <div class="fq-head">
      <span class="fq-title">⭐ 收藏的题目（{{ total }} 道）</span>
      <el-button
        size="small"
        type="primary"
        plain
        @click="router.push({ path: '/learn/question-bank', query: { userFilter: 'FAVORITED' } })"
      >
        前往题库刷收藏题 →
      </el-button>
    </div>

    <el-empty v-if="!loading && questions.length === 0" description="暂无收藏的题目，刷题时按 S 或点「收藏」即可加入" :image-size="52" />

    <el-table v-else v-loading="loading" :data="questions" border stripe class="fq-table">
      <el-table-column prop="questionId" label="ID" width="72" align="center" />
      <el-table-column label="题干与题源" min-width="320">
        <template #default="{ row }">
          <div class="fq-badges">
            <el-tag size="small" effect="plain" round>{{ row.subjectName || '未分类' }}</el-tag>
            <el-tag size="small" :type="getSourceTypeMeta(row.sourceType).tagType" effect="light">
              {{ formatSourceBadge(row) }}
            </el-tag>
            <el-tag size="small" type="info">{{ getQuestionTypeLabel(row.questionType) }}</el-tag>
          </div>
          <div class="fq-stem">{{ stripText(row.stem, 96) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="最近状态" width="110" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.userStat?.lastIsCorrect === 1" size="small" type="success" effect="light">上次做对</el-tag>
          <el-tag v-else-if="row.userStat?.lastIsCorrect === 0" size="small" type="danger" effect="light">上次做错</el-tag>
          <el-tag v-else size="small" type="info" effect="plain">未作答</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="160" align="center" fixed="right">
        <template #default="{ row }">
          <el-button
            link
            type="primary"
            @click="router.push({ path: '/learn/question-bank', query: { userFilter: 'FAVORITED', ...(row.subjectId ? { subjectId: String(row.subjectId) } : {}) } })"
          >
            去刷此题
          </el-button>
          <el-button link type="danger" @click="unfavorite(row)">取消收藏</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  drillLearnerQuestions,
  formatSourceBadge,
  getQuestionTypeLabel,
  getSourceTypeMeta,
  updateQuestionUserStat
} from '@/api/questionBank'
import type { QuestionVO } from '@/api/questionBank'

const router = useRouter()
const loading = ref(false)
const questions = ref<QuestionVO[]>([])
const total = ref(0)

const stripText = (text?: string, maxLen = 96) => {
  if (!text) return ''
  const clean = text.replace(/[#*`>$\n\r]/g, ' ').replace(/\s+/g, ' ').trim()
  return clean.length > maxLen ? `${clean.slice(0, maxLen)}…` : clean
}

const loadFavoritedQuestions = async () => {
  loading.value = true
  try {
    const res = await drillLearnerQuestions({ userFilter: 'FAVORITED', pageNum: 1, pageSize: 20 })
    questions.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    questions.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

const unfavorite = async (q: QuestionVO) => {
  await updateQuestionUserStat(q.questionId, { favorited: 0 })
  ElMessage.success('已取消题目收藏')
  await loadFavoritedQuestions()
}

onMounted(() => {
  loadFavoritedQuestions()
})
</script>

<style scoped lang="scss">
.fav-q-section {
  margin-top: 22px;
  padding-top: 16px;
  border-top: 1px dashed var(--el-border-color-lighter);
}

.fq-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  .fq-title {
    font-size: 14px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }
}

.fq-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-bottom: 4px;
}

.fq-stem {
  font-size: 13px;
  color: var(--el-text-color-primary);
  line-height: 1.5;
}
</style>
