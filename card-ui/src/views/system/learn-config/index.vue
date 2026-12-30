<template>
  <div class="learn-config-page">
    <div class="page-head">
      <div>
        <h2>学习端模块与规则配置中心</h2>
        <p class="page-sub">统一管理学习中心首页 11 大功能入口、番茄钟激励规则、快测/风险预测/听背参数、官方路线图模板及社区风控开关</p>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="loadConfig">重新加载</el-button>
        <el-button type="warning" plain :loading="resetting" @click="handleReset">恢复默认</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存全部配置</el-button>
      </div>
    </div>

    <el-card shadow="never" v-loading="loading">
      <el-tabs v-model="activeTab">
        <!-- Tab 1: 学习中心首页快捷入口管理 -->
        <el-tab-pane label="首页功能入口（11宫格）" name="shortcuts">
          <div class="tab-tip">
            关闭某个模块的「启用」开关后，学习中心首页将立即隐藏该入口；支持修改图标、标题、副标题、主推高亮与展示顺序。
          </div>
          <el-table :data="form.shortcuts" border stripe size="small">
            <el-table-column label="排序" width="110" align="center">
              <template #default="{ $index }">
                <el-button link type="primary" :disabled="$index === 0" @click="moveShortcut($index, -1)">上移</el-button>
                <el-button link type="primary" :disabled="$index === form.shortcuts.length - 1" @click="moveShortcut($index, 1)">下移</el-button>
              </template>
            </el-table-column>
            <el-table-column label="启用" width="76" align="center">
              <template #default="{ row }">
                <el-switch v-model="row.enabled" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="主推" width="76" align="center">
              <template #default="{ row }">
                <el-switch v-model="row.primary" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="图标" width="84">
              <template #default="{ row }">
                <el-input v-model="row.icon" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="标题" width="170">
              <template #default="{ row }">
                <el-input v-model="row.title" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="副标题描述" min-width="240">
              <template #default="{ row }">
                <el-input v-model="row.desc" size="small" />
              </template>
            </el-table-column>
            <el-table-column prop="path" label="目标路由" width="170" />
          </el-table>
        </el-tab-pane>

        <!-- Tab 2: 专注番茄钟规则 -->
        <el-tab-pane label="专注番茄钟规则" name="focus">
          <el-form label-width="180px" class="rule-form">
            <el-row :gutter="20">
              <el-col :span="12">
                <el-form-item label="有效专注最低时长 (分钟)">
                  <el-input-number v-model="form.focus.minAwardMinutes" :min="1" :max="120" />
                  <span class="field-hint">单轮实际专注达到该时长才计为有效并奖励经验</span>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="每日奖励次数上限">
                  <el-input-number v-model="form.focus.dailyAwardLimit" :min="1" :max="20" />
                  <span class="field-hint">防刷上限，每日最多发放经验的有效番茄次数</span>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="单次有效专注经验 (EXP)">
                  <el-input-number v-model="form.focus.awardExp" :min="0" :max="200" :step="5" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="首页今日专注目标 (分钟)">
                  <el-input-number v-model="form.focus.dailyGoalMinutes" :min="10" :max="600" :step="10" />
                  <span class="field-hint">驱动学习中心「今日备考目标进度」专注进度条</span>
                </el-form-item>
              </el-col>
            </el-row>

            <el-divider content-position="left">番茄钟时长预设胶囊</el-divider>
            <div class="preset-editor">
              <div v-for="(p, idx) in form.focus.presets" :key="idx" class="preset-edit-row">
                <el-input-number v-model="p.minutes" :min="1" :max="180" size="small" style="width: 120px" />
                <span class="unit-txt">分钟</span>
                <el-input v-model="p.label" size="small" placeholder="预设标签（如 25m 初中）" style="width: 220px" />
                <el-button link type="danger" :disabled="form.focus.presets.length <= 1" @click="form.focus.presets.splice(idx, 1)">删除</el-button>
              </div>
              <el-button size="small" plain type="primary" @click="form.focus.presets.push({ minutes: 35, label: '35m 自定义' })">
                + 新增时长预设
              </el-button>
            </div>
          </el-form>
        </el-tab-pane>

        <!-- Tab 3: 快测 / 风险预测 / 语音听背 -->
        <el-tab-pane label="快测 · 风险预测 · 听背" name="study-tools">
          <el-row :gutter="24">
            <el-col :span="8">
              <el-card shadow="never" class="sub-box">
                <template #header><span>考前冲刺快测</span></template>
                <el-form label-position="top">
                  <el-form-item label="默认组卷题量 (题)">
                    <el-input-number v-model="form.quiz.defaultCount" :min="5" :max="100" style="width: 100%" />
                  </el-form-item>
                  <el-form-item label="默认限时 (分钟)">
                    <el-input-number v-model="form.quiz.defaultTimeLimitMinutes" :min="3" :max="180" style="width: 100%" />
                  </el-form-item>
                  <el-form-item label="默认同步错题到复习算法">
                    <el-switch v-model="form.quiz.defaultSyncToSm2" active-text="开启" inactive-text="关闭" />
                  </el-form-item>
                </el-form>
              </el-card>
            </el-col>

            <el-col :span="8">
              <el-card shadow="never" class="sub-box">
                <template #header><span>考前风险预测阈值</span></template>
                <el-form label-position="top">
                  <el-form-item label="风险榜默认返回条数 (Top-K)">
                    <el-input-number v-model="form.sprintRisk.defaultTopK" :min="5" :max="100" style="width: 100%" />
                  </el-form-item>
                  <el-form-item label="速查讲义默认导出条数">
                    <el-input-number v-model="form.sprintRisk.cheatSheetTopK" :min="5" :max="100" style="width: 100%" />
                  </el-form-item>
                  <el-form-item label="高危风险分阈值 (40–95)">
                    <el-input-number v-model="form.sprintRisk.highRiskThreshold" :min="40" :max="95" style="width: 100%" />
                  </el-form-item>
                  <el-form-item label="中危风险分阈值 (15–70)">
                    <el-input-number v-model="form.sprintRisk.mediumRiskThreshold" :min="15" :max="70" style="width: 100%" />
                  </el-form-item>
                </el-form>
              </el-card>
            </el-col>

            <el-col :span="8">
              <el-card shadow="never" class="sub-box">
                <template #header><span>通勤语音听背 (TTS)</span></template>
                <el-form label-position="top">
                  <el-form-item label="默认播单条数">
                    <el-input-number v-model="form.audio.defaultLimit" :min="5" :max="100" style="width: 100%" />
                  </el-form-item>
                  <el-form-item label="默认朗读语速">
                    <el-select v-model="form.audio.defaultRate" style="width: 100%">
                      <el-option label="0.75x 慢速" :value="0.75" />
                      <el-option label="0.8x 舒缓" :value="0.8" />
                      <el-option label="1.0x 标准" :value="1.0" />
                      <el-option label="1.25x 轻快" :value="1.25" />
                      <el-option label="1.5x 倍速" :value="1.5" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="默认思考停顿 (秒)">
                    <el-input-number v-model="form.audio.defaultPauseSeconds" :min="1" :max="15" style="width: 100%" />
                  </el-form-item>
                  <el-form-item label="播单卡片排序策略">
                    <el-select v-model="form.audio.sortStrategy" style="width: 100%">
                      <el-option label="按难度从高到低 (DIFFICULTY_DESC)" value="DIFFICULTY_DESC" />
                      <el-option label="按最新录入优先 (LATEST_DESC)" value="LATEST_DESC" />
                      <el-option label="随机乱序混排 (RANDOM)" value="RANDOM" />
                    </el-select>
                  </el-form-item>
                </el-form>
              </el-card>
            </el-col>
          </el-row>
        </el-tab-pane>

        <!-- Tab 4: 路线图与官方考期模板 -->
        <el-tab-pane label="路线图与官方考期模板" name="roadmap">
          <el-form inline class="roadmap-defaults">
            <el-form-item label="默认每日新学目标">
              <el-input-number v-model="form.roadmap.defaultDailyNewCards" :min="5" :max="200" />
            </el-form-item>
            <el-form-item label="默认考前冲刺留白 (天)">
              <el-input-number v-model="form.roadmap.defaultSprintReserveDays" :min="0" :max="60" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" plain @click="addRoadmapTemplate">+ 新增官方考期模板</el-button>
            </el-form-item>
          </el-form>

          <el-table :data="form.roadmap.templates" border stripe size="small">
            <el-table-column label="模板名称" min-width="190">
              <template #default="{ row }">
                <el-input v-model="row.title" size="small" placeholder="如：2027 考研 408 全程备考" />
              </template>
            </el-table-column>
            <el-table-column label="目标考试日期" width="160">
              <template #default="{ row }">
                <el-date-picker
                  v-model="row.targetExamDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  size="small"
                  style="width: 100%"
                />
              </template>
            </el-table-column>
            <el-table-column label="每日新卡" width="120">
              <template #default="{ row }">
                <el-input-number v-model="row.dailyNewCards" :min="5" :max="200" size="small" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="留白天数" width="120">
              <template #default="{ row }">
                <el-input-number v-model="row.sprintReserveDays" :min="0" :max="60" size="small" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="模板说明" min-width="220">
              <template #default="{ row }">
                <el-input v-model="row.description" size="small" placeholder="适用人群与阶段说明" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ $index }">
                <el-button link type="danger" :disabled="form.roadmap.templates.length <= 1" @click="form.roadmap.templates.splice($index, 1)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- Tab 5: 社区与卡组风控 -->
        <el-tab-pane label="广场与自习室风控开关" name="community">
          <el-form label-width="220px" class="rule-form">
            <el-form-item label="允许普通用户公开卡组到广场">
              <el-switch v-model="form.community.allowPublicDeck" active-text="允许" inactive-text="暂停开放" />
              <span class="field-hint">关闭后，用户仍可自建私密卡组，但无法公开上线到广场（管理员不受限）</span>
            </el-form-item>
            <el-form-item label="允许普通用户新建研友自习室">
              <el-switch v-model="form.community.allowCreateGroup" active-text="允许" inactive-text="暂停开放" />
              <span class="field-hint">关闭后，仅保留现有自习室运行，防止垃圾建组</span>
            </el-form-item>
            <el-form-item label="单卡组最大卡片容量">
              <el-input-number v-model="form.community.maxCardsPerDeck" :min="20" :max="2000" :step="50" />
            </el-form-item>
            <el-form-item label="自习室默认人数上限">
              <el-input-number v-model="form.community.defaultGroupMaxMembers" :min="5" :max="200" :step="5" />
            </el-form-item>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminLearnConfig,
  updateAdminLearnConfig,
  resetAdminLearnConfig,
  type LearnPlatformConfig
} from '@/api/adminGovernance'
import { DEFAULT_LEARN_PLATFORM_CONFIG } from '@/composables/useLearnPlatformConfig'

