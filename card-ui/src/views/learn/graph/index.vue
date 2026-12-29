<template>
  <div class="graph-page">
    <!-- 顶部粘性导航 -->
    <header class="graph-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text :icon="ArrowLeft" @click="$router.push('/learn/home')">
            返回学习中心
          </el-button>
          <h1>知识关联图谱</h1>
        </div>
        <div class="nav-right">
          <el-radio-group v-model="viewMode" size="small">
            <el-radio-button value="chart">知识星球</el-radio-button>
            <el-radio-button value="grid">节点网格</el-radio-button>
          </el-radio-group>
        </div>
      </div>
    </header>

    <div class="page-body">
      <!-- 筛选与 KPI 工具栏 -->
      <section class="toolbar-card">
        <div class="filter-group">
          <el-select
            v-model="subjectId"
            placeholder="选择科目"
            filterable
            class="filter-subject"
            @change="loadGraph"
          >
            <el-option
              v-for="s in subjects"
              :key="s.subjectId"
              :label="s.subjectName"
              :value="s.subjectId"
            />
          </el-select>

          <el-select
            v-model="edgeType"
            clearable
            placeholder="全部关系类型"
            class="filter-edge"
            @change="loadGraph"
          >
            <el-option label="前置依赖" value="PREREQUISITE" />
            <el-option label="易混对比" value="CONFUSABLE" />
            <el-option label="相关考点" value="RELATED" />
          </el-select>

          <el-input
            v-model="keyword"
            clearable
            placeholder="搜索知识点关键词..."
            class="filter-search"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>

          <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadGraph">
            加载图谱
          </el-button>
        </div>

        <div class="kpi-strip">
          <span class="kpi-chip">节点 <strong>{{ graph.nodes.length }}</strong></span>
          <span class="kpi-chip">关系 <strong>{{ graph.edges.length }}</strong></span>
          <span class="kpi-chip mastered">掌握 <strong>{{ statusStats.mastered }}</strong></span>
          <span class="kpi-chip fuzzy">模糊 <strong>{{ statusStats.fuzzy }}</strong></span>
          <span class="kpi-chip weak">待巩固 <strong>{{ statusStats.weak + statusStats.unlearned }}</strong></span>
        </div>
      </section>

      <!-- 主双栏工作台 -->
      <div class="graph-workbench">
        <!-- 左侧：知识星球 / 节点网格 -->
        <section v-loading="loading" class="graph-main-card">
          <div class="card-head">
            <div class="head-left">
              <span class="card-title">
                {{ viewMode === 'chart' ? '3D 知识星球星系' : `知识点节点（${filteredNodes.length} 个）` }}
              </span>
              <span v-if="viewMode === 'chart'" class="card-sub">悬停暂停 · 点击任意星球探索相似考点</span>
            </div>

            <div class="head-right-ops">
              <template v-if="viewMode === 'chart' && graph.nodes.length > 0">
                <el-switch
                  v-model="showAllLabels"
                  size="small"
                  inline-prompt
                  active-text="画像"
                  inactive-text="纯星"
                />
                <el-button size="small" plain round @click="toggleOrbitPause">
                  {{ orbitPaused ? '继续公转' : '暂停公转' }}
                </el-button>
              </template>
              <div class="legend-row">
                <span class="legend-dot mastered">掌握</span>
                <span class="legend-dot fuzzy">模糊</span>
                <span class="legend-dot weak">不熟</span>
                <span class="legend-dot new">未学</span>
              </div>
            </div>
          </div>

          <el-empty
            v-if="graph.nodes.length === 0"
            description="暂无知识图谱节点，请切换科目重试"
            :image-size="90"
          />

          <!-- 清晰零重叠的同心椭圆知识星球星系（永不交叉、永不裁切、全轨道画像标签） -->
          <div
            v-show="viewMode === 'chart' && graph.nodes.length > 0"
            ref="galaxyRef"
            class="galaxy-stage"
            @mouseenter="orbitHovered = true"
            @mouseleave="handleStageLeave"
          >
            <!-- 背景星云与闪烁星辰 -->
            <div class="nebula nebula-a" />
            <div class="nebula nebula-b" />
            <div class="nebula nebula-c" />
            <span
              v-for="star in stars"
              :key="star.id"
              class="bg-star"
              :style="{
                left: `${star.x}%`,
                top: `${star.y}%`,
                width: `${star.size}px`,
                height: `${star.size}px`,
                opacity: star.opacity,
                animationDelay: `${star.delay}s`
              }"
            />

            <!-- 轨道参考椭圆与连线 SVG -->
            <svg class="galaxy-svg" :viewBox="`0 0 ${stageW} ${stageH}`">
              <defs>
                <filter id="glowLine" x="-20%" y="-20%" width="140%" height="140%">
                  <feGaussianBlur stdDeviation="2.5" result="blur" />
                  <feMerge>
                    <feMergeNode in="blur" />
                    <feMergeNode in="SourceGraphic" />
                  </feMerge>
                </filter>
              </defs>

              <ellipse
                v-for="ring in renderedRings"
                :key="ring.idx"
                :cx="centerX"
                :cy="centerY"
                :rx="ring.rx"
                :ry="ring.ry"
                class="orbit-ellipse"
              />

              <!-- 显式关系边 -->
              <path
                v-for="(edge, idx) in renderedEdges"
                :key="`edge-${idx}`"
                :d="edge.d"
                :stroke="edge.color"
                class="relation-arc"
              />

              <!-- 当前选中星球与中心恒星之间的金色激光连线 -->
              <line
                v-if="selectedPlanet"
                :x1="centerX"
                :y1="centerY"
                :x2="selectedPlanet.x"
                :y2="selectedPlanet.y"
                class="focus-beam"
                filter="url(#glowLine)"
              />
            </svg>

            <!-- 中心发光恒星 -->
            <div
              class="core-star"
              :style="{ left: `${centerX}px`, top: `${centerY}px` }"
            >
              <div class="core-halo" />
              <div class="core-body">
                <span class="core-title">{{ currentSubjectName }}</span>
                <span class="core-count">{{ filteredNodes.length }} 颗星</span>
              </div>
            </div>

            <!-- 清晰均匀分布的知识点星球 + 人物画像关键词标签 -->
            <button
              v-for="p in renderedPlanets"
              :key="p.cardId"
              type="button"
              class="planet-btn"
              :class="[
                nodeStatusClass(p.masteryStatus),
                {
                  selected: selectedCardId === p.cardId,
                  hovered: hoveredCardId === p.cardId
                }
              ]"
              :style="{
                left: `${p.x}px`,
                top: `${p.y}px`,
                zIndex: p.zIndex,
                opacity: p.opacity,
                transform: `translate(-50%, -50%) scale(${p.scale})`
              }"
              @mouseenter="hoveredCardId = p.cardId"
              @mouseleave="hoveredCardId = null"
              @click="selectNode(p.cardId)"
            >
              <span class="planet-orb" :class="nodeStatusClass(p.masteryStatus)" />
              <span
                v-if="showAllLabels || p.ringIdx === 0 || selectedCardId === p.cardId || hoveredCardId === p.cardId"
                class="planet-label"
                :class="nodeStatusClass(p.masteryStatus)"
              >
                {{
                  selectedCardId === p.cardId || hoveredCardId === p.cardId
                    ? shortTitle(p.title, 18)
                    : extractPortraitTag(p.title)
                }}
              </span>
            </button>

            <!-- 悬停浮层详情卡片 -->
            <transition name="tip-fade">
              <div
                v-if="hoveredPlanet"
                class="galaxy-tooltip"
                :style="{
                  left: `${Math.min(Math.max(hoveredPlanet.x, 120), stageW - 150)}px`,
                  top: `${Math.max(24, hoveredPlanet.y - 54)}px`
                }"
              >
                <div class="tip-top">
                  <span class="tip-id">#{{ hoveredPlanet.cardId }}</span>
                  <span class="node-status-pill" :class="nodeStatusClass(hoveredPlanet.masteryStatus)">
                    {{ statusLabel(hoveredPlanet.masteryStatus) }}
                  </span>
                </div>
                <div class="tip-title">{{ hoveredPlanet.title }}</div>
              </div>
            </transition>
          </div>

          <!-- 节点网格视图 -->
          <div v-if="viewMode === 'grid' && filteredNodes.length > 0" class="node-grid">
            <button
              v-for="node in filteredNodes"
              :key="node.cardId"
              type="button"
              class="graph-node"
              :class="[nodeStatusClass(node.masteryStatus), { active: selectedCardId === node.cardId }]"
              @click="selectNode(node.cardId)"
            >
              <div class="node-top">
                <span class="node-id">#{{ node.cardId }}</span>
                <span class="node-status-pill" :class="nodeStatusClass(node.masteryStatus)">
                  {{ statusLabel(node.masteryStatus) }}
                </span>
              </div>
              <div class="node-title">{{ node.title }}</div>
            </button>
          </div>
          <el-empty
            v-else-if="viewMode === 'grid' && graph.nodes.length > 0 && filteredNodes.length === 0"
            description="没有匹配当前关键词的知识点"
            :image-size="72"
          />
        </section>

        <!-- 右侧：选中详情 + 语义相似 + 关系边 -->
        <aside class="inspector-col">
          <!-- 语义相似卡片 -->
          <section class="side-card">
            <div class="card-head">
              <span class="card-title">
                语义相似卡片
                <el-tag v-if="selectedCardId" size="small" type="primary" effect="light" round>
                  #{{ selectedCardId }}
                </el-tag>
              </span>
            </div>

            <div v-if="selectedNode" class="selected-node-banner">
              <div class="selected-title">{{ selectedNode.title }}</div>
              <span class="node-status-pill" :class="nodeStatusClass(selectedNode.masteryStatus)">
                {{ statusLabel(selectedNode.masteryStatus) }}
              </span>
            </div>

            <el-empty
              v-if="!selectedCardId"
              description="点击左侧任意星球查看语义相似推荐"
              :image-size="64"
            />
            <div v-else-if="loadingSimilar" class="similar-loading">正在计算语义相似度…</div>
            <el-empty
              v-else-if="similars.length === 0"
              description="暂无语义相似卡片"
              :image-size="56"
            />
            <div v-else class="similar-list">
              <div v-for="item in similars" :key="item.cardId" class="similar-item" @click="selectNode(item.cardId)">
                <div class="similar-title">{{ item.frontContent }}</div>
                <div class="similar-meter">
                  <el-progress
                    :percentage="toPercent(item.similarity)"
                    :stroke-width="6"
                    :show-text="false"
                    color="#4f6ef7"
                    style="flex: 1"
                  />
                  <span class="similar-pct">{{ toPercent(item.similarity) }}%</span>
                </div>
              </div>
            </div>
          </section>

          <!-- 关联关系边 -->
          <section class="side-card">
            <div class="card-head">
              <span class="card-title">关联关系边</span>
              <el-tag size="small" type="info" effect="plain" round>{{ graph.edges.length }} 条</el-tag>
            </div>
            <el-empty
              v-if="graph.edges.length === 0"
              description="当前科目暂无显式前置/易混关系边，点击左侧星球可探索语义相似关联"
              :image-size="60"
            />
            <el-table v-else :data="graph.edges" size="small" border stripe max-height="280">
              <el-table-column prop="sourceCardId" label="起点" width="68" align="center" />
              <el-table-column prop="targetCardId" label="终点" width="68" align="center" />
              <el-table-column prop="edgeType" label="类型" width="96" align="center">
                <template #default="{ row }">
                  <el-tag size="small" effect="light" round>{{ edgeTypeLabel(row.edgeType) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="reason" label="说明" show-overflow-tooltip />
            </el-table>
          </section>
        </aside>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { ArrowLeft, Search, Refresh } from '@element-plus/icons-vue'
import { getSubjectList } from '@/api/content'
import { findSimilarCards, getSubjectKnowledgeGraph, type KnowledgeGraphVO, type SimilarCardVO } from '@/api/examGraph'

const loading = ref(false)
const loadingSimilar = ref(false)
const viewMode = ref<'grid' | 'chart'>('chart')
const showAllLabels = ref(true)
const subjects = ref<Array<{ subjectId: number; subjectName: string }>>([])
const subjectId = ref<number>(1)
const edgeType = ref<string>('')
const keyword = ref('')
const selectedCardId = ref<number | null>(null)
const hoveredCardId = ref<number | null>(null)
const graph = ref<KnowledgeGraphVO>({ nodes: [], edges: [] })
const similars = ref<SimilarCardVO[]>([])

// 星系容器尺寸与公转状态
const galaxyRef = ref<HTMLElement | null>(null)
const stageW = ref(960)
const stageH = ref(560)
const orbitPaused = ref(false)
const orbitHovered = ref(false)
const orbitAngle = ref(0)
let rafId: number | null = null
let lastTs = 0

// 静态星辰背景
const stars = Array.from({ length: 65 }, (_, i) => ({
  id: i,
  x: ((i * 37.3) % 98) + 1,
  y: ((i * 61.7) % 96) + 2,
  size: (i % 3 === 0 ? 2.5 : i % 2 === 0 ? 1.8 : 1.2),
  opacity: 0.25 + ((i * 19) % 60) / 100,
  delay: (i * 0.35) % 4
}))

const centerX = computed(() => stageW.value / 2)
const centerY = computed(() => stageH.value / 2)

const currentSubjectName = computed(() => {
  const matched = subjects.value.find((s) => s.subjectId === subjectId.value)
  return matched?.subjectName || '知识核心'
})

const filteredNodes = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return graph.value.nodes
  return graph.value.nodes.filter(
    (n) => (n.title || '').toLowerCase().includes(kw) || String(n.cardId).includes(kw)
  )
})

