<template>
  <el-form :inline="true" class="search-form">
    <el-form-item label="科目">
      <el-select
        v-model="queryParams.subjectId"
        placeholder="请选择科目"
        clearable
        style="width: 200px"
        popper-class="subject-select-popper"
      >
        <el-option
          v-for="item in subjectList"
          :key="item.subjectId"
          :label="item.subjectName"
          :value="item.subjectId"
        />
      </el-select>
    </el-form-item>
    <el-form-item label="章节">
      <el-cascader
        :model-value="queryChapterPath"
        :options="chapterOptions"
        :props="{ checkStrictly: true, value: 'chapterId', label: 'chapterName', emitPath: true }"
        clearable
        placeholder="全部章节"
        style="width: 220px"
        popper-class="chapter-select-popper"
        @update:model-value="emit('update:queryChapterPath', ($event as number[]) || [])"
      />
    </el-form-item>
    <el-form-item label="正面内容">
      <el-input
        v-model="queryParams.frontContent"
        placeholder="请输入正面内容"
        clearable
        style="width: 200px"
      />
    </el-form-item>
    <el-form-item class="search-actions">
      <el-button type="primary" :icon="Search" @click="emit('search')">查询</el-button>
      <el-button :icon="Refresh" @click="emit('reset')">重置</el-button>
    </el-form-item>
  </el-form>
</template>

<script setup lang="ts">
import { Search, Refresh } from '@element-plus/icons-vue'
import type { Subject } from '@/api/types'
import type { ChapterTreeVO } from '@/api/deepStudy'

export interface CardQueryParams {
  subjectId: number | undefined
  chapterId: number | undefined
  frontContent: string | undefined
  pageNum: number
  pageSize: number
}

defineProps<{
  queryParams: CardQueryParams
  queryChapterPath: number[]
  subjectList: Subject[]
  chapterOptions: ChapterTreeVO[]
}>()

const emit = defineEmits<{
  (e: 'update:queryChapterPath', value: number[]): void
  (e: 'search'): void
  (e: 'reset'): void
}>()
</script>

<style scoped lang="scss">
.search-form {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 0;
  padding: 16px 16px 0;
  margin-bottom: 16px;
  background: var(--el-fill-color-lighter);
  border-radius: 10px;

  .search-actions {
    margin-left: auto;
  }
}
</style>
