<template>
  <div class="form-body">
    <el-form ref="registerFormRef" :model="registerForm" :rules="registerRules" @submit.prevent="handleRegister">
      <el-form-item prop="email" class="input-group">
        <label class="input-label">邮箱</label>
        <el-input
          v-model="registerForm.email"
          placeholder="请输入邮箱地址"
          size="large"
          :prefix-icon="Message"
        />
      </el-form-item>
      <el-form-item prop="code" class="input-group">
        <label class="input-label">邮箱验证码</label>
        <div class="captcha-row">
          <el-input
            v-model="registerForm.code"
            placeholder="请输入验证码"
            size="large"
            :prefix-icon="Key"
          />
          <el-button
            size="large"
            class="code-btn"
            :disabled="emailCodeCountdown > 0"
            @click="handleSendEmailCode"
          >
            {{ emailCodeCountdown > 0 ? `${emailCodeCountdown}s` : '获取验证码' }}
          </el-button>
        </div>
      </el-form-item>
      <el-form-item prop="password" class="input-group">
        <label class="input-label">密码</label>
        <el-input
          v-model="registerForm.password"
          type="password"
          placeholder="6-20位，需包含字母和数字"
          size="large"
          show-password
          :prefix-icon="Lock"
        />
      </el-form-item>
      <el-form-item prop="confirmPassword" class="input-group">
        <label class="input-label">确认密码</label>
        <el-input
          v-model="registerForm.confirmPassword"
          type="password"
          placeholder="请再次输入密码"
          size="large"
          show-password
          :prefix-icon="Lock"
          @keyup.enter="handleRegister"
        />
      </el-form-item>
      <el-button
        type="primary"
        size="large"
        :loading="registerLoading"
        class="submit-btn"
        @click="handleRegister"
      >
        {{ registerLoading ? '注册中...' : '注册' }}
      </el-button>
    </el-form>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Lock, Key, Message } from '@element-plus/icons-vue'
import type { FormInstance, FormRules } from 'element-plus'
import { sendEmailCode, emailRegister } from '@/api/email-auth'
import { useUserStore } from '@/store/user'
import { registerDynamicRoutes } from '@/router/dynamicRouteHelper'

const emit = defineEmits<{
  (e: 'switch-login'): void
}>()

const router = useRouter()
const userStore = useUserStore()

const registerFormRef = ref<FormInstance>()
const registerLoading = ref(false)
const emailCodeCountdown = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

onUnmounted(() => {
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
})

const registerForm = reactive({
  email: '',
  code: '',
  codeKey: '',
  password: '',
  confirmPassword: ''
})

const validateConfirmPassword = (_rule: any, value: string, callback: any) => {
  if (value !== registerForm.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const registerRules: FormRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱格式', trigger: 'blur' }
  ],
  code: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度需6-20位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' }
  ]
}

const handleSendEmailCode = async () => {
  if (!registerForm.email) {
    ElMessage.warning('请先输入邮箱')
    return
  }
  try {
    const res = await sendEmailCode({ email: registerForm.email, type: 'register' })
    registerForm.codeKey = res.data.codeKey
    ElMessage.success('验证码已发送，请查收邮件')
    emailCodeCountdown.value = 60
    countdownTimer = setInterval(() => {
      emailCodeCountdown.value--
      if (emailCodeCountdown.value <= 0 && countdownTimer) {
        clearInterval(countdownTimer)
        countdownTimer = null
      }
    }, 1000)
  } catch {
    // 错误已由拦截器处理
  }
}

const handleRegister = async () => {
  await registerFormRef.value?.validate()
  registerLoading.value = true
  try {
    const res = await emailRegister({
      email: registerForm.email,
      code: registerForm.code,
      codeKey: registerForm.codeKey,
      password: registerForm.password
    })
    if (res.data.token) {
      userStore.setToken(res.data.token)
      userStore.setUserInfo(res.data.user)
      if (res.data.user?.menus) {
        userStore.setMenus(res.data.user.menus)
      }
      ElMessage.success('注册成功，已自动登录')
      const roles = res.data.user?.roles || []
      const isAdmin = roles.includes('admin')
      if (isAdmin) {
        await registerDynamicRoutes(userStore)
      }
      router.push(isAdmin ? '/admin/dashboard' : '/learn')
    } else {
      ElMessage.success('注册成功，请查收激活邮件并在24小时内完成激活')
      emit('switch-login')
    }
    registerForm.email = ''
    registerForm.code = ''
    registerForm.codeKey = ''
    registerForm.password = ''
    registerForm.confirmPassword = ''
  } catch {
    // 错误已由拦截器处理
  } finally {
    registerLoading.value = false
  }
}
</script>

<style scoped lang="scss">
.form-body {
  .input-group {
    margin-bottom: 20px;

    :deep(.el-form-item__content) {
      display: flex;
      flex-direction: column;
      align-items: stretch;
    }
  }

  .input-label {
    display: block;
    font-size: 13px;
    font-weight: 500;
    color: #4a4a4a;
    margin-bottom: 6px;
  }

  :deep(.el-input__wrapper) {
    border-radius: 10px;
    box-shadow: 0 0 0 1px #dcdfe6 inset;
    padding: 4px 12px;
    transition: all 0.3s;

    &:hover {
      box-shadow: 0 0 0 1px #c0c4cc inset;
    }

    &.is-focus {
      box-shadow: 0 0 0 1px #409eff inset;
    }
  }

  :deep(.el-input__prefix) {
    color: #bfbfbf;
  }
}

.captcha-row {
  display: flex;
  width: 100%;
  gap: 12px;

  .el-input {
    flex: 1;
  }

  .code-btn {
    width: 120px;
    flex-shrink: 0;
    border-radius: 10px;
  }
}

.submit-btn {
  width: 100%;
  height: 46px;
  border-radius: 10px;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 4px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border: none;
  transition: all 0.3s;

  &:hover {
    opacity: 0.9;
    transform: translateY(-1px);
    box-shadow: 0 6px 20px rgba(102, 126, 234, 0.4);
  }

  &:active {
    transform: translateY(0);
  }
}
</style>