// 严格按画布安全边界计算的零重叠同心椭圆轨道（间距均匀、不交叉、不裁切）
const renderedRings = computed(() => {
  const list = filteredNodes.value
  const n = list.length
  if (n === 0) return []
  const maxRx = Math.max(180, centerX.value - 82)
  const maxRy = Math.max(130, centerY.value - 52)
  if (n <= 10) {
    return [{ idx: 0, rx: maxRx * 0.68, ry: maxRy * 0.68, count: n, speed: 0.9 }]
  }
  if (n <= 26) {
    const inner = Math.min(9, Math.ceil(n * 0.38))
    return [
      { idx: 0, rx: maxRx * 0.44, ry: maxRy * 0.44, count: inner, speed: 1.0 },
      { idx: 1, rx: maxRx * 0.88, ry: maxRy * 0.88, count: n - inner, speed: -0.62 }
    ]
  }
  const r1 = 8
  const r2 = Math.min(16, Math.ceil((n - r1) * 0.45))
  const r3 = Math.max(0, n - r1 - r2)
  return [
    { idx: 0, rx: maxRx * 0.35, ry: maxRy * 0.35, count: r1, speed: 1.1 },
    { idx: 1, rx: maxRx * 0.67, ry: maxRy * 0.67, count: r2, speed: -0.68 },
    { idx: 2, rx: maxRx * 0.96, ry: maxRy * 0.95, count: r3, speed: 0.38 }
  ]
})

