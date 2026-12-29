<template>
  <div class="print-page">
    <!-- 打印前控制栏：不随打印输出 -->
    <div class="no-print print-toolbar">
      <div class="toolbar-left">
        <el-button link @click="$router.push('/learn/sprint')">返回考前冲刺</el-button>
        <span class="toolbar-title">A4 考前打印讲义</span>
      </div>
      <div class="toolbar-controls">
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
        <div class="control-group">
          <span class="control-label">风险</span>
          <el-button size="small" :type="onlyHigh ? 'default' : 'primary'" @click="onlyHigh = false">全部</el-button>
          <el-button size="small" :type="onlyHigh ? 'primary' : 'default'" @click="onlyHigh = true">仅 HIGH</el-button>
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
          生成日期 {{ generatedDate }} · 共 {{ visibleItems.length }} 个考点
          · 预计约 {{ estimatedPages }} 页 A4
          · {{ showAnswer ? '含参考答案' : '遮挡答案自测模式' }}
        </p>
      </header>

      <div v-if="loading" class="sheet-empty">正在加载考前风险讲义…</div>
      <div v-else-if="visibleItems.length === 0" class="sheet-empty">
        当前暂无可打印的高危考点，继续保持复习节奏。
      </div>

      <section v-for="(item, idx) in visibleItems" :key="item.cardId" class="print-card">
        <div class="card-head">
          <span class="card-index">{{ idx + 1 }}.</span>
          <span class="card-tag" :class="'risk-' + (item.riskLevel || '').toLowerCase()">{{ item.riskLevel }}</span>
          <span class="card-metrics">风险分 {{ item.riskScore }} · 保留率 {{ item.retrievabilityPercent }}%</span>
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
import { computed, onMounted, ref } from 'vue'
import request from '@/api/request'

interface RiskItem {
  cardId: number
  subjectId: number
  frontContent: string
  backContent: string
  riskScore: number
  riskLevel: string
  retrievabilityPercent: number
  failStreak: number
}

const loading = ref(false)
const items = ref<RiskItem[]>([])
const showAnswer = ref(true)
const twoColumn = ref(false)
const onlyHigh = ref(false)
const customTitle = ref('')
const customSubtitle = ref('')

const generatedDate = new Date().toLocaleDateString('zh-CN')
const visibleItems = computed(() =>
  onlyHigh.value ? items.value.filter((item) => item.riskLevel === 'HIGH') : items.value
)
const displayTitle = computed(() => customTitle.value.trim() || '考前高危考点急救讲义')
const estimatedPages = computed(() => {
  const perPage = twoColumn.value ? (showAnswer.value ? 10 : 16) : (showAnswer.value ? 5 : 8)
  return Math.max(1, Math.ceil(visibleItems.value.length / perPage))
})

const loadReport = async () => {
  loading.value = true
  try {
    const res = await request.get<any, { data: { items: RiskItem[] } }>(
      '/learning/sprint/risk-report',
      { params: { topK: 50 } }
    )
    items.value = res.data?.items || []
  } finally {
    loading.value = false
  }
}

const doPrint = () => window.print()

onMounted(loadReport)
</script>

<style scoped>
.print-page {
  min-height: 100vh;
  background: #f5f7fb;
  padding: 16px 20px 40px;
}

.print-toolbar {
  max-width: 1080px;
  margin: 0 auto 16px;
  padding: 12px 16px;
  background: #fff;
  border: 1px solid #e6eaf2;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.toolbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
}
.toolbar-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2937;
}
.toolbar-controls {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.control-group {
  display: flex;
  align-items: center;
  gap: 6px;
}
.control-label {
  font-size: 12px;
  color: #6b7280;
}

.print-sheet {
  max-width: 1080px;
  margin: 0 auto;
  background: #fff;
  padding: 28px 32px;
  border: 1px solid #e6eaf2;
  border-radius: 10px;
  color: #111827;
}
.sheet-header {
  border-bottom: 2px solid #4f63f0;
  padding-bottom: 12px;
  margin-bottom: 18px;
}
.sheet-header h1 {
  margin: 0 0 6px;
  font-size: 22px;
  text-align: center;
  letter-spacing: 0.04em;
}
.sheet-meta {
  margin: 0;
  font-size: 12px;
  color: #6b7280;
  text-align: center;
}
.sheet-empty {
  padding: 48px 0;
  text-align: center;
  color: #8c93a3;
  font-size: 14px;
}

.print-card {
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 12px 14px;
  margin-bottom: 12px;
  break-inside: avoid;
  page-break-inside: avoid;
}
.two-column {
  column-count: 2;
  column-gap: 16px;
}
.two-column .sheet-header {
  column-span: all;
}
.two-column .print-card {
  display: inline-block;
  width: 100%;
}

.card-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
  font-size: 12px;
}
.card-index {
  font-weight: 700;
}
.card-tag {
  font-size: 11px;
  font-weight: 600;
  padding: 1px 6px;
  border-radius: 4px;
  background: #eef1ff;
  color: #4f63f0;
}
.card-tag.risk-high {
  background: #fef0f0;
  color: #c45656;
}
.card-metrics {
  margin-left: auto;
  color: #6b7280;
}
.card-front {
  font-size: 14px;
  line-height: 1.65;
  white-space: pre-wrap;
  word-break: break-word;
}
.card-back {
  margin-top: 8px;
  padding: 8px 10px;
  background: #f8fafc;
  border-left: 3px solid #4f63f0;
  font-size: 13px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}
.card-back.answer-hidden {
  background: repeating-linear-gradient(45deg, #f3f4f6, #f3f4f6 8px, #e9ecf2 8px, #e9ecf2 16px);
  border-left-color: #9ca3af;
  min-height: 44px;
  display: flex;
  align-items: center;
}
.mask-label {
  font-size: 12px;
  color: #6b7280;
}

@page {
  size: A4;
  margin: 14mm 12mm;
}

@media print {
  .no-print,
  .offline-banner,
  .cp-backdrop,
  .el-message {
    display: none !important;
  }
  .print-page {
    background: #fff;
    padding: 0;
  }
  .print-sheet {
    max-width: none;
    border: none;
    border-radius: 0;
    padding: 0;
  }
  .print-card {
    break-inside: avoid;
    page-break-inside: avoid;
  }
  .card-back.answer-hidden {
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }
}
</style>
