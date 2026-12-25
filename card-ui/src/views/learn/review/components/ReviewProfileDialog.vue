<template>
  <el-dialog
    :model-value="visible"
    title="复习上限与提醒偏好"
    width="460px"
    @update:model-value="emit('update:visible', $event)"
  >
    <el-form :model="profile" label-width="110px">
      <el-form-item label="每日复习上限">
        <el-input-number v-model="profile.dailyReviewCap" :min="10" :max="200" :step="5" />
      </el-form-item>
      <el-form-item label="开启复习提醒">
        <el-switch v-model="profile.reminderEnabled" :active-value="1" :inactive-value="0" />
      </el-form-item>
      <el-form-item label="偏好提醒时段">
        <el-input-number v-model="profile.reminderHour" :min="0" :max="23" /> <span style="margin-left: 6px">点</span>
      </el-form-item>
      <el-form-item label="邮件复习摘要">
        <el-switch v-model="profile.emailReminderEnabled" :active-value="1" :inactive-value="0" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" @click="emit('save')">保存设置</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
export interface ReviewProfileForm {
  dailyReviewCap: number
  reminderEnabled: number
  reminderHour: number
  emailReminderEnabled: number
  pushReminderEnabled: number
}

defineProps<{
  visible: boolean
  profile: ReviewProfileForm
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'save'): void
}>()
</script>
