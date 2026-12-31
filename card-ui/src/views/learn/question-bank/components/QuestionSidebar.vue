<template>
  <aside class="qb-sidebar">
    <div class="sidebar-head">
      <div class="head-left">
        <span class="head-title">题目目录</span>
        <el-tag size="small" type="info" effect="plain" round>{{ total }} 题</el-tag>
      </div>
      <div class="head-actions">
        <el-radio-group v-model="viewMode" size="small">
          <el-radio-button value="list">列表</el-radio-button>
          <el-radio-button value="grid">题号</el-radio-button>
        </el-radio-group>
        <el-button link type="info" size="small" title="收起目录（快捷键 F）" @click="emit('collapse')">
          收起
        </el-button>
      </div>
    </div>

    <div v-loading="loading" class="question-list">
      <el-empty v-if="!loading && questions.length === 0" description="暂无匹配题目" :image-size="60" />

      <!-- 紧凑答题卡题号视图 -->
      <template v-else-if="viewMode === 'grid'">
        <div class="sheet-legend">
          <span><i class="dot ok" />正确</span>
          <span><i class="dot err" />做错</span>
          <span><i class="dot idle" />未做</span>
        </div>
        <div class="sheet-grid">
          <button
            v-for="(item, idx) in questions"
            :key="item.questionId"
            type="button"
            class="sheet-cell"
            :class="[
              stateClass(item),
              { active: activeQuestionId === item.questionId }
            ]"
            :title="stripText(item.stem, 60)"
            @click="emit('select', item)"
          >
            <span>{{ baseOffset + idx + 1 }}</span>
            <span v-if="item.userStat?.favorited === 1" class="cell-star">★</span>
          </button>
        </div>
      </template>

      <!-- 紧凑列表视图 -->
      <template v-else>
        <div
          v-for="(item, idx) in questions"
          :key="item.questionId"
          class="q-list-item"
          :class="{ active: activeQuestionId === item.questionId }"
          @click="emit('select', item)"
        >
          <div class="q-item-top">
            <span class="q-no">#{{ baseOffset + idx + 1 }}</span>
            <el-tag size="small" :type="getSourceTypeMeta(item.sourceType).tagType" effect="light">
              {{ getSourceTypeMeta(item.sourceType).label }}
            </el-tag>
            <span class="q-type">{{ getQuestionTypeLabel(item.questionType) }}</span>
            <div class="spacer" />
            <span v-if="item.userStat?.favorited === 1" class="fav-star" title="已收藏">★</span>
            <span class="state-dot" :class="stateClass(item)" />
          </div>
          <div class="q-item-stem">{{ stripText(item.stem, 48) }}</div>
          <div class="q-item-foot">
            <span class="foot-source">{{ formatSourceBadge(item) }}</span>
            <span v-if="item.cardLinks && item.cardLinks.length > 0" class="card-cnt">
              {{ item.cardLinks.length }} 卡
            </span>
          </div>
        </div>
      </template>
    </div>

    <div class="sidebar-pager">
      <el-pagination
        :current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        small
        background
        layout="prev, pager, next"
        @current-change="(p: number) => emit('page-change', p)"
      />
    </div>
  </aside>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { formatSourceBadge, getQuestionTypeLabel, getSourceTypeMeta } from '@/api/questionBank'
import type { QuestionVO } from '@/api/questionBank'

const props = defineProps<{
  questions: QuestionVO[]
  activeQuestionId: number | null
  loading: boolean
  total: number
  pageNum: number
  pageSize: number
}>()

const emit = defineEmits<{
  (e: 'select', item: QuestionVO): void
  (e: 'page-change', page: number): void
  (e: 'collapse'): void
}>()

const viewMode = ref<'list' | 'grid'>('list')

const baseOffset = computed(() => (props.pageNum - 1) * props.pageSize)

const stateClass = (item: QuestionVO) => {
  if (item.userStat?.lastIsCorrect === 1) return 'ok'
  if (item.userStat?.lastIsCorrect === 0) return 'err'
  return 'idle'
}

