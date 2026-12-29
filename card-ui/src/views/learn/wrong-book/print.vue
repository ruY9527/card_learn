<template>
  <div class="print-page">
    <!-- 打印前控制栏：不随打印输出 -->
    <div class="no-print print-toolbar">
      <div class="toolbar-left">
        <el-button link @click="$router.push('/learn/wrong-book')">返回错题本与卡组</el-button>
        <span class="toolbar-title">{{ pageTitle }}</span>
      </div>
      <div class="toolbar-controls">
        <div class="control-group" v-if="mode !== 'deck'">
          <span class="control-label">模式</span>
          <el-button size="small" :type="mode === 'wrong' ? 'primary' : 'default'" @click="switchMode('wrong')">错题本</el-button>
          <el-button size="small" :type="mode === 'favorite' ? 'primary' : 'default'" @click="switchMode('favorite')">我的收藏</el-button>
        </div>
        <div class="control-group">
          <span class="control-label">答案</span>
          <el-button size="small" :type="showAnswer ? 'primary' : 'default'" @click="showAnswer = true">显示答案</el-button>
          <el-button size="small" :type="!showAnswer ? 'primary' : 'default'" @click="showAnswer = false">遮挡自测</el-button>
        </div>
        <div class="control-group">
          <span class="control-label">排版</span>
          <el-button size="small" :type="!twoColumn ? 'primary' : 'default'" @click="twoColumn = false">单栏</el-button>
          <el-button size="small" :type="twoColumn ? 'primary' : 'default'" @click="twoColumn = true">双栏紧凑</el-button>
        </div>
        <div class="control-group" v-if="mode !== 'deck'">
          <span class="control-label">附注</span>
          <el-button size="small" :type="showMeta ? 'primary' : 'default'" @click="showMeta = !showMeta">
            {{ mode === 'wrong' ? '失败次数' : '个人备注' }}
          </el-button>
        </div>
        <div class="control-group">
          <span class="control-label">封面</span>
          <el-input v-model="customTitle" size="small" placeholder="自定义讲义标题" style="width: 170px" clearable />
          <el-input v-model="customSubtitle" size="small" placeholder="副标题（可选）" style="width: 150px" clearable />
        </div>
        <el-button type="primary" size="small" @click="doPrint">打印 / 导出 PDF</el-button>
      </div>
    </div>

    <div class="print-sheet" :class="{ 'two-column': twoColumn }">
      <header class="sheet-header">
        <h1>{{ displayTitle }}</h1>
        <p v-if="customSubtitle.trim()" class="sheet-subtitle">{{ customSubtitle.trim() }}</p>
        <p class="sheet-meta">
          生成日期 {{ generatedDate }} · 共 {{ items.length }} 张卡片
          · 预计约 {{ estimatedPages }} 页 A4
          · {{ showAnswer ? '含参考答案' : '遮挡答案自测模式' }}
        </p>
      </header>

      <div v-if="loading" class="sheet-empty">正在加载打印讲义…</div>
      <div v-else-if="items.length === 0" class="sheet-empty">{{ emptyText }}</div>

      <section v-for="(item, idx) in items" :key="item.cardId" class="print-card">
        <div class="card-head">
          <span class="card-index">{{ idx + 1 }}.</span>
          <span class="card-tag">{{ item.subjectName || '知识点' }}</span>
          <span v-if="showMeta && mode === 'wrong'" class="card-metrics">连续失败 {{ item.failStreak || 0 }} 次</span>
          <span v-if="showMeta && mode === 'favorite' && item.remark" class="card-metrics">备注：{{ item.remark }}</span>
        </div>
        <div class="card-front">{{ item.frontContent }}</div>
        <div class="card-back" :class="{ 'answer-hidden': !showAnswer }">
          <template v-if="showAnswer">{{ item.backContent || '（暂无参考答案）' }}</template>
          <template v-else><span class="mask-label">答案已遮挡 · 先自测再核对</span></template>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDeckCards, getFavoriteList, getWrongBookList } from '@/api/deepStudy'

type PrintMode = 'wrong' | 'favorite' | 'deck'

interface PrintCardItem {
  cardId: number
  subjectName?: string
  frontContent: string
  backContent?: string
  failStreak?: number
  remark?: string
}

const route = useRoute()
const router = useRouter()

const resolveMode = (raw: unknown): PrintMode => {
  if (raw === 'favorite') return 'favorite'
  if (raw === 'deck') return 'deck'
  return 'wrong'
}

const mode = ref<PrintMode>(resolveMode(route.query.mode))
const loading = ref(false)
const customTitle = ref('')
const customSubtitle = ref('')
const displayTitle = computed(() => customTitle.value.trim() || pageTitle.value)
const estimatedPages = computed(() => {
  const perPage = twoColumn.value ? (showAnswer.value ? 10 : 16) : (showAnswer.value ? 5 : 8)
  return Math.max(1, Math.ceil(items.value.length / perPage))
})
const items = ref<PrintCardItem[]>([])
const showAnswer = ref(true)
const twoColumn = ref(false)
const showMeta = ref(true)

