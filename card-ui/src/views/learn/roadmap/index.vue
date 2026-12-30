<template>
  <div class="learn-subpage-shell">
    <LearnSubpageHeader title="自适应备考路线图">
      <template #actions>
        <el-select
          v-if="roadmapList.length > 0"
          v-model="activeRoadmapId"
          placeholder="切换考期路线图"
          style="width: 240px"
          @change="handleActivate"
        >
          <el-option
            v-for="item in roadmapList"
            :key="item.roadmapId"
            :label="`${item.title}（${item.targetExamDate}）`"
            :value="item.roadmapId"
          >
            <span>{{ item.title }}</span>
            <span style="float: right; color: #909399; font-size: 12px">
              {{ item.status === 'ACTIVE' ? '进行中' : item.status === 'COMPLETED' ? '已完成' : '已暂停' }}
            </span>
          </el-option>
        </el-select>
        <el-button v-if="roadmap" @click="replanVisible = true">一键动态重排</el-button>
        <el-button v-if="roadmap" @click="handleExportIcs">导出日历 (.ics)</el-button>
        <el-button type="primary" @click="createVisible = true">{{ roadmap ? '新建路线图' : '创建备考路线图' }}</el-button>
      </template>
    </LearnSubpageHeader>

    <div class="roadmap-page">

    <!-- 今日统一执行清单 -->
    <el-card v-if="todayTasks" style="margin-bottom: 16px">
      <template #header>
        <div class="card-head">
          <span>今日备考执行清单（第 {{ todayTasks.currentWeekIndex || 1 }} 周）</span>
          <el-tag v-if="todayTasks.paceStatus" :type="todayTasks.paceStatus === 'BEHIND' ? 'danger' : 'success'" size="small">
            {{ todayTasks.paceStatus === 'BEHIND' ? '进度落后' : '按计划推进' }}
          </el-tag>
        </div>
      </template>
      <el-row :gutter="16" style="margin-bottom: 12px">
        <el-col :span="8"><el-statistic title="距考试剩余" :value="todayTasks.daysToExam || 0" suffix="天" /></el-col>
        <el-col :span="8"><el-statistic title="今日待新学" :value="todayTasks.newCards.length" :suffix="`/ ${todayTasks.dailyNewTarget || 20} 张`" /></el-col>
        <el-col :span="8"><el-statistic title="今日到期复习" :value="todayTasks.todayDueReviewCount" suffix="张" /></el-col>
      </el-row>
      <el-table v-if="todayTasks.newCards.length > 0" :data="todayTasks.newCards.slice(0, 8)" size="small" border>
        <el-table-column prop="subjectName" label="科目" width="120" />
        <el-table-column prop="chapterName" label="章节" width="160" show-overflow-tooltip />
        <el-table-column prop="frontContent" label="今日新学题目" min-width="240" show-overflow-tooltip />
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/learn/study/${row.subjectId}`)">去学习</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 路线图总览与周里程碑 -->
    <el-card v-if="roadmap" v-loading="loading">
      <template #header>
        <div class="card-head">
          <span>{{ roadmap.title }}（考试日：{{ roadmap.targetExamDate }} · 考前留白 {{ roadmap.sprintReserveDays }} 天）</span>
          <span>完成度 {{ roadmap.completionRatePercent }}% ({{ roadmap.totalCompletedCards }} / {{ roadmap.totalTargetCards }})</span>
        </div>
      </template>

      <el-alert
        v-if="roadmap.overloaded || roadmap.paceStatus === 'BEHIND'"
        type="warning"
        :closable="false"
        style="margin-bottom: 14px"
        :title="`当前进度落后 ${roadmap.behindCards} 张或配额偏紧，建议将每日新学调整至 ${roadmap.suggestedDailyNewCards} 张并执行一键重排`"
      />

      <el-table :data="roadmap.milestones" border>
        <el-table-column label="周次" width="90">
          <template #default="{ row }">第 {{ row.weekIndex }} 周</template>
        </el-table-column>
        <el-table-column label="周期" width="200">
          <template #default="{ row }">{{ row.startDate }} ~ {{ row.endDate }}</template>
        </el-table-column>
        <el-table-column prop="subjectName" label="科目" width="130" />
        <el-table-column prop="chapterName" label="章节" min-width="180" show-overflow-tooltip />
        <el-table-column label="进度" width="180">
          <template #default="{ row }">
            <span>{{ row.completedCards }} / {{ row.targetCards }}</span>
            <el-progress
              :percentage="row.targetCards > 0 ? Math.min(100, Math.round(row.completedCards * 100 / row.targetCards)) : 100"
              :stroke-width="6"
            />
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-empty v-else description="尚未创建备考路线图，点击右上角按目标考期一键生成" />

    <!-- 创建路线图弹窗 -->
    <el-dialog v-model="createVisible" title="创建自适应备考路线图" width="560px">
      <div v-if="roadmapTemplates.length > 0" style="margin-bottom: 14px">
        <div style="font-size: 12.5px; color: var(--el-text-color-secondary, #606266); margin-bottom: 8px">
          官方推荐考期模板（点击一键套用）：
        </div>
        <div style="display: flex; flex-wrap: wrap; gap: 8px">
          <el-button
            v-for="tpl in roadmapTemplates"
            :key="tpl.id"
            size="small"
            plain
            type="primary"
            @click="applyRoadmapTemplate(tpl)"
          >
            {{ tpl.title }}
          </el-button>
        </div>
      </div>
      <el-form :model="createForm" label-width="115px">
        <el-form-item label="计划名称">
          <el-input v-model="createForm.title" placeholder="例如：408 考研一轮冲刺计划" />
        </el-form-item>
        <el-form-item label="目标考试日期" required>
          <el-date-picker v-model="createForm.targetExamDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备考科目" required>
          <el-select v-model="createForm.subjectIds" multiple placeholder="选择要纳入排程的科目" style="width: 100%">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="每日新学上限">
          <el-input-number v-model="createForm.dailyNewCards" :min="5" :max="100" :step="5" />
        </el-form-item>
        <el-form-item label="考前冲刺留白">
          <el-input-number v-model="createForm.sprintReserveDays" :min="0" :max="60" /> <span style="margin-left: 6px">天</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleCreate">生成路线图</el-button>
      </template>
    </el-dialog>

    <!-- 一键重排弹窗 -->
    <el-dialog v-model="replanVisible" title="一键动态重排剩余章节" width="440px">
      <el-form :model="replanForm" label-width="115px">
        <el-form-item label="调整每日新学">
          <el-input-number v-model="replanForm.dailyNewCards" :min="5" :max="100" :step="5" />
        </el-form-item>
        <el-form-item label="调整考试日期">
          <el-date-picker v-model="replanForm.targetExamDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replanVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleReplan">确认重排</el-button>
      </template>
    </el-dialog>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  activateRoadmap, createRoadmap, exportRoadmapIcs, getActiveRoadmap,
  getTodayRoadmapTasks, listRoadmaps, replanRoadmap
} from '@/api/fsrsRoadmap'
import type { RoadmapDetailVO, RoadmapListItemVO, RoadmapTodayVO } from '@/api/fsrsRoadmap'
import { downloadTextFile } from '@/utils/commonHelpers'
import LearnSubpageHeader from '../components/LearnSubpageHeader.vue'
import { useLearnPlatformConfig } from '@/composables/useLearnPlatformConfig'
import type { RoadmapTemplateConfig } from '@/api/adminGovernance'

const { platformConfig, loadPlatformConfig } = useLearnPlatformConfig()
const roadmapTemplates = computed(() => platformConfig.value.roadmap?.templates || [])

const applyRoadmapTemplate = (tpl: RoadmapTemplateConfig) => {
  createForm.title = tpl.title
  createForm.targetExamDate = tpl.targetExamDate
  createForm.dailyNewCards = tpl.dailyNewCards
  createForm.sprintReserveDays = tpl.sprintReserveDays
  ElMessage.success(`已套用模板「${tpl.title}」`)
}

const subjects = ref<any[]>([])
const roadmap = ref<RoadmapDetailVO | null>(null)
const todayTasks = ref<RoadmapTodayVO | null>(null)
const roadmapList = ref<RoadmapListItemVO[]>([])
const activeRoadmapId = ref<number | undefined>(undefined)
const loading = ref(false)
const submitting = ref(false)
const createVisible = ref(false)
const replanVisible = ref(false)

const createForm = reactive({
  title: '408 考研智能备考计划',
  targetExamDate: '',
  subjectIds: [] as number[],
  dailyNewCards: 20,
  sprintReserveDays: 14
})

const replanForm = reactive({
  targetExamDate: '',
  dailyNewCards: 25
})

const statusType = (status: string) => {
  if (status === 'COMPLETED') return 'success'
  if (status === 'BEHIND') return 'danger'
  if (status === 'ON_TRACK') return 'primary'
  return 'info'
}

const loadAll = async () => {
  loading.value = true
  try {
    const [activeRes, todayRes, listRes] = await Promise.all([
      getActiveRoadmap(), getTodayRoadmapTasks(), listRoadmaps()
    ])
    roadmap.value = activeRes.data
    todayTasks.value = todayRes.data
    roadmapList.value = listRes.data || []
    activeRoadmapId.value = roadmap.value?.roadmapId
    if (roadmap.value) {
      replanForm.dailyNewCards = roadmap.value.suggestedDailyNewCards || roadmap.value.dailyNewCards
      replanForm.targetExamDate = roadmap.value.targetExamDate
    }
  } finally {
    loading.value = false
  }
}

const handleActivate = async (roadmapId: number) => {
  if (!roadmapId || roadmapId === roadmap.value?.roadmapId) return
  submitting.value = true
  try {
    await activateRoadmap(roadmapId)
    ElMessage.success('已切换活跃考期路线图')
    await loadAll()
  } finally {
    submitting.value = false
  }
}

const handleExportIcs = async () => {
  try {
    const res = await exportRoadmapIcs()
    const data = res.data
    if (!data?.eventCount || !data?.content) {
      ElMessage.warning('当前路线图暂无可导出的日程事件')
      return
    }
    downloadTextFile(data.content, data.fileName, data.mimeType || 'text/calendar;charset=utf-8')
    ElMessage.success(`已导出 ${data.eventCount} 个日程事件，可导入手机日历`)
  } catch {
    ElMessage.error('导出备考日历失败，请确认已有进行中的路线图')
  }
}

const handleCreate = async () => {
  if (!createForm.targetExamDate || createForm.subjectIds.length === 0) {
    ElMessage.warning('请选择考试日期和至少一个科目')
    return
  }
  submitting.value = true
  try {
    await createRoadmap({ ...createForm })
    ElMessage.success('备考路线图已生成')
    createVisible.value = false
    loadAll()
  } finally {
    submitting.value = false
  }
}

const handleReplan = async () => {
  submitting.value = true
  try {
    await replanRoadmap({
      targetExamDate: replanForm.targetExamDate || undefined,
      dailyNewCards: replanForm.dailyNewCards
    })
    ElMessage.success('已按剩余未学卡片完成动态重排')
    replanVisible.value = false
    loadAll()
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  const [res, cfg] = await Promise.all([getSubjectList(), loadPlatformConfig()])
  if (cfg.roadmap) {
    createForm.dailyNewCards = cfg.roadmap.defaultDailyNewCards || 20
    createForm.sprintReserveDays = cfg.roadmap.defaultSprintReserveDays ?? 14
  }
  subjects.value = res.data || []
  loadAll()
})
</script>

<style scoped>
.learn-subpage-shell {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}
.roadmap-page {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 20px 28px 40px;
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
@media (max-width: 768px) {
  .roadmap-page { padding: 12px; }
}
</style>
