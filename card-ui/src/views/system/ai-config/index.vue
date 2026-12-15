<template>
  <div class="ai-config-container">
    <el-card shadow="never" class="config-card" v-loading="loading">
      <template #header>
        <div class="card-header">
          <span>AI 配置</span>
          <el-tag :type="config.enabled ? 'success' : 'info'" size="small">
            {{ config.enabled ? '已启用' : '未启用' }}
          </el-tag>
        </div>
      </template>

      <el-form label-width="150px">
        <el-form-item label="AI 功能总开关">
          <div class="switch-row">
            <el-switch v-model="config.enabled" />
            <span class="switch-label" :class="{ active: config.enabled }">
              {{ config.enabled ? '已开启，学习端可使用 AI 伴学' : '已关闭，学习端将隐藏 AI 入口' }}
            </span>
          </div>
        </el-form-item>

        <el-form-item label="Base URL">
          <el-input v-model="config.baseUrl" placeholder="https://api.openai.com/v1" />
          <div class="form-tip">兼容 OpenAI 协议的服务地址（支持 DeepSeek / Qwen / OpenAI 等）</div>
        </el-form-item>

        <el-form-item label="API Key">
          <el-input
            v-model="form.apiKey"
            type="password"
            show-password
            autocomplete="new-password"
            :placeholder="config.apiKeyConfigured ? `已配置：${config.apiKey}（留空不覆盖）` : '请输入 API Key'"
          />
          <div class="form-tip">密钥仅保存在服务端，接口返回与日志中均为脱敏形式；留空表示保留原 Key</div>
        </el-form-item>

        <el-form-item label="默认模型">
          <el-input v-model="config.model" placeholder="gpt-4o-mini" />
        </el-form-item>

        <el-form-item label="请求超时（秒）">
          <el-input-number v-model="config.timeoutSeconds" :min="5" :max="300" :step="5" />
        </el-form-item>

        <el-form-item label="最大输出 Token">
          <el-input-number v-model="config.maxTokens" :min="128" :max="32768" :step="128" />
        </el-form-item>

        <el-form-item label="每日用户配额">
          <el-input-number v-model="config.dailyUserQuota" :min="0" :max="1000" :step="5" />
          <div class="form-tip">每位普通用户每日 AI 伴学调用上限，0 表示不限制</div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
          <el-button :loading="testing" @click="handleTest">测试连接</el-button>
        </el-form-item>
      </el-form>

      <el-alert
        v-if="testResult"
        :type="testResult.success ? 'success' : 'error'"
        :closable="false"
        class="test-result"
      >
        <template #title>
          {{ testResult.success ? '连接成功' : '连接失败' }}
          <span class="latency">耗时 {{ testResult.latencyMs }} ms</span>
          <span v-if="testResult.model" class="latency">模型：{{ testResult.model }}</span>
        </template>
        <div class="reply">{{ testResult.success ? testResult.reply : testResult.message }}</div>
      </el-alert>
    </el-card>

    <el-card shadow="never" class="usage-card" v-loading="statsLoading">
      <template #header>
        <div class="card-header">
          <span>Token 消耗概览</span>
          <el-button link type="primary" @click="fetchStats">刷新</el-button>
        </div>
      </template>

      <el-row :gutter="16">
        <el-col :span="6">
          <div class="stat-box">
            <div class="stat-label">今日消耗 Token</div>
            <div class="stat-value">{{ stats.todayTokens }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="stat-box">
            <div class="stat-label">今日调用次数</div>
            <div class="stat-value">{{ stats.todayRequests }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="stat-box">
            <div class="stat-label">今日缓存命中</div>
            <div class="stat-value">{{ stats.todayCacheHits }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="stat-box">
            <div class="stat-label">近 7 日消耗 Token</div>
            <div class="stat-value">{{ stats.last7DayTokens }}</div>
          </div>
        </el-col>
      </el-row>

      <el-table :data="stats.daily" border stripe style="margin-top: 16px" empty-text="暂无调用记录">
        <el-table-column prop="date" label="日期" width="140" />
        <el-table-column prop="requestCount" label="调用次数" />
        <el-table-column prop="cacheHits" label="缓存命中" />
        <el-table-column prop="promptTokens" label="输入 Token" />
        <el-table-column prop="completionTokens" label="输出 Token" />
        <el-table-column prop="totalTokens" label="总 Token" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getAiConfig, updateAiConfig, testAiConnection, getAiUsageStats } from '@/api/ai'
import type { AiConfigTestVO, AiConfigVO, AiUsageStatsVO } from '@/api/ai'

const loading = ref(false)
const saving = ref(false)
const testing = ref(false)
const statsLoading = ref(false)
const testResult = ref<AiConfigTestVO | null>(null)

const config = reactive<AiConfigVO>({
  enabled: false,
  baseUrl: '',
  apiKey: '',
  apiKeyConfigured: false,
  model: '',
  timeoutSeconds: 60,
  maxTokens: 2048,
  dailyUserQuota: 20
})

const form = reactive({
  apiKey: ''
})

const stats = reactive<AiUsageStatsVO>({
  todayTokens: 0,
  todayRequests: 0,
  todayCacheHits: 0,
  last7DayTokens: 0,
  last7DayRequests: 0,
  last7DayCacheHits: 0,
  today: { requestCount: 0, cacheHits: 0, promptTokens: 0, completionTokens: 0, totalTokens: 0 },
  last7Days: { requestCount: 0, cacheHits: 0, promptTokens: 0, completionTokens: 0, totalTokens: 0 },
  daily: []
})

const applyConfig = (data: AiConfigVO) => {
  config.enabled = data.enabled
  config.baseUrl = data.baseUrl
  config.apiKey = data.apiKey
  config.apiKeyConfigured = data.apiKeyConfigured
  config.model = data.model
  config.timeoutSeconds = data.timeoutSeconds
  config.maxTokens = data.maxTokens
  config.dailyUserQuota = data.dailyUserQuota
}

const fetchConfig = async () => {
  loading.value = true
  try {
    const res = await getAiConfig()
    applyConfig(res.data)
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}

const fetchStats = async () => {
  statsLoading.value = true
  try {
    const res = await getAiUsageStats()
    Object.assign(stats, res.data)
    if (!Array.isArray(stats.daily)) {
      stats.daily = []
    }
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    statsLoading.value = false
  }
}

const handleSave = async () => {
  saving.value = true
  try {
    const res = await updateAiConfig({
      enabled: config.enabled,
      baseUrl: config.baseUrl,
      apiKey: form.apiKey ? form.apiKey : undefined,
      model: config.model,
      timeoutSeconds: config.timeoutSeconds,
      maxTokens: config.maxTokens,
      dailyUserQuota: config.dailyUserQuota
    })
    applyConfig(res.data)
    form.apiKey = ''
    ElMessage.success('AI 配置保存成功')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    saving.value = false
  }
}

const handleTest = async () => {
  testing.value = true
  testResult.value = null
  try {
    const res = await testAiConnection()
    testResult.value = res.data
  } catch {
    testResult.value = {
      success: false,
      latencyMs: 0,
      model: config.model,
      reply: '',
      message: '连通性测试请求失败'
    }
  } finally {
    testing.value = false
  }
}

onMounted(() => {
  fetchConfig()
  fetchStats()
})
</script>

<style scoped lang="scss">
.ai-config-container {
  padding: 20px;

  .config-card {
    margin-bottom: 20px;
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .switch-row {
    display: flex;
    align-items: center;
    gap: 12px;

    .switch-label {
      font-size: 14px;
      color: #909399;

      &.active {
        color: #409eff;
      }
    }
  }

  .form-tip {
    font-size: 12px;
    color: #909399;
    line-height: 1.5;
    margin-top: 2px;
  }

  .test-result {
    margin-top: 8px;

    .latency {
      margin-left: 12px;
      font-weight: normal;
      font-size: 12px;
    }

    .reply {
      white-space: pre-wrap;
      word-break: break-all;
      line-height: 1.6;
    }
  }

  .stat-box {
    padding: 16px;
    border-radius: 8px;
    background: #f5f7fa;
    text-align: center;

    .stat-label {
      font-size: 13px;
      color: #909399;
    }

    .stat-value {
      margin-top: 8px;
      font-size: 24px;
      font-weight: 600;
      color: #303133;
    }
  }
}
</style>
