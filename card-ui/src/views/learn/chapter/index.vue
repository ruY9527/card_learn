<template>
  <div class="chapter-study-page">
    <header class="page-nav">
      <el-button text @click="$router.push('/learn')">
        <el-icon><ArrowLeft /></el-icon>返回
      </el-button>
      <h1>按章节学习</h1>
      <el-select v-model="subjectId" placeholder="请选择科目" clearable style="width: 220px" @change="loadTree">
        <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
      </el-select>
    </header>

    <div class="chapter-body">
      <el-empty v-if="!subjectId" description="请先选择科目" />
      <el-empty v-else-if="!loading && tree.length === 0" description="该科目暂未维护章节目录" />
      <div v-else class="chapter-list">
        <div v-for="node in flatten(tree)" :key="node.chapterId" class="chapter-row" :class="{ child: node.parentId !== 0 }">
          <div class="chapter-main">
            <div class="chapter-title">
              <span class="chapter-name">{{ node.chapterName }}</span>
              <el-tag size="small" type="info">{{ node.totalCards }} 张卡</el-tag>
              <el-tag
                v-if="chapterQuestionMap[node.chapterId]?.totalCount"
                size="small"
                type="warning"
                effect="light"
              >
                {{ chapterQuestionMap[node.chapterId].totalCount }} 道题
                <template v-if="chapterQuestionMap[node.chapterId].realExamCount > 0">
                  （含 {{ chapterQuestionMap[node.chapterId].realExamCount }} 真题）
                </template>
              </el-tag>
              <el-tag
                v-if="chapterQuestionMap[node.chapterId]?.attemptedCount"
                size="small"
                :type="chapterQuestionMap[node.chapterId].accuracyRate >= 80 ? 'success' : 'danger'"
                effect="plain"
              >
                刷题正确率 {{ chapterQuestionMap[node.chapterId].accuracyRate }}%
              </el-tag>
            </div>
            <el-progress
              :percentage="Math.round(node.masteryRate)"
              :stroke-width="10"
              :color="node.masteryRate >= 80 ? '#67c23a' : node.masteryRate >= 50 ? '#e6a23c' : '#f56c6c'"
            />
            <div class="chapter-meta">
              已掌握 {{ node.masteredCards }} · 待复习 {{ node.dueCards }} · 掌握率 {{ node.masteryRate }}%
            </div>
          </div>
          <div class="chapter-actions">
            <el-button
              type="primary"
              plain
              :disabled="node.totalCards === 0"
              @click="startChapter(node)"
            >
              开始本章刷卡
            </el-button>
            <el-button
              v-if="chapterQuestionMap[node.chapterId]?.totalCount"
              type="warning"
              plain
              @click="startChapterQuestions(node)"
            >
              刷本章题 ({{ chapterQuestionMap[node.chapterId].totalCount }})
            </el-button>
          </div>
        </div>
        <el-button class="unclassified" plain @click="startUnclassified">
          学习未归类卡片（兜底分组）
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { getSubjectList } from '@/api/content'
import { getChapterTree } from '@/api/deepStudy'
import type { ChapterTreeVO } from '@/api/deepStudy'
import { getChapterQuestionSummaries } from '@/api/questionBank'
import type { ChapterQuestionSummaryVO } from '@/api/questionBank'

const router = useRouter()
const subjects = ref<any[]>([])
const subjectId = ref<number | undefined>(undefined)
const tree = ref<ChapterTreeVO[]>([])
const chapterQuestionMap = ref<Record<number, ChapterQuestionSummaryVO>>({})
const loading = ref(false)

const flatten = (nodes: ChapterTreeVO[]): ChapterTreeVO[] => {
  const result: ChapterTreeVO[] = []
  const walk = (list: ChapterTreeVO[]) => {
    list.forEach((node) => {
      result.push(node)
      if (node.children && node.children.length > 0) walk(node.children)
    })
  }
  walk(nodes)
  return result
}

const loadTree = async () => {
  if (!subjectId.value) {
    tree.value = []
    chapterQuestionMap.value = {}
    return
  }
  loading.value = true
  try {
    const [treeRes, qSumRes] = await Promise.all([
      getChapterTree(subjectId.value),
      getChapterQuestionSummaries(subjectId.value).catch(() => ({ data: [] as ChapterQuestionSummaryVO[] }))
    ])
    tree.value = treeRes.data || []
    const map: Record<number, ChapterQuestionSummaryVO> = {}
    ;(qSumRes.data || []).forEach((item) => {
      map[item.chapterId] = item
    })
    chapterQuestionMap.value = map
  } finally {
    loading.value = false
  }
}

const startChapter = (node: ChapterTreeVO) => {
  router.push(`/learn/study/${node.subjectId}?chapterId=${node.chapterId}`)
}

const startChapterQuestions = (node: ChapterTreeVO) => {
  router.push({
    path: '/learn/question-bank',
    query: {
      subjectId: String(node.subjectId),
      chapterId: String(node.chapterId)
    }
  })
}

const startUnclassified = () => {
  if (!subjectId.value) return
  // chapterId=0 由前端透传空值，学习页会展示未归类卡片分组
  router.push(`/learn/study/${subjectId.value}?chapterId=0`)
}

onMounted(async () => {
  try {
    const res = await getSubjectList()
    subjects.value = res.data || []
    if (subjects.value.length > 0) {
      subjectId.value = subjects.value[0].subjectId
      loadTree()
    }
  } catch {
    subjects.value = []
  }
})
</script>

<style scoped lang="scss">
.chapter-study-page {
  min-height: 100vh;
  background: #f5f7fb;
}

.page-nav {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 20px 24px;
  display: flex;
  align-items: center;
  gap: 18px;

  h1 {
    flex: 1;
    margin: 0;
    font-size: 20px;
    color: #1a1a2e;
  }
}

.chapter-body {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 24px 48px;
}

.chapter-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.chapter-row {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 18px 22px;
  background: #fff;
  border: 1px solid #eef0f6;
  border-radius: 14px;
  box-shadow: 0 4px 16px rgba(26, 29, 38, 0.04);

  &.child {
    margin-left: 32px;
    background: #fafbff;
  }

  .chapter-main {
    flex: 1;
  }

  .chapter-title {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 10px;
  }

  .chapter-name {
    font-size: 16px;
    font-weight: 600;
    color: var(--el-text-color-primary, #1a1a2e);
  }

  .chapter-meta {
    margin-top: 8px;
    font-size: 12px;
    color: var(--el-text-color-secondary, #909399);
  }
}

.unclassified {
  margin-top: 8px;
  align-self: flex-start;
}
@media (max-width: 768px) {
  .chapter-page { padding: 12px; }
}
</style>