const activeTab = ref('shortcuts')
const loading = ref(false)
const saving = ref(false)
const resetting = ref(false)
const form = ref<LearnPlatformConfig>(JSON.parse(JSON.stringify(DEFAULT_LEARN_PLATFORM_CONFIG)))

const loadConfig = async () => {
  loading.value = true
  try {
    const res = await getAdminLearnConfig()
    if (res.data) {
      form.value = res.data
    }
  } finally {
    loading.value = false
  }
}

const moveShortcut = (index: number, delta: number) => {
  const target = index + delta
  if (target < 0 || target >= form.value.shortcuts.length) return
  const arr = [...form.value.shortcuts]
  const [moved] = arr.splice(index, 1)
  arr.splice(target, 0, moved)
  arr.forEach((item, i) => {
    item.sortOrder = i + 1
  })
  form.value.shortcuts = arr
}

const addRoadmapTemplate = () => {
  form.value.roadmap.templates.push({
    id: `tpl-${Date.now()}`,
    title: '新考期官方备考模板',
    targetExamDate: '2027-06-07',
    dailyNewCards: form.value.roadmap.defaultDailyNewCards || 20,
    sprintReserveDays: form.value.roadmap.defaultSprintReserveDays || 14,
    description: ''
  })
}

const handleSave = async () => {
  saving.value = true
  try {
    form.value.shortcuts.forEach((item, i) => {
      item.sortOrder = i + 1
    })
    const res = await updateAdminLearnConfig(form.value)
    if (res.data) {
      form.value = res.data
    }
    ElMessage.success('学习端配置已保存并立即生效')
  } finally {
    saving.value = false
  }
}

