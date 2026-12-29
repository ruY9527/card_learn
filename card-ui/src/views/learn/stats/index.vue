<template>
  <div class="learn-subpage-shell">
    <LearnSubpageHeader title="学习报告与激励总览">
      <template #actions>
        <el-button type="warning" @click="openMilestoneDialog">生成阶段战报卡片</el-button>
        <el-button type="primary" @click="loadAll">刷新</el-button>
      </template>
    </LearnSubpageHeader>

    <div class="learn-subpage">
    <el-card v-if="readiness" style="margin-bottom: 16px">
      <template #header>
        <span>备考就绪度仪表盘 · {{ readiness.level }}（{{ readiness.totalScore }} / 100）</span>
      </template>
      <el-row :gutter="16">
        <el-col :span="8">
          <el-progress type="dashboard" :percentage="readiness.totalScore" :width="140" />
        </el-col>
        <el-col :span="16">
          <div class="readiness-dim">
            <span>FSRS 记忆保留率 (35%)</span>
            <el-progress :percentage="readiness.fsrsScore" />
          </div>
          <div class="readiness-dim">
            <span>路线图按期度 (25%)</span>
            <el-progress :percentage="readiness.roadmapScore" />
          </div>
          <div class="readiness-dim">
            <span>模考正确率趋势 (25%)</span>
            <el-progress :percentage="readiness.examScore" />
          </div>
          <div class="readiness-dim">
            <span>近 7 天专注一致性 (15%)</span>
            <el-progress :percentage="readiness.focusScore" />
          </div>
          <el-alert
            :title="`提分优先级：${readiness.priorityDimension}`"
            :description="readiness.prioritySuggestion"
            type="warning"
            :closable="false"
            style="margin-top: 10px"
          />
        </el-col>
      </el-row>
    </el-card>

    <el-row :gutter="14" style="margin-bottom: 16px">
      <el-col :span="6"><el-card><el-statistic title="当前等级" :value="levelInfo.level || 1" prefix="Lv." /></el-card></el-col>
      <el-col :span="6"><el-card><el-statistic title="总经验值" :value="levelInfo.totalExp || 0" /></el-card></el-col>
      <el-col :span="6"><el-card><el-statistic title="连续学习天数" :value="streakInfo.currentStreak || 0" suffix="天" /></el-card></el-col>
      <el-col :span="6"><el-card><el-statistic title="薄弱知识点" :value="weakPoints.length" suffix="个" /></el-card></el-col>
    </el-row>

    <el-card style="margin-bottom: 16px">
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px">
          <span>当前学段概览 · <el-tag size="small" :type="stageTagType">{{ stageMeta.stageName }}</el-tag></span>
          <div style="display: flex; gap: 8px">
            <el-button size="small" type="primary" plain @click="$router.push('/learn/focus?minutes=30&mode=sprint')">
              30 分钟高危突击
            </el-button>
            <el-button size="small" @click="$router.push('/learn/sprint/print')">打印速查讲义</el-button>
          </div>
        </div>
      </template>
      <div style="display: flex; flex-wrap: wrap; gap: 20px; font-size: 13.5px; color: var(--el-text-color-regular)">
        <span>{{ stageMeta.subtitle }}</span>
        <span>推荐每日新卡：<strong>{{ stageGoal.dailyNewCards }}</strong> 张</span>
        <span>推荐每日复习：<strong>{{ stageGoal.dailyReviewLimit }}</strong> 次</span>
        <span>建议专注：<strong>{{ stageGoal.focusMinutes }}</strong> 分钟</span>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="14">
        <el-card>
          <template #header><span>薄弱知识点（优先攻克）</span></template>
          <el-table :data="weakPoints" v-loading="loading" border size="small" max-height="360">
            <el-table-column prop="cardId" label="ID" width="75" />
            <el-table-column prop="frontContent" label="题目" min-width="220" show-overflow-tooltip />
            <el-table-column prop="failCount" label="遗忘次数" width="90" />
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button link type="primary" @click="$router.push(row.subjectId ? `/learn/study/${row.subjectId}` : '/learn/study')">
                  去攻克
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card>
          <template #header><span>已解锁成就 ({{ achievements.length }})</span></template>
          <div class="badge-list">
            <el-tag
              v-for="a in achievements"
              :key="a.achievementId || a.id"
              :type="a.unlocked ? 'success' : 'info'"
              style="margin: 4px"
            >
              {{ a.name || a.achievementName }}
            </el-tag>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card style="margin-top: 16px">
      <template #header><span>跨章节薄弱标签榜</span></template>
      <el-table :data="weakTags" v-loading="loading" border size="small" max-height="320">
        <el-table-column prop="tagName" label="考点标签" min-width="160" />
        <el-table-column prop="totalCards" label="关联卡片" width="95" />
        <el-table-column prop="weakCards" label="薄弱卡片" width="95" />
        <el-table-column label="掌握率" width="120">
          <template #default="{ row }">
            <el-progress :percentage="row.masteryRatePercent || 0" :stroke-width="6" :color="row.masteryRatePercent < 50 ? '#e6a23c' : '#67c23a'" />
          </template>
        </el-table-column>
        <el-table-column label="平均记忆保留率" width="140">
          <template #default="{ row }">{{ row.avgRetrievabilityPercent ?? 0 }}%</template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(row.subjectId ? `/learn/study/${row.subjectId}` : '/learn/study')">
              去攻克
            </el-button>
            <el-button
              link
              type="warning"
              @click="$router.push({ path: row.subjectId ? `/learn/study/${row.subjectId}` : '/learn/study', query: { weakTag: row.tagName } })"
            >
              AI 特训
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="weakTags.length === 0 && !loading" class="weak-tags-empty">暂无标签掌握度数据，先去刷题积累学习进度吧</div>
    </el-card>

    <el-card style="margin-top: 16px">
      <template #header><span>个人记忆资产备份与恢复</span></template>
      <div class="backup-desc">
        一键导出 FSRS 记忆稳定性/难度、SM-2 复习计划、收藏夹、自定义卡组与算法偏好（不含密码/Token）；
        恢复前可先预演统计，单事务幂等落库且不会覆盖其他用户数据。
      </div>
      <div class="backup-actions">
        <el-button type="primary" :loading="exporting" @click="handleExportBackup">导出记忆资产 JSON</el-button>
        <el-button :loading="restoring" @click="triggerUpload">上传 JSON 预演恢复</el-button>
        <input
          ref="fileInputRef"
          type="file"
          accept=".json,application/json"
          style="display: none"
          @change="handleFileChosen"
        />
      </div>
      <el-alert
        v-if="restoreStats"
        :title="`${restoreStats.dryRun ? '预演统计' : '恢复完成'}：进度 ${restoreStats.progressCount} 条、收藏 ${restoreStats.favoriteCount} 条、卡组 ${restoreStats.deckCount} 个`"
        :description="`新增进度 ${restoreStats.progressCreated} / 更新 ${restoreStats.progressUpdated}，新增收藏 ${restoreStats.favoriteCreated}，新增卡组 ${restoreStats.deckCreated} / 更新 ${restoreStats.deckUpdated}`"
        :type="restoreStats.dryRun ? 'info' : 'success'"
        show-icon
        style="margin-top: 12px"
      >
        <template v-if="restoreStats.dryRun" #default>
          <el-button type="primary" size="small" :loading="restoring" @click="confirmRestore">确认落库恢复</el-button>
        </template>
      </el-alert>
    </el-card>

    <el-dialog v-model="milestoneVisible" title="阶段学习战报卡片" width="560px">
      <el-radio-group v-model="milestoneRange" @change="loadMilestoneCard">
        <el-radio-button value="30d">近 30 天</el-radio-button>
        <el-radio-button value="100d">百日冲刺</el-radio-button>
        <el-radio-button value="year">年度复盘</el-radio-button>
      </el-radio-group>
      <div v-if="milestoneCard" class="milestone-card" v-loading="milestoneLoading">
        <h3>{{ stageMeta.stageName }}战报 · {{ milestoneRangeLabel }}</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="学习天数">{{ milestoneCard.studyDays }} 天</el-descriptions-item>
          <el-descriptions-item label="最长连胜">{{ milestoneCard.maxStreak }} 天</el-descriptions-item>
          <el-descriptions-item label="掌握卡片总数">{{ milestoneCard.masteredCount }} 张</el-descriptions-item>
          <el-descriptions-item label="累计专注">{{ milestoneCard.totalFocusHours }} 小时</el-descriptions-item>
          <el-descriptions-item label="高产时段">{{ milestoneCard.peakHour }}</el-descriptions-item>
          <el-descriptions-item label="主打科目称号">{{ milestoneCard.subjectTitle }}</el-descriptions-item>
          <el-descriptions-item label="击败研友">{{ milestoneCard.beatPercentile }}%</el-descriptions-item>
        </el-descriptions>
      </div>
    </el-dialog>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/api/request'
