<template>
  <div class="qb-filter-card">
    <!-- 主筛选一行：高频核心筛选 + 折叠高级筛选 + 限时测验 -->
    <div class="filter-primary-row">
      <el-select
        :model-value="query.subjectId"
        placeholder="全部科目"
        clearable
        class="w-subject"
        @update:model-value="emit('subject-change', $event)"
      >
        <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
      </el-select>

      <el-input
        :model-value="query.keyword"
        placeholder="搜索题干 / 考点 / 出处"
        clearable
        class="w-keyword"
        @update:model-value="emit('update-query', { keyword: $event })"
        @keyup.enter="emit('search')"
        @clear="emit('search')"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>

      <el-radio-group
        :model-value="query.userFilter"
        size="small"
        class="state-radio"
        @update:model-value="emit('user-filter-change', String($event))"
      >
        <el-radio-button value="ALL">全部</el-radio-button>
        <el-radio-button value="UNATTEMPTED">未做</el-radio-button>
        <el-radio-button value="WRONG">错题</el-radio-button>
        <el-radio-button value="FAVORITED">收藏</el-radio-button>
      </el-radio-group>

      <el-tag v-if="query.cardId" closable type="primary" size="small" @close="emit('clear-card-filter')">
        限定卡片 #{{ query.cardId }}
      </el-tag>

      <div class="spacer" />

      <el-badge :value="advancedActiveCount" :hidden="advancedActiveCount === 0" type="primary">
        <el-button
          size="small"
          :type="showAdvanced ? 'primary' : 'default'"
          plain
          @click="showAdvanced = !showAdvanced"
        >
          {{ showAdvanced ? '收起筛选' : '高级筛选' }}
        </el-button>
      </el-badge>

      <el-button size="small" plain @click="emit('toggle-sidebar')">
        {{ sidebarCollapsed ? '显示目录' : '专注刷题' }}
      </el-button>

      <el-dropdown trigger="click" @command="(cmd: number) => emit('start-drill', cmd)">
        <el-button type="primary" size="small" :loading="launchingDrill">
          限时测验 ▾
        </el-button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item :command="5">按当前筛选抽 5 题快测</el-dropdown-item>
            <el-dropdown-item :command="10">按当前筛选抽 10 题专练</el-dropdown-item>
            <el-dropdown-item :command="20">按当前筛选抽 20 题冲刺</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>

    <!-- 可折叠高级筛选区：题源类型、具体题源、题型、错因归因 -->
    <el-collapse-transition>
      <div v-show="showAdvanced || !!query.mistakeReason" class="filter-advanced">
        <div class="adv-row">
          <el-select
            :model-value="query.sourceType"
            placeholder="题源类型"
            clearable
            style="width: 140px"
            @update:model-value="onAdvancedChange({ sourceType: $event || undefined })"
          >
            <el-option v-for="opt in SOURCE_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>

          <el-select
            :model-value="query.sourceId"
            placeholder="具体题源（真题/教材）"
            clearable
            filterable
            style="width: 240px"
            @update:model-value="onAdvancedChange({ sourceId: $event || undefined })"
          >
            <el-option
              v-for="src in sources"
              :key="src.sourceId"
              :label="`${src.sourceName} (${src.questionCount || 0})`"
              :value="src.sourceId"
            />
          </el-select>

          <el-select
            :model-value="query.questionType"
            placeholder="全部题型"
            clearable
            style="width: 128px"
            @update:model-value="onAdvancedChange({ questionType: $event || undefined })"
          >
            <el-option v-for="opt in QUESTION_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>

          <el-button size="small" link type="primary" @click="emit('reset')">重置全部条件</el-button>
        </div>

        <div v-if="mistakeStats && mistakeStats.totalWrong > 0" class="mistake-stats-bar">
          <span class="ms-title">错因归因（{{ mistakeStats.totalWrong }} 错题）：</span>
          <el-tag
            v-for="b in mistakeStats.byReason"
            :key="b.key"
            size="small"
            :type="query.mistakeReason === b.key ? 'danger' : 'warning'"
            :effect="query.mistakeReason === b.key ? 'dark' : 'light'"
            class="ms-chip"
            @click="emit('toggle-mistake-reason', b.key)"
          >
            {{ b.label }} ({{ b.count }})
          </el-tag>
          <el-button
            v-if="query.mistakeReason"
            link
            type="primary"
            size="small"
            @click="emit('clear-mistake-reason')"
          >
            清除错因
          </el-button>
        </div>
      </div>
    </el-collapse-transition>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { QUESTION_TYPE_OPTIONS, SOURCE_TYPE_OPTIONS } from '@/api/questionBank'
import type {
  QuestionMistakeStatsVO,
  QuestionQueryParams,
  QuestionSourceVO
} from '@/api/questionBank'

const props = defineProps<{
  query: QuestionQueryParams
  subjects: Array<{ subjectId: number; subjectName: string }>
  sources: QuestionSourceVO[]
  mistakeStats: QuestionMistakeStatsVO | null
  launchingDrill: boolean
  sidebarCollapsed: boolean
}>()

const emit = defineEmits<{
  (e: 'update-query', patch: Partial<QuestionQueryParams>): void
  (e: 'subject-change', subjectId: number | undefined): void
  (e: 'user-filter-change', filter: string): void
  (e: 'search'): void
  (e: 'reset'): void
  (e: 'clear-card-filter'): void
  (e: 'toggle-mistake-reason', reasonKey: string): void
  (e: 'clear-mistake-reason'): void
  (e: 'start-drill', count: number): void
  (e: 'toggle-sidebar'): void
}>()

const showAdvanced = ref(false)

const advancedActiveCount = computed(() => {
  let count = 0
  if (props.query.sourceType) count++
  if (props.query.sourceId) count++
  if (props.query.questionType) count++
  if (props.query.mistakeReason) count++
  return count
})

const onAdvancedChange = (patch: Partial<QuestionQueryParams>) => {
  emit('update-query', patch)
  emit('search')
}
</script>

<style scoped lang="scss">
.qb-filter-card {
  background: var(--el-bg-color);
  border-radius: 12px;
  border: 1px solid var(--el-border-color-lighter);
  padding: 10px 14px;
}

.filter-primary-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;

  .w-subject {
    width: 148px;
  }

  .w-keyword {
    width: 210px;
  }

  .spacer {
    flex: 1;
    min-width: 8px;
  }
}

.filter-advanced {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--el-border-color-lighter);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.adv-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.mistake-stats-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;

  .ms-title {
    font-size: 12px;
    font-weight: 600;
    color: var(--el-text-color-secondary);
  }

  .ms-chip {
    cursor: pointer;
  }
}
</style>
