<template>
  <section v-if="digest" class="digest-card">
    <div class="digest-head">
      <div class="digest-title-row">
        <span class="digest-title">本周错题复盘摘要</span>
        <el-tag size="small" type="info" effect="plain" round>
          {{ digest.rangeStart }} ~ {{ digest.rangeEnd }}
        </el-tag>
      </div>
      <el-button link type="primary" :icon="Refresh" @click="emit('refresh')">刷新</el-button>
    </div>

    <div class="digest-kpi-grid">
      <div class="kpi-tile danger">
        <span class="kpi-label">近 7 天错题</span>
        <span class="kpi-value">{{ digest.recentWrongCount }}<small> 题</small></span>
      </div>
      <div class="kpi-tile warning">
        <span class="kpi-label">连续失败 ≥ 2</span>
        <span class="kpi-value">{{ digest.repeatFailCount }}<small> 题</small></span>
      </div>
      <div class="kpi-tile primary">
        <span class="kpi-label">下周建议每日攻克</span>
        <span class="kpi-value">{{ digest.suggestedDailyCards }}<small> 张</small></span>
      </div>
    </div>

    <div class="digest-advice-box">{{ digest.advice }}</div>

    <div class="digest-bottom-grid">
      <div class="digest-sub-box">
        <div class="digest-subtitle">按科目占比</div>
        <div v-if="digest.subjectShares.length === 0" class="digest-empty">暂无错题分布数据</div>
        <div v-for="s in digest.subjectShares" :key="s.subjectId" class="digest-share-row">
          <span class="share-name">{{ s.subjectName }}</span>
          <el-progress :percentage="s.percent" :stroke-width="7" :show-text="false" style="flex: 1" />
          <span class="digest-share-num">{{ s.count }} 张 · {{ s.percent }}%</span>
        </div>
      </div>

      <div class="digest-sub-box">
        <div class="digest-subtitle">重复失败 Top-5</div>
        <div v-if="digest.topRepeatCards.length === 0" class="digest-empty">暂无连续失败卡片</div>
        <el-table v-else :data="digest.topRepeatCards" size="small" border stripe max-height="220">
          <el-table-column prop="subjectName" label="科目" width="100" align="center" />
          <el-table-column prop="frontContent" label="题目" show-overflow-tooltip />
          <el-table-column prop="failStreak" label="连败" width="68" align="center" />
        </el-table>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { Refresh } from '@element-plus/icons-vue'
import type { WrongWeeklyDigestVO } from '@/api/deepStudy'

defineProps<{
  digest: WrongWeeklyDigestVO | null
}>()

const emit = defineEmits<{
  (e: 'refresh'): void
}>()
</script>

<style scoped lang="scss">
.digest-card {
  margin-bottom: 18px;
  padding: 20px 22px;
  border-radius: 14px;
  background: var(--el-fill-color-lighter, #f8f9fc);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.digest-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.digest-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.digest-title {
  font-size: 15.5px;
  font-weight: 700;
  color: var(--el-text-color-primary, #1a1a2e);
}

.digest-kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 14px;
}

.kpi-tile {
  padding: 14px 18px;
  border-radius: 12px;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  display: flex;
  flex-direction: column;
  gap: 4px;

  .kpi-label {
    font-size: 12px;
    color: var(--el-text-color-secondary, #6b7280);
  }

  .kpi-value {
    font-size: 26px;
    font-weight: 800;
    line-height: 1.1;
    font-variant-numeric: tabular-nums;
    color: var(--el-text-color-primary, #1a1a2e);

    small {
      font-size: 12px;
      font-weight: 500;
      color: var(--el-text-color-secondary, #8c93a3);
    }
  }

  &.danger .kpi-value { color: #ef4444; }
  &.warning .kpi-value { color: #f59e0b; }
  &.primary .kpi-value { color: #4f6ef7; }
}

.digest-advice-box {
  padding: 10px 14px;
  margin-bottom: 14px;
  border-radius: 10px;
  background: rgba(79, 110, 247, 0.07);
  border-left: 3px solid #4f6ef7;
  font-size: 13px;
  color: var(--el-text-color-regular, #4b5563);
  line-height: 1.5;
}

.digest-bottom-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.digest-sub-box {
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.digest-subtitle {
  font-size: 13px;
  font-weight: 700;
  color: var(--el-text-color-primary, #1f2937);
  margin-bottom: 10px;
}

.digest-share-row {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12.5px;
  margin-bottom: 8px;

  .share-name {
    min-width: 84px;
    color: var(--el-text-color-regular, #4b5563);
  }
}

.digest-share-num {
  min-width: 96px;
  text-align: right;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary, #6b7280);
}

.digest-empty {
  font-size: 12.5px;
  color: var(--el-text-color-placeholder, #9ca3af);
  padding: 14px 0;
  text-align: center;
}

@media (max-width: 768px) {
  .digest-kpi-grid { grid-template-columns: 1fr; }
  .digest-bottom-grid { grid-template-columns: 1fr; }
}
</style>