const handleReset = async () => {
  await ElMessageBox.confirm('确认将所有学习端模块开关与规则重置为出厂默认值？', '恢复默认确认', {
    type: 'warning'
  })
  resetting.value = true
  try {
    const res = await resetAdminLearnConfig()
    if (res.data) {
      form.value = res.data
    }
    ElMessage.success('已恢复出厂默认配置')
  } finally {
    resetting.value = false
  }
}

onMounted(() => {
  loadConfig()
})
</script>

<style scoped lang="scss">
.learn-config-page {
  padding: 4px 0;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;

  h2 {
    margin: 0;
    font-size: 20px;
  }

  .page-sub {
    margin: 4px 0 0;
    font-size: 13px;
    color: var(--el-text-color-secondary, #909399);
  }
}

.head-actions {
  display: flex;
  gap: 8px;
}

.tab-tip {
  margin-bottom: 12px;
  padding: 10px 14px;
  border-radius: 8px;
  background: var(--el-fill-color-lighter, #f5f7fb);
  font-size: 13px;
  color: var(--el-text-color-secondary, #606266);
}

.rule-form {
  max-width: 960px;
  padding-top: 8px;
}

.field-hint {
  margin-left: 12px;
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
}

.preset-editor {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-left: 24px;
}

.preset-edit-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.unit-txt {
  font-size: 13px;
  color: var(--el-text-color-secondary, #606266);
}

.sub-box {
  height: 100%;
}

.roadmap-defaults {
  margin-bottom: 12px;
}
</style>