const renderedPlanets = computed(() => {
  const list = filteredNodes.value
  const rings = renderedRings.value
  const out: Array<{
    cardId: number
    title: string
    masteryStatus: number
    ringIdx: number
    x: number
    y: number
    scale: number
    opacity: number
    zIndex: number
  }> = []
  let cursor = 0
  rings.forEach((ring) => {
    const slice = list.slice(cursor, cursor + ring.count)
    cursor += ring.count
    slice.forEach((node, i) => {
      const baseAngle = (Math.PI * 2 * i) / Math.max(1, slice.length) + ring.idx * 0.55
      const angle = baseAngle + orbitAngle.value * ring.speed
      const x = centerX.value + Math.cos(angle) * ring.rx
      const y = centerY.value + Math.sin(angle) * ring.ry
      // 柔和前后景深：下半圈（前景）略大更亮，上半圈（后景）略小更柔和
      const depth = (Math.sin(angle) + 1) / 2
      const isSelected = selectedCardId.value === node.cardId
      const isHovered = hoveredCardId.value === node.cardId
      const scale = isSelected ? 1.24 : isHovered ? 1.18 : 0.88 + depth * 0.2
      const opacity = isSelected || isHovered ? 1 : 0.72 + depth * 0.28
      out.push({
        cardId: node.cardId,
        title: node.title,
        masteryStatus: node.masteryStatus,
        ringIdx: ring.idx,
        x,
        y,
        scale,
        opacity,
        zIndex: isSelected ? 35 : isHovered ? 32 : Math.round(6 + depth * 12)
      })
    })
  })
  return out
})

