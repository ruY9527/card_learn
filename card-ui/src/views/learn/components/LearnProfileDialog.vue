<template>
  <el-dialog
    :model-value="visible"
    title="个人信息"
    width="420px"
    :close-on-click-modal="false"
    @update:model-value="emit('update:visible', $event)"
  >
    <div class="profile-dialog">
      <div class="profile-avatar-section">
        <el-avatar :size="72" :src="form.avatar" class="profile-avatar">
          {{ (form.nickname || 'U')[0] }}
        </el-avatar>
      </div>
      <el-form label-width="70px" class="profile-form">
        <el-form-item label="用户名">
          <el-input :model-value="username" disabled />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input :model-value="email || '未绑定'" disabled />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="form.nickname" placeholder="请输入昵称" maxlength="20" show-word-limit />
        </el-form-item>
        <el-form-item label="头像链接">
          <el-input v-model="form.avatar" placeholder="输入图片URL（可选）" clearable />
        </el-form-item>
      </el-form>
    </div>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="emit('save')">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
defineProps<{
  visible: boolean
  saving: boolean
  username?: string
  email?: string
  form: { nickname: string; avatar: string }
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'save'): void
}>()
</script>

<style scoped lang="scss">
.profile-dialog {
  .profile-avatar-section {
    display: flex;
    justify-content: center;
    margin-bottom: 24px;

    .profile-avatar {
      background: linear-gradient(135deg, #667eea, #764ba2);
      color: #fff;
      font-weight: 600;
      font-size: 28px;
    }
  }

  .profile-form {
    :deep(.el-form-item) {
      margin-bottom: 18px;
    }
  }
}
</style>
