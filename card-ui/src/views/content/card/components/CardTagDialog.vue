<template>
  <el-dialog
    :model-value="visible"
    title="配置标签"
    width="500px"
    @update:model-value="emit('update:visible', $event)"
  >
    <el-form label-width="80px">
      <el-form-item label="当前卡片">
        <el-text>{{ currentCard?.frontContent }}</el-text>
      </el-form-item>
      <el-form-item label="选择标签">
        <el-select
          :model-value="selectedTagIds"
          multiple
          placeholder="请选择标签"
          style="width: 100%"
          popper-class="tag-select-popper"
          @update:model-value="emit('update:selectedTagIds', $event)"
        >
          <el-option
            v-for="item in allTagList"
            :key="item.tagId"
            :label="item.tagName"
            :value="item.tagId"
          />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="loading" @click="emit('save')">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import type { Card, Tag } from '@/api/types'

defineProps<{
  visible: boolean
  loading: boolean
  currentCard: Card | null
  selectedTagIds: number[]
  allTagList: Tag[]
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'update:selectedTagIds', value: number[]): void
  (e: 'save'): void
}>()
</script>