const selectedPlanet = computed(() =>
  renderedPlanets.value.find((p) => p.cardId === selectedCardId.value) || null
)

const hoveredPlanet = computed(() =>
  renderedPlanets.value.find((p) => p.cardId === hoveredCardId.value) || null
)

const renderedEdges = computed(() => {
  const posMap = new Map(renderedPlanets.value.map((p) => [p.cardId, p]))
  return graph.value.edges
    .map((e) => {
      const s = posMap.get(e.sourceCardId)
      const t = posMap.get(e.targetCardId)
      if (!s || !t) return null
      const mx = (s.x + t.x) / 2
      const my = (s.y + t.y) / 2 - 24
      const color = e.edgeType === 'CONFUSABLE' ? '#fbbf24' : e.edgeType === 'PREREQUISITE' ? '#f87171' : '#818cf8'
      return { d: `M ${s.x} ${s.y} Q ${mx} ${my} ${t.x} ${t.y}`, color }
    })
    .filter((x): x is { d: string; color: string } => x !== null)
})

const selectedNode = computed(() =>
  graph.value.nodes.find((n) => n.cardId === selectedCardId.value) || null
)

const statusStats = computed(() => {
  let mastered = 0, fuzzy = 0, weak = 0, unlearned = 0
  graph.value.nodes.forEach((n) => {
    if (n.masteryStatus === 2) mastered++
    else if (n.masteryStatus === 1) fuzzy++
    else if (n.masteryStatus === 0) weak++
    else unlearned++
  })
  return { mastered, fuzzy, weak, unlearned }
})