const generatedDate = new Date().toLocaleDateString('zh-CN')
const deckName = computed(() => (typeof route.query.deckName === 'string' ? route.query.deckName : '自定义卡组'))
const pageTitle = computed(() => {
  if (mode.value === 'favorite') return '收藏夹 A4 打印自测讲义'
  if (mode.value === 'deck') return `${deckName.value} · A4 打印自测讲义`
  return '错题本 A4 打印自测讲义'
})
const emptyText = computed(() => {
  if (mode.value === 'favorite') return '当前收藏夹为空，暂无可打印的收藏卡片。'
  if (mode.value === 'deck') return '当前卡组暂无卡片可打印。'
  return '当前错题本为空，暂无可打印的错题卡片。'
})

const parsePositiveInt = (raw: unknown): number | undefined => {
  const num = Number(raw)
  return Number.isFinite(num) && num > 0 ? Math.floor(num) : undefined
}

const loadItems = async () => {
  loading.value = true
  const subjectId = parsePositiveInt(route.query.subjectId)
  const deckId = parsePositiveInt(route.query.deckId)
  const limit = Math.min(parsePositiveInt(route.query.limit) || 100, 200)
  try {
    if (mode.value === 'deck') {
      items.value = deckId ? (await getDeckCards(deckId)).data || [] : []
    } else if (mode.value === 'favorite') {
      items.value = (await getFavoriteList({ subjectId, pageNum: 1, pageSize: limit })).data?.records || []
    } else {
      items.value = (await getWrongBookList({ subjectId, pageNum: 1, pageSize: limit })).data?.records || []
    }
  } finally {
    loading.value = false
  }
}

const switchMode = (nextMode: 'wrong' | 'favorite') => {
  if (mode.value === nextMode) return
  mode.value = nextMode
  router.replace({ path: '/learn/wrong-book/print', query: { ...route.query, mode: nextMode } })
}

const doPrint = () => window.print()

watch(() => [route.query.mode, route.query.subjectId, route.query.deckId], () => {
  mode.value = resolveMode(route.query.mode)
  loadItems()
})
onMounted(loadItems)
</script>

<style scoped>
.print-page { min-height: 100vh; background: #f5f7fb; padding: 16px 20px 40px; }
.print-toolbar {
  max-width: 1080px; margin: 0 auto 16px; padding: 12px 16px; background: #fff;
  border: 1px solid #e6eaf2; border-radius: 10px;
  display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap;
}
.toolbar-left, .toolbar-controls, .control-group { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.toolbar-title { font-weight: 600; color: #1f2937; }
.control-label { font-size: 12px; color: #6b7280; }
.print-sheet {
  max-width: 210mm; margin: 0 auto; background: #fff; padding: 18mm 16mm;
  border-radius: 8px; box-shadow: 0 2px 12px rgba(15, 23, 42, 0.06);
}
.sheet-header { border-bottom: 2px solid #1f2937; padding-bottom: 10px; margin-bottom: 16px; }
.sheet-header h1 { margin: 0 0 6px; font-size: 20px; color: #111827; }
.sheet-meta { margin: 0; font-size: 12px; color: #6b7280; }
.sheet-empty { padding: 40px 0; text-align: center; color: #6b7280; font-size: 14px; }
.print-card { border: 1px solid #e5e7eb; border-radius: 6px; padding: 10px 12px; margin-bottom: 10px; break-inside: avoid; page-break-inside: avoid; }
.two-column { column-count: 2; column-gap: 12px; }
.two-column .sheet-header { column-span: all; }
.two-column .print-card { display: inline-block; width: 100%; box-sizing: border-box; }
.card-head { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; font-size: 12px; }
.card-index { font-weight: 700; color: #111827; }
.card-tag { padding: 1px 6px; border-radius: 4px; font-size: 11px; font-weight: 600; background: #eef2ff; color: #4338ca; }
.card-metrics { margin-left: auto; color: #6b7280; font-size: 11px; }
.card-front { font-size: 13px; line-height: 1.55; color: #111827; white-space: pre-wrap; margin-bottom: 6px; }
.card-back { font-size: 12px; line-height: 1.5; color: #374151; background: #f9fafb; border-left: 3px solid #6366f1; padding: 6px 8px; white-space: pre-wrap; }
.card-back.answer-hidden {
  border-left-color: #d1d5db;
  background: repeating-linear-gradient(-45deg, #f9fafb, #f9fafb 6px, #f3f4f6 6px, #f3f4f6 12px);
  color: #9ca3af;
}
.mask-label { font-style: italic; }

@media print {
  .no-print, :global(.el-aside), :global(.el-header) { display: none !important; }
  .print-page { padding: 0; background: #fff; }
  .print-sheet { max-width: none; box-shadow: none; border-radius: 0; padding: 0; }
  @page { size: A4; margin: 12mm; }
}
</style>
