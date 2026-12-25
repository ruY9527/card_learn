<template>
  <el-dialog :model-value="modelValue" title="复习设置" width="480px" :close-on-click-modal="false"
             @update:model-value="emit('update:modelValue', $event)">
    <el-form label-width="112px" class="profile-form">
      <el-form-item label="每日复习上限">
        <el-input-number v-model="profileForm.dailyReviewCap" :min="10" :max="200" :step="5" />
        <span class="form-hint">超出上限的卡片可一键顺延分散</span>
      </el-form-item>
      <el-form-item label="复习提醒">
        <el-switch v-model="profileForm.reminderEnabled" :active-value="1" :inactive-value="0" />
      </el-form-item>
      <el-form-item label="提醒时间">
        <el-select v-model="profileForm.reminderHour" style="width: 130px">
          <el-option v-for="h in hourOptions" :key="h" :label="`${h}:00`" :value="h" />
        </el-select>
      </el-form-item>
      <el-form-item label="免打扰时段">
        <el-select v-model="profileForm.quietHourStart" style="width: 118px">
          <el-option v-for="h in hourOptions" :key="`qs-${h}`" :label="`${h}:00`" :value="h" />
        </el-select>
        <span class="quiet-sep">至</span>
        <el-select v-model="profileForm.quietHourEnd" style="width: 118px">
          <el-option v-for="h in hourOptions" :key="`qe-${h}`" :label="`${h}:00`" :value="h" />
        </el-select>
      </el-form-item>
      <el-form-item label="邮件提醒">
        <el-switch v-model="profileForm.emailReminderEnabled" :active-value="1" :inactive-value="0" />
        <span class="form-hint form-hint-block">开启后将发送 HTML 复习摘要邮件</span>
      </el-form-item>
      <el-form-item label="站内/推送提醒">
        <el-switch v-model="profileForm.pushReminderEnabled" :active-value="1" :inactive-value="0" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :loading="profileSaving" @click="saveProfile">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getSmartReviewProfile, updateSmartReviewProfile } from '@/api/learn'
import type { LearningProfileVO } from '@/api/learn'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'saved'): void
}>()

const profileSaving = ref(false)
const hourOptions = Array.from({ length: 24 }, (_, i) => i)
const profileForm = ref<LearningProfileVO>({
  dailyReviewCap: 30, reminderEnabled: 1, reminderHour: 20,
  quietHourStart: 23, quietHourEnd: 7, emailReminderEnabled: 0, pushReminderEnabled: 1
})

watch(() => props.modelValue, async (visible) => {
  if (!visible) return
  try {
    const res = await getSmartReviewProfile()
    if (res.data) profileForm.value = { ...profileForm.value, ...res.data }
  } catch { /* 保留默认值 */ }
})

const saveProfile = async () => {
  if (profileSaving.value) return
  profileSaving.value = true
  try {
    const res = await updateSmartReviewProfile(profileForm.value)
    if (res.data) profileForm.value = { ...profileForm.value, ...res.data }
    ElMessage.success('复习设置已保存')
    emit('update:modelValue', false)
    emit('saved')
  } finally { profileSaving.value = false }
}
</script>

<style scoped lang="scss">
.profile-form {
  .form-hint { margin-left: 10px; font-size: 12px; color: #909399; }
  .form-hint-block { display: block; margin-left: 10px; line-height: 1.5; }
  .quiet-sep { margin: 0 8px; font-size: 12px; color: #909399; }
}
</style>