const measureStage = () => {
  if (!galaxyRef.value) return
  const rect = galaxyRef.value.getBoundingClientRect()
  if (rect.width > 0 && rect.height > 0) {
    stageW.value = rect.width
    stageH.value = rect.height
  }
}

const toggleOrbitPause = () => {
  orbitPaused.value = !orbitPaused.value
}

const handleStageLeave = () => {
  orbitHovered.value = false
  hoveredCardId.value = null
}

const startLoop = () => {
  if (rafId !== null) cancelAnimationFrame(rafId)
  lastTs = performance.now()
  const tick = (now: number) => {
    const dt = Math.min(0.05, (now - lastTs) / 1000)
    lastTs = now
    if (viewMode.value === 'chart' && !orbitPaused.value && !orbitHovered.value) {
      orbitAngle.value += dt * 0.14
    }
    rafId = requestAnimationFrame(tick)
  }
  rafId = requestAnimationFrame(tick)
}

const stopLoop = () => {
  if (rafId !== null) {
    cancelAnimationFrame(rafId)
    rafId = null
  }
}

const shortTitle = (text: string, max: number) =>
  text.length > max ? `${text.slice(0, max)}…` : text

// 仿「人物画像」提取精简知识点关键词标签，避免长问句在轨道上互相遮挡
const extractPortraitTag = (raw?: string): string => {
  if (!raw) return '知识点'
  let t = raw
    .replace(/[（(][^）)]*[）)]/g, '')
    .replace(/^(什么是|简述|解释|介绍|说明|请问|分析|比较|试述|论述|关于)/, '')
    .split(/[？?。！!；;，,：:]/)[0]
    .replace(/(的基本思想|的基本概念|的特点|的原理|的实现方式|的实现|有哪些|是什么|的区别|的分析|的含义和示例|如何计算|如何实现|如何解决|是什么|吗|呢|和)$/g, '')
    .trim()
  if (!t) t = raw.trim()
  return t.length > 6 ? `${t.slice(0, 6)}` : t
}

const toPercent = (sim?: number) => {
  if (!sim || Number.isNaN(sim)) return 0
  return Math.min(100, Math.round(sim * 1000) / 10)
}

const edgeTypeLabel = (type?: string) => {
  if (type === 'PREREQUISITE') return '前置依赖'
  if (type === 'CONFUSABLE') return '易混对比'
  if (type === 'RELATED') return '相关考点'
  return type || '关联'
}

const loadGraph = async () => {
  loading.value = true
  try {
    const res = await getSubjectKnowledgeGraph(subjectId.value, {
      edgeType: edgeType.value || undefined,
      maxNodes: 50
    })
    graph.value = res.data || { nodes: [], edges: [] }
    selectedCardId.value = null
    similars.value = []
    await nextTick()
    measureStage()
  } finally {
    loading.value = false
  }
}

