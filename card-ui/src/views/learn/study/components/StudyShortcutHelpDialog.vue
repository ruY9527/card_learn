<template>
  <el-dialog :model-value="modelValue" title="PC 键盘快捷键" width="420px" @update:model-value="emit('update:modelValue', $event)">
    <el-descriptions :column="1" border size="small">
      <el-descriptions-item label="Space / Enter">翻转卡片 / 揭晓挖空</el-descriptions-item>
      <el-descriptions-item label="1 / 2 / 3">标记 不熟 / 模糊 / 掌握</el-descriptions-item>
      <el-descriptions-item label="← / → 或 K / J">上一张 / 下一张卡片</el-descriptions-item>
      <el-descriptions-item label="F">收藏 / 取消收藏当前卡片</el-descriptions-item>
      <el-descriptions-item label="N">打开 / 关闭本卡个人笔记抽屉</el-descriptions-item>
      <el-descriptions-item label="Q">打开 / 关闭本卡关联真题与练题抽屉</el-descriptions-item>
      <el-descriptions-item label="A">打开 / 关闭 AI 伴学抽屉</el-descriptions-item>
      <el-descriptions-item label="?">打开 / 关闭本快捷键提示</el-descriptions-item>
    </el-descriptions>
  </el-dialog>
</template>

<script setup lang="ts">
defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void }>()
</script>