const stripText = (text?: string, maxLen = 48) => {
  if (!text) return ''
  const clean = text.replace(/[#*`>$\n\r]/g, ' ').replace(/\s+/g, ' ').trim()
  return clean.length > maxLen ? `${clean.slice(0, maxLen)}…` : clean
}
</script>

<style scoped lang="scss">
.qb-sidebar {
  position: sticky;
  top: 72px;
  background: var(--el-bg-color);
  border-radius: 14px;
  border: 1px solid var(--el-border-color-lighter);
  display: flex;
  flex-direction: column;
  max-height: calc(100vh - 92px);
  overflow: hidden;
}

.sidebar-head {
  padding: 10px 12px;
  border-bottom: 1px solid var(--el-border-color-extra-light);
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;

  .head-left {
    display: flex;
    align-items: center;
    gap: 6px;
  }

  .head-title {
    font-size: 13.5px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  .head-actions {
    display: flex;
    align-items: center;
    gap: 6px;
  }
}

.question-list {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.sheet-legend {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 4px 6px 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);

  span {
    display: inline-flex;
    align-items: center;
    gap: 5px;
  }

  .dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    display: inline-block;
    &.ok { background: var(--el-color-success); }
    &.err { background: var(--el-color-danger); }
    &.idle { background: var(--el-border-color); }
  }
}

.sheet-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8px;
  padding: 2px 4px;
}

.sheet-cell {
  position: relative;
  height: 38px;
  border-radius: 9px;
  border: 1.5px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-blank);
  color: var(--el-text-color-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.15s;

  &.ok {
    border-color: var(--el-color-success-light-5);
    background: var(--el-color-success-light-9);
    color: var(--el-color-success-dark-2);
  }

  &.err {
    border-color: var(--el-color-danger-light-5);
    background: var(--el-color-danger-light-9);
    color: var(--el-color-danger-dark-2);
  }

  &:hover {
    border-color: var(--el-color-primary);
  }

  &.active {
    border-color: var(--el-color-primary);
    box-shadow: 0 0 0 2px var(--el-color-primary-light-7);
  }

  .cell-star {
    position: absolute;
    top: 1px;
    right: 3px;
    font-size: 10px;
    color: var(--el-color-warning);
  }
}

.q-list-item {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  padding: 8px 10px;
  cursor: pointer;
  transition: border-color 0.15s, background-color 0.15s;
  background: var(--el-bg-color);

  &:hover {
    border-color: var(--el-color-primary-light-5);
    background: var(--el-fill-color-light);
  }

  &.active {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
  }

  .q-item-top {
    display: flex;
    align-items: center;
    gap: 5px;
    margin-bottom: 4px;

    .q-no {
      font-weight: 700;
      font-size: 12px;
      color: var(--el-color-primary);
    }

    .q-type {
      font-size: 11.5px;
      color: var(--el-text-color-secondary);
    }

    .spacer {
      flex: 1;
    }

    .fav-star {
      color: var(--el-color-warning);
      font-size: 12px;
    }

    .state-dot {
      width: 7px;
      height: 7px;
      border-radius: 50%;
      &.ok { background: var(--el-color-success); }
      &.err { background: var(--el-color-danger); }
      &.idle { background: var(--el-border-color); }
    }
  }

  .q-item-stem {
    font-size: 12.5px;
    color: var(--el-text-color-primary);
    line-height: 1.45;
    margin-bottom: 4px;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }

  .q-item-foot {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 6px;
    font-size: 11px;
    color: var(--el-text-color-placeholder);

    .foot-source {
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .card-cnt {
      color: var(--el-color-primary);
      font-weight: 600;
      flex-shrink: 0;
    }
  }
}

.sidebar-pager {
  padding: 8px;
  border-top: 1px solid var(--el-border-color-extra-light);
  display: flex;
  justify-content: center;
}

@media (max-width: 1024px) {
  .qb-sidebar {
    position: static;
    max-height: 320px;
  }
}
</style>