const selectNode = async (cardId: number) => {
  selectedCardId.value = cardId
  loadingSimilar.value = true
  try {
    const res = await findSimilarCards(cardId, 5)
    similars.value = res.data || []
  } catch {
    similars.value = []
  } finally {
    loadingSimilar.value = false
  }
}

const statusLabel = (s: number) => {
  if (s === 2) return '掌握'
  if (s === 1) return '模糊'
  if (s === 0) return '不熟'
  return '未学'
}

const nodeStatusClass = (s: number) => {
  if (s === 2) return 'status-mastered'
  if (s === 1) return 'status-fuzzy'
  if (s === 0) return 'status-weak'
  return 'status-new'
}

onMounted(async () => {
  window.addEventListener('resize', measureStage)
  try {
    const sRes = await getSubjectList()
    subjects.value = (sRes.data || []).filter(
      (s): s is { subjectId: number; subjectName: string } => s.subjectId != null
    )
    if (subjects.value.length > 0 && !subjects.value.some((s) => s.subjectId === subjectId.value)) {
      subjectId.value = subjects.value[0].subjectId
    }
  } catch {
    subjects.value = []
  }
  await loadGraph()
  startLoop()
})

onBeforeUnmount(() => {
  stopLoop()
  window.removeEventListener('resize', measureStage)
})
</script>

<style scoped lang="scss">
.graph-page {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}

.graph-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--el-bg-color, #fff);
  border-bottom: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.nav-inner {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 28px;
  height: 64px;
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
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
  }
}

.page-body {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 20px 28px 56px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.toolbar-card,
.graph-main-card,
.side-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 16px;
  box-shadow: 0 4px 18px rgba(15, 23, 42, 0.04);
}

