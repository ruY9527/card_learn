<template>
  <el-card v-if="digest" class="digest-card" shadow="never">
    <template #header>
      <div class="digest-head">
        <span>本周错题复盘摘要（{{ digest.rangeStart }} ~ {{ digest.rangeEnd }}）</span>
        <el-button link type="primary" @click="emit('refresh')">刷新</el-button>
      </div>
    </template>
    <div class="digest-metrics">
      <el-statistic title="近7天错题" :value="digest.recentWrongCount" />
      <el-statistic title="连续失败≥2" :value="digest.repeatFailCount" />
      <el-statistic title="下周建议每日攻克" :value="digest.suggestedDailyCards" suffix="张" />
    </div>
    <p class="digest-advice">{{ digest.advice }}</p>
    <el-row :gutter="16">
      <el-col :span="12">
        <div class="digest-subtitle">按科目占比</div>
        <div v-if="digest.subjectShares.length === 0" class="digest-empty">暂无错题分布</div>
        <div v-for="s in digest.subjectShares" :key="s.subjectId" class="digest-share-row">
          <span>{{ s.subjectName }}</span>
          <el-progress :percentage="s.percent" :stroke-width="6" style="flex: 1; margin: 0 10px" />
          <span class="digest-share-num">{{ s.count }} 张 · {{ s.percent }}%</span>
        </div>
      </el-col>
      <el-col :span="12">
        <div class="digest-subtitle">重复失败 Top-5</div>
        <div v-if="digest.topRepeatCards.length === 0" class="digest-empty">暂无连续失败卡片</div>
        <el-table v-else :data="digest.topRepeatCards" size="small" border max-height="220">
          <el-table-column prop="subjectName" label="科目" width="90" />
          <el-table-column prop="frontContent" label="题目" show-overflow-tooltip />
          <el-table-column prop="failStreak" label="连败" width="60" />
        </el-table>
      </el-col>
    </el-row>
  </el-card>
</template>

<script setup lang="ts">
import type { WrongWeeklyDigestVO } from '@/api/deepStudy'

defineProps<{
  digest: WrongWeeklyDigestVO | null
}>()

const emit = defineEmits<{
  (e: 'refresh'): void
}>()
</script>

<style scoped lang="scss">
.digest-card { margin-bottom: 16px; }
.digest-head { display: flex; justify-content: space-between; align-items: center; font-weight: 600; }
.digest-metrics { display: flex; gap: 42px; padding: 4px 0 12px; }
.digest-advice { font-size: 13px; color: #606266; margin: 0 0 14px; }
.digest-subtitle { font-size: 13px; font-weight: 600; margin-bottom: 8px; }
.digest-share-row { display: flex; align-items: center; font-size: 12px; margin-bottom: 6px; }
.digest-share-num { min-width: 96px; text-align: right; color: #606266; }
.digest-empty { font-size: 12px; color: #909399; padding: 12px 0; }
</style>