import { exportMemoryBackup, restoreMemoryBackup } from '@/api/memoryBackup'
import type { MemoryRestoreStatsVO } from '@/api/memoryBackup'
import { getReadiness, getMilestoneCard } from '@/api/focus'
import type { ReadinessResultVO, MilestoneCardVO } from '@/api/focus'
import { downloadTextFile } from '@/utils/commonHelpers'
import { getStageMeta, getStageTagType } from '@/utils/learningStage'
import { getStageGoalTemplate, readStoredStageCode } from '@/utils/stageWorkspace'
import LearnSubpageHeader from '../components/LearnSubpageHeader.vue'

const activeStageCode = ref(readStoredStageCode() || 'POSTGRAD')
const stageMeta = computed(() => getStageMeta(activeStageCode.value))
const stageTagType = computed(() => getStageTagType(activeStageCode.value) || 'primary')
const stageGoal = computed(() => getStageGoalTemplate(activeStageCode.value))

const loading = ref(false)
const levelInfo = ref<any>({})
const streakInfo = ref<any>({})
const weakPoints = ref<any[]>([])
const weakTags = ref<any[]>([])
const achievements = ref<any[]>([])
const exporting = ref(false)
const restoring = ref(false)
const fileInputRef = ref<HTMLInputElement | null>(null)
const pendingArchive = ref('')
const restoreStats = ref<MemoryRestoreStatsVO | null>(null)
const readiness = ref<ReadinessResultVO | null>(null)
const milestoneVisible = ref(false)
const milestoneLoading = ref(false)
const milestoneRange = ref<'30d' | '100d' | 'year'>('30d')
const milestoneCard = ref<MilestoneCardVO | null>(null)
const milestoneRangeLabel = computed(() => milestoneRange.value === '100d' ? '百日冲刺' : milestoneRange.value === 'year' ? '年度复盘' : '近 30 天')