.toolbar-card {
  padding: 14px 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

.filter-group {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;

  .filter-subject { width: 190px; }
  .filter-edge { width: 150px; }
  .filter-search { width: 220px; }
}

.kpi-strip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.kpi-chip {
  padding: 4px 12px;
  border-radius: 999px;
  font-size: 12px;
  background: var(--el-fill-color-lighter, #f3f4f6);
  color: var(--el-text-color-secondary, #6b7280);

  strong {
    color: var(--el-text-color-primary, #1f2937);
    font-variant-numeric: tabular-nums;
  }

  &.mastered strong { color: #10b981; }
  &.fuzzy strong { color: #f59e0b; }
  &.weak strong { color: #6366f1; }
}

.graph-workbench {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 380px;
  gap: 18px;
  align-items: start;
}

.graph-main-card,
.side-card {
  padding: 18px 20px;
}

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;

  .head-left {
    display: flex;
    align-items: baseline;
    flex-wrap: wrap;
    gap: 10px;
  }

  .card-title {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 15px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1f2937);
  }

  .card-sub {
    font-size: 12px;
    color: var(--el-text-color-secondary, #8c93a3);
  }
}

.head-right-ops {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

.legend-row {
  display: flex;
  gap: 10px;
  font-size: 12px;
  color: var(--el-text-color-secondary, #6b7280);
}

.legend-dot {
  display: inline-flex;
  align-items: center;
  gap: 4px;

  &::before {
    content: '';
    width: 8px;
    height: 8px;
    border-radius: 50%;
  }

  &.mastered::before { background: #10b981; }
  &.fuzzy::before { background: #f59e0b; }
  &.weak::before { background: #ef4444; }
  &.new::before { background: #818cf8; }
}

// ========== 3D 深空知识星球舞台 ==========
.galaxy-stage {
  position: relative;
  width: 100%;
  height: clamp(540px, 70vh, 720px);
  border-radius: 16px;
  overflow: hidden;
  background: radial-gradient(circle at 50% 48%, #1e1b4b 0%, #0f172a 58%, #070b1a 100%);
  box-shadow: inset 0 0 80px rgba(0, 0, 0, 0.55);
}

.nebula {
  position: absolute;
  border-radius: 50%;
  filter: blur(60px);
  pointer-events: none;
}

.nebula-a {
  width: 340px;
  height: 340px;
  left: 6%;
  top: 10%;
  background: rgba(99, 102, 241, 0.25);
}

.nebula-b {
  width: 300px;
  height: 300px;
  right: 8%;
  bottom: 8%;
  background: rgba(16, 185, 129, 0.16);
}

.nebula-c {
  width: 240px;
  height: 240px;
  right: 22%;
  top: 8%;
  background: rgba(236, 72, 153, 0.12);
}

.bg-star {
  position: absolute;
  border-radius: 50%;
  background: #e2e8f0;
  pointer-events: none;
  animation: twinkle 3.6s ease-in-out infinite alternate;
}

@keyframes twinkle {
  from { opacity: 0.2; transform: scale(0.8); }
  to { opacity: 0.9; transform: scale(1.25); }
}

.galaxy-svg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}

.orbit-ellipse {
  fill: none;
  stroke: rgba(165, 180, 252, 0.24);
  stroke-width: 1.25;
  stroke-dasharray: 6 7;
}

.relation-arc {
  fill: none;
  stroke-width: 1.8;
  opacity: 0.72;
}

.focus-beam {
  stroke: #fde047;
  stroke-width: 2.2;
  stroke-dasharray: 6 5;
  opacity: 0.9;
}

.core-star {
  position: absolute;
  transform: translate(-50%, -50%);
  z-index: 20;
  pointer-events: none;
}

.core-halo {
  position: absolute;
  inset: -26px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(129, 140, 248, 0.55) 0%, rgba(99, 102, 241, 0) 70%);
  animation: pulseHalo 3.2s ease-in-out infinite;
}

@keyframes pulseHalo {
  0%, 100% { transform: scale(0.95); opacity: 0.75; }
  50% { transform: scale(1.12); opacity: 1; }
}

.core-body {
  position: relative;
  width: 96px;
  height: 96px;
  border-radius: 50%;
  background: radial-gradient(circle at 32% 30%, #fef08a 0%, #818cf8 42%, #312e81 100%);
  border: 2px solid rgba(224, 231, 255, 0.9);
  box-shadow: 0 0 36px rgba(129, 140, 248, 0.8), inset -8px -8px 20px rgba(15, 23, 42, 0.45);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 8px;
  color: #fff;

  .core-title {
    font-size: 13px;
    font-weight: 800;
    line-height: 1.25;
    text-shadow: 0 2px 8px rgba(0, 0, 0, 0.45);
  }

  .core-count {
    font-size: 10px;
    opacity: 0.85;
    margin-top: 2px;
  }
}

.planet-btn {
  position: absolute;
  border: none;
  background: transparent;
  padding: 4px;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.planet-orb {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  border: 1.5px solid rgba(255, 255, 255, 0.78);
  transition: box-shadow 0.2s ease;

  &.status-new {
    background: radial-gradient(circle at 30% 28%, #e0e7ff 0%, #818cf8 42%, #3730a3 100%);
    box-shadow: 0 0 14px rgba(129, 140, 248, 0.75);
  }

  &.status-mastered {
    background: radial-gradient(circle at 30% 28%, #d1fae5 0%, #10b981 45%, #065f46 100%);
    box-shadow: 0 0 16px rgba(16, 185, 129, 0.85);
  }

  &.status-fuzzy {
    background: radial-gradient(circle at 30% 28%, #fef3c7 0%, #f59e0b 45%, #92400e 100%);
    box-shadow: 0 0 16px rgba(245, 158, 11, 0.85);
  }

  &.status-weak {
    background: radial-gradient(circle at 30% 28%, #fee2e2 0%, #ef4444 45%, #991b1b 100%);
    box-shadow: 0 0 16px rgba(239, 68, 68, 0.85);
  }
}

.planet-btn.selected .planet-orb,
.planet-btn.hovered .planet-orb {
  border-color: #fde047;
  border-width: 2.5px;
  box-shadow: 0 0 24px rgba(253, 224, 71, 0.95);
}

.planet-label {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 500;
  color: #f1f5f9;
  background: rgba(15, 23, 42, 0.8);
  border: 1px solid rgba(148, 163, 184, 0.34);
  backdrop-filter: blur(5px);
  white-space: nowrap;
  pointer-events: none;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.25);

  &.status-mastered {
    border-color: rgba(16, 185, 129, 0.55);
    color: #d1fae5;
  }

  &.status-fuzzy {
    border-color: rgba(245, 158, 11, 0.55);
    color: #fef3c7;
  }

  &.status-weak {
    border-color: rgba(239, 68, 68, 0.55);
    color: #fee2e2;
  }

  &.status-new {
    border-color: rgba(129, 140, 248, 0.45);
    color: #e0e7ff;
  }
}

.planet-btn.selected .planet-label {
  color: #fef08a;
  border-color: rgba(253, 224, 71, 0.65);
  background: rgba(30, 27, 75, 0.92);
}

.galaxy-tooltip {
  position: absolute;
  transform: translate(-50%, -100%);
  z-index: 40;
  max-width: 260px;
  padding: 10px 12px;
  border-radius: 10px;
  background: rgba(15, 23, 42, 0.94);
  border: 1px solid rgba(129, 140, 248, 0.55);
  backdrop-filter: blur(8px);
  box-shadow: 0 10px 28px rgba(0, 0, 0, 0.45);
  pointer-events: none;
  color: #f8fafc;

  .tip-top {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 10px;
    margin-bottom: 4px;
  }

  .tip-id {
    font-size: 11px;
    color: #94a3b8;
  }

  .tip-title {
    font-size: 12.5px;
    font-weight: 600;
    line-height: 1.45;
  }
}

.tip-fade-enter-active, .tip-fade-leave-active { transition: opacity 0.14s ease; }
.tip-fade-enter-from, .tip-fade-leave-to { opacity: 0; }

// ========== 节点网格视图 ==========
.node-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(210px, 1fr));
  gap: 12px;
}

.graph-node {
  text-align: left;
  border: 1px solid var(--el-border-color-lighter, #e5e7eb);
  border-radius: 12px;
  padding: 12px 14px;
  background: var(--el-bg-color, #fff);
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: transform 0.15s ease, box-shadow 0.15s ease, border-color 0.15s ease;

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 6px 16px rgba(15, 23, 42, 0.08);
    border-color: #667eea;
  }

  &.active {
    border-color: #4f6ef7;
    box-shadow: 0 0 0 2px rgba(79, 110, 247, 0.25);
    background: var(--el-color-primary-light-9, #eef1ff);
  }
}

.node-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.node-id {
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary, #9ca3af);
}

.node-title {
  font-size: 13px;
  font-weight: 600;
  line-height: 1.45;
  color: var(--el-text-color-primary, #1f2937);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.node-status-pill {
  font-size: 11px;
  font-weight: 600;
  padding: 1px 8px;
  border-radius: 999px;

  &.status-mastered { background: rgba(16, 185, 129, 0.14); color: #059669; }
  &.status-fuzzy { background: rgba(245, 158, 11, 0.14); color: #d97706; }
  &.status-weak { background: rgba(239, 68, 68, 0.14); color: #dc2626; }
  &.status-new { background: rgba(99, 102, 241, 0.16); color: #6366f1; }
}

.inspector-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  position: sticky;
  top: 82px;
}

.selected-node-banner {
  padding: 10px 12px;
  margin-bottom: 12px;
  border-radius: 10px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;

  .selected-title {
    font-size: 13px;
    font-weight: 600;
    color: var(--el-text-color-primary, #1f2937);
  }
}

.similar-loading {
  padding: 20px 0;
  text-align: center;
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #6b7280);
}

.similar-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.similar-item {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  background: var(--el-fill-color-lighter, #f8fafc);
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;

  &:hover {
    border-color: #4f6ef7;
    background: var(--el-color-primary-light-9, #eef1ff);
  }

  .similar-title {
    font-size: 12.5px;
    font-weight: 500;
    color: var(--el-text-color-primary, #1f2937);
    margin-bottom: 6px;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }

  .similar-meter {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .similar-pct {
    font-size: 11.5px;
    font-weight: 700;
    color: #4f63f0;
    min-width: 42px;
    text-align: right;
    font-variant-numeric: tabular-nums;
  }
}

@media (max-width: 1040px) {
  .graph-workbench { grid-template-columns: 1fr; }
  .inspector-col { position: static; }
}

@media (max-width: 640px) {
  .nav-inner, .page-body { padding-left: 12px; padding-right: 12px; }
  .filter-group .filter-subject,
  .filter-group .filter-edge,
  .filter-group .filter-search { width: 100%; }
}
</style>