const loadMilestoneCard = async () => {
  milestoneLoading.value = true
  try {
    milestoneCard.value = (await getMilestoneCard(milestoneRange.value)).data
  } finally {
    milestoneLoading.value = false
  }
}

const openMilestoneDialog = () => {
  milestoneVisible.value = true
  loadMilestoneCard()
}

const handleExportBackup = async () => {
  exporting.value = true
  try {
    const res = await exportMemoryBackup()
    const stamp = new Date().toISOString().slice(0, 10).replace(/-/g, '')
    downloadTextFile(res.data || '', `card-learn-backup-${stamp}.json`, 'application/json;charset=utf-8')
    ElMessage.success('记忆资产已导出')
  } finally {
    exporting.value = false
  }
}

const triggerUpload = () => {
  fileInputRef.value?.click()
}

const handleFileChosen = async (event: Event) => {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (file.size > 8 * 1024 * 1024) {
    ElMessage.error('归档文件超过 8MB 上限')
    input.value = ''
    return
  }
  pendingArchive.value = await file.text()
  restoreStats.value = null
  restoring.value = true
  try {
    const res = await restoreMemoryBackup(pendingArchive.value, true)
    restoreStats.value = res.data
    ElMessage.success('预演统计完成，请确认是否落库')
  } finally {
    restoring.value = false
    input.value = ''
  }
}

const confirmRestore = async () => {
  if (!pendingArchive.value) return
  restoring.value = true
  try {
    const res = await restoreMemoryBackup(pendingArchive.value, false)
    restoreStats.value = res.data
    pendingArchive.value = ''
    ElMessage.success('记忆资产恢复完成')
  } finally {
    restoring.value = false
  }
}

const loadAll = async () => {
  loading.value = true
  try {
    const [lvRes, streakRes, weakRes, weakTagRes, achRes, readinessRes]: any[] = await Promise.allSettled([
      request.get('/incentive/level'),
      request.get('/incentive/streak'),
      request.get('/report/weak-points'),
      request.get('/learning/stats/weak-tags', { params: { limit: 20 } }),
      request.get('/incentive/achievements'),
      getReadiness()
    ])
    if (lvRes.status === 'fulfilled') levelInfo.value = lvRes.value.data || {}
    if (readinessRes.status === 'fulfilled') readiness.value = readinessRes.value.data || null
    if (streakRes.status === 'fulfilled') streakInfo.value = streakRes.value.data || {}
    if (weakRes.status === 'fulfilled') weakPoints.value = weakRes.value.data?.records || weakRes.value.data || []
    if (weakTagRes.status === 'fulfilled') weakTags.value = weakTagRes.value.data || []
    if (achRes.status === 'fulfilled') achievements.value = achRes.value.data || []
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.learn-subpage-shell {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}
.learn-subpage {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 20px 28px 40px;
}
.badge-list {
  display: flex;
  flex-wrap: wrap;
}
.backup-desc {
  font-size: 13px;
  color: #606266;
  line-height: 1.7;
  margin-bottom: 14px;
}
.backup-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}
.readiness-dim {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 8px;
  font-size: 13px;
  color: #606266;
  span { width: 190px; flex-shrink: 0; }
  :deep(.el-progress) { flex: 1; }
}
.milestone-card {
  margin-top: 16px;
  h3 { text-align: center; color: #4f63f0; margin-bottom: 14px; }
}
.weak-tags-empty {
  font-size: 13px;
  color: var(--el-text-color-secondary, #909399);
  padding: 16px 0;
  text-align: center;
}
@media (max-width: 768px) {
  .subpage-header { flex-wrap: wrap; gap: 8px; }
  .readiness-dim { flex-direction: column; align-items: stretch; gap: 4px; }
  .readiness-dim span { width: auto; }
}
</style>
