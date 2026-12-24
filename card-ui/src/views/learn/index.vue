<template>
  <div class="learn-home">
    <!-- 顶部导航 -->
    <header class="learn-nav">
      <div class="nav-inner">
        <div class="nav-brand">
          <span class="brand-icon">📚</span>
          <span class="brand-text">Card Learn</span>
        </div>
        <div class="nav-user">
          <NotificationBell />
          <el-dropdown trigger="click" @command="handleUserCommand">
            <div class="user-dropdown-trigger">
              <span class="user-name">{{ userStore.userInfo?.nickname || '同学' }}</span>
              <el-avatar :size="36" :src="userStore.userInfo?.avatar" class="user-avatar">
                {{ (userStore.userInfo?.nickname || 'U')[0] }}
              </el-avatar>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <el-icon><User /></el-icon>个人信息
                </el-dropdown-item>
                <el-dropdown-item command="deleteAccount" divided>
                  <el-icon><WarningFilled /></el-icon><span style="color: #f56c6c;">注销账号</span>
                </el-dropdown-item>
                <el-dropdown-item command="logout">
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </header>

    <!-- 个人信息弹窗 -->
    <el-dialog v-model="showProfile" title="个人信息" width="420px" :close-on-click-modal="false">
      <div class="profile-dialog">
        <div class="profile-avatar-section">
          <el-avatar :size="72" :src="profileForm.avatar" class="profile-avatar">
            {{ (profileForm.nickname || 'U')[0] }}
          </el-avatar>
        </div>
        <el-form label-width="70px" class="profile-form">
          <el-form-item label="用户名">
            <el-input :model-value="userStore.userInfo?.username" disabled />
          </el-form-item>
          <el-form-item label="邮箱">
            <el-input :model-value="userStore.userInfo?.email || '未绑定'" disabled />
          </el-form-item>
          <el-form-item label="昵称">
            <el-input v-model="profileForm.nickname" placeholder="请输入昵称" maxlength="20" show-word-limit />
          </el-form-item>
          <el-form-item label="头像链接">
            <el-input v-model="profileForm.avatar" placeholder="输入图片URL（可选）" clearable />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="showProfile = false">取消</el-button>
        <el-button type="primary" :loading="profileSaving" @click="handleSaveProfile">保存</el-button>
      </template>
    </el-dialog>

    <!-- 欢迎区 + 冲刺倒计时 -->
    <section class="welcome-section">
      <div class="welcome-inner">
        <div class="welcome-text">
          <h1>Hi, {{ userStore.userInfo?.nickname || '同学' }} 👋</h1>
          <p>今天也要加油学习哦！</p>
        </div>
        <div v-if="sprintConfig?.enabled && !sprintConfig?.isExpired" class="sprint-card">
          <div class="sprint-label">{{ sprintConfig.examName }}</div>
          <div class="sprint-days">
            <span class="days-number">{{ sprintConfig.daysRemaining }}</span>
            <span class="days-unit">天</span>
          </div>
          <div class="sprint-date">倒计时</div>
        </div>
      </div>
    </section>

    <!-- 今日备考晨报行动卡（v3.3） -->
    <section v-if="briefing" class="briefing-section">
      <div class="briefing-card">
        <div class="briefing-head">
          <div class="briefing-title-wrap">
            <span class="briefing-badge">今日备考晨报</span>
            <span class="briefing-date">{{ briefing.date }}</span>
            <span v-if="briefing.hasActiveRoadmap" class="briefing-roadmap">
              {{ briefing.roadmapTitle || '活跃路线图' }} · 距考 {{ briefing.daysToExam }} 天
            </span>
          </div>
          <el-button type="primary" size="small" class="briefing-go" @click="$router.push('/learn/study')">
            一键开刷
          </el-button>
        </div>
        <div class="briefing-metrics">
          <div class="briefing-metric" @click="$router.push('/learn/study?status=review')">
            <span class="briefing-metric-value">{{ briefing.todayDueReviewCount }}</span>
            <span class="briefing-metric-label">今日到期复习</span>
          </div>
          <div class="briefing-metric" @click="$router.push('/learn/roadmap')">
            <span class="briefing-metric-value">{{ briefing.todayNewCardCount }}</span>
            <span class="briefing-metric-label">路线图待新学</span>
          </div>
          <div class="briefing-metric" @click="$router.push('/learn/sprint')">
            <span class="briefing-metric-value">{{ briefing.highRiskCards.length }}</span>
            <span class="briefing-metric-label">考前高危卡</span>
          </div>
          <div class="briefing-metric" @click="$router.push('/learn/wrong-book')">
            <span class="briefing-metric-value">{{ briefing.recentWrongCount }}</span>
            <span class="briefing-metric-label">近 7 天错题</span>
          </div>
          <div class="briefing-metric">
            <span class="briefing-metric-value">{{ briefing.currentStreak }}</span>
            <span class="briefing-metric-label">连续打卡(天)</span>
          </div>
        </div>
        <div class="briefing-advice">{{ briefing.advice }}</div>
        <div v-if="briefing.highRiskCards.length > 0" class="briefing-risk-row">
          <span class="briefing-risk-label">优先抢救：</span>
          <span
            v-for="riskCard in briefing.highRiskCards"
            :key="riskCard.cardId"
            class="briefing-risk-chip"
            @click="$router.push('/learn/study')"
          >{{ riskCard.frontContent }}</span>
        </div>
      </div>
    </section>

    <!-- 统计卡片 -->
    <section class="stats-section">
      <div class="stats-grid">
        <div class="stat-card clickable" @click="$router.push('/learn/study?status=learned')">
          <div class="stat-icon" style="background: linear-gradient(135deg, #667eea20, #667eea40); color: #667eea;">📖</div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.totalLearnRecords || 0 }}</div>
            <div class="stat-label">已学习</div>
          </div>
        </div>
        <div class="stat-card clickable" @click="$router.push('/learn/study?status=mastered')">
          <div class="stat-icon" style="background: linear-gradient(135deg, #67c23a20, #67c23a40); color: #67c23a;">✅</div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.masteredCount || 0 }}</div>
            <div class="stat-label">已掌握</div>
          </div>
        </div>
        <div class="stat-card clickable" @click="$router.push('/learn/study?status=review')">
          <div class="stat-icon" style="background: linear-gradient(135deg, #e6a23c20, #e6a23c40); color: #e6a23c;">🔄</div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.fuzzyCount || 0 }}</div>
            <div class="stat-label">待复习</div>
          </div>
        </div>
        <div class="stat-card clickable" @click="$router.push('/learn/heatmap')">
          <div class="stat-icon" style="background: linear-gradient(135deg, #f56c6c20, #f56c6c40); color: #f56c6c;">🔥</div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.learnDays || 0 }}</div>
            <div class="stat-label">学习天数</div>
          </div>
        </div>
      </div>
    </section>

    <!-- 快捷入口 -->
    <section class="shortcuts-section">
      <div class="shortcuts-grid">
        <div class="shortcut-card primary" @click="$router.push('/learn/study')">
          <div class="shortcut-icon">🎯</div>
          <div class="shortcut-info">
            <div class="shortcut-title">开始刷卡片</div>
            <div class="shortcut-desc">选择科目，开始高效学习</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/chapters')">
          <div class="shortcut-icon">🌳</div>
          <div class="shortcut-info">
            <div class="shortcut-title">按章节学习</div>
            <div class="shortcut-desc">沿教材目录推进，查看章节掌握率</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/wrong-book')">
          <div class="shortcut-icon">📕</div>
          <div class="shortcut-info">
            <div class="shortcut-title">错题本与卡组</div>
            <div class="shortcut-desc">错题清零、收藏与自建卡组</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/quiz')">
          <div class="shortcut-icon">⏱️</div>
          <div class="shortcut-info">
            <div class="shortcut-title">考前冲刺快测</div>
            <div class="shortcut-desc">限时组卷，生成薄弱诊断报告</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/roadmap')">
          <div class="shortcut-icon">🧭</div>
          <div class="shortcut-info">
            <div class="shortcut-title">自适应路线图</div>
            <div class="shortcut-desc">按考期拆解周里程碑与今日任务</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/exam')">
          <div class="shortcut-icon">📝</div>
          <div class="shortcut-info">
            <div class="shortcut-title">真题模考中心</div>
            <div class="shortcut-desc">限时答题、自动判分与错题回流</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/sprint')">
          <div class="shortcut-icon">⚠️</div>
          <div class="shortcut-info">
            <div class="shortcut-title">考前风险预测</div>
            <div class="shortcut-desc">定位高危遗忘考点并导出速查表</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/graph')">
          <div class="shortcut-icon">🕸️</div>
          <div class="shortcut-info">
            <div class="shortcut-title">知识关联图谱</div>
            <div class="shortcut-desc">前置依赖、易混对比与相似推荐</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/audio')">
          <div class="shortcut-icon">🎧</div>
          <div class="shortcut-info">
            <div class="shortcut-title">通勤语音听背</div>
            <div class="shortcut-desc">TTS 顺序朗读，碎片时间磨耳朵</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/plaza')">
          <div class="shortcut-icon">👥</div>
          <div class="shortcut-info">
            <div class="shortcut-title">卡组广场与自习室</div>
            <div class="shortcut-desc">订阅公开卡组、组队打卡周榜</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
        <div class="shortcut-card" @click="$router.push('/learn/focus')">
          <div class="shortcut-icon">⏱️</div>
          <div class="shortcut-info">
            <div class="shortcut-title">专注番茄钟</div>
            <div class="shortcut-desc">沉浸计时自习，有效时长奖励经验</div>
          </div>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </div>
      </div>
    </section>

    <!-- 今日推荐 -->
    <section v-if="recommendCards.length > 0" class="recommend-section">
      <div class="section-header">
        <h2>今日推荐</h2>
        <p>每个科目随机推荐一张卡片</p>
      </div>
      <div class="recommend-grid">
        <div
          v-for="card in recommendCards"
          :key="card.cardId"
          class="recommend-card"
          @click="$router.push(`/learn/study/${card.subjectId}`)"
        >
          <div class="recommend-top-row">
            <div class="recommend-subject">{{ card.subjectName }}</div>
            <div v-if="card.status != null" class="recommend-status" :class="`status-${card.status}`">
              {{ card.status === 2 ? '✓ 掌握' : card.status === 1 ? '~ 模糊' : '✗ 未学' }}
            </div>
          </div>
          <div class="recommend-content">{{ card.frontContent }}</div>
          <div class="recommend-footer">
            <span class="difficulty" :class="`level-${card.difficultyLevel}`">
              {{ ['', '简单', '中等', '困难'][card.difficultyLevel] || '未知' }}
            </span>
            <span class="go-study">去学习 →</span>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, User, SwitchButton, WarningFilled } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'
import { getLearnStats, getSprintConfigData, getRecommendCards, deleteAccount } from '@/api/learn'
import { getTodayBriefing } from '@/api/briefing'
import type { DailyBriefingVO } from '@/api/briefing'
import { updateProfile } from '@/api/auth'
import { ElMessageBox, ElMessage } from 'element-plus'
import NotificationBell from '@/components/NotificationBell.vue'

const router = useRouter()
const userStore = useUserStore()

const stats = ref<any>({})
const sprintConfig = ref<any>(null)
const recommendCards = ref<any[]>([])
const briefing = ref<DailyBriefingVO | null>(null)

const showProfile = ref(false)
const profileSaving = ref(false)
const profileForm = reactive({ nickname: '', avatar: '' })

const handleUserCommand = (command: string) => {
  if (command === 'profile') {
    profileForm.nickname = userStore.userInfo?.nickname || ''
    profileForm.avatar = userStore.userInfo?.avatar || ''
    showProfile.value = true
  } else if (command === 'logout') {
    handleLogout()
  } else if (command === 'deleteAccount') {
    handleDeleteAccount()
  }
}

const handleSaveProfile = async () => {
  if (!profileForm.nickname.trim()) {
    ElMessage.warning('昵称不能为空')
    return
  }
  profileSaving.value = true
  try {
    await updateProfile({ nickname: profileForm.nickname, avatar: profileForm.avatar })
    const info = { ...userStore.userInfo, nickname: profileForm.nickname, avatar: profileForm.avatar }
    userStore.setUserInfo(info)
    ElMessage.success('保存成功')
    showProfile.value = false
  } catch {
    // 错误已由拦截器处理
  } finally {
    profileSaving.value = false
  }
}

const handleLogout = () => {
  userStore.logout()
  router.push('/login')
}

const handleDeleteAccount = async () => {
  try {
    const { value } = await ElMessageBox.prompt('请输入密码以确认注销账号', '注销账号', {
      confirmButtonText: '确认注销',
      cancelButtonText: '取消',
      inputType: 'password',
      inputPlaceholder: '请输入登录密码',
      type: 'warning'
    })
    if (!value) return
    await deleteAccount(value)
    ElMessage.success('账号注销成功')
    userStore.logout()
    router.push('/login')
  } catch (e: any) {
    if (e !== 'cancel' && e?.message) {
      ElMessage.error(e.message)
    }
  }
}

onMounted(async () => {
  try {
    const [statsRes, sprintRes, recommendRes, briefingRes] = await Promise.allSettled([
      getLearnStats(userStore.userInfo?.userId),
      getSprintConfigData(),
      getRecommendCards(),
      getTodayBriefing()
    ])
    if (statsRes.status === 'fulfilled') stats.value = statsRes.value.data
    if (sprintRes.status === 'fulfilled') sprintConfig.value = sprintRes.value.data
    if (recommendRes.status === 'fulfilled') recommendCards.value = recommendRes.value.data
    if (briefingRes.status === 'fulfilled') briefing.value = briefingRes.value.data
  } catch {
    // 静默处理
  }
})
</script>

<style scoped lang="scss">
.learn-home {
  min-height: 100vh;
  background: #f5f7fb;
  padding-bottom: 80px;
}

// ========== 顶部导航 ==========
.learn-nav {
  background: #fff;
  border-bottom: 1px solid #f0f0f0;
  position: sticky;
  top: 0;
  z-index: 50;
}

.nav-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 32px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.nav-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 20px;
  font-weight: 700;
  color: #1a1a2e;

  .brand-icon {
    font-size: 24px;
  }
}

.nav-user {
  display: flex;
  align-items: center;
  gap: 10px;

  .user-dropdown-trigger {
    display: flex;
    align-items: center;
    gap: 10px;
    cursor: pointer;
    padding: 4px 8px;
    border-radius: 8px;
    transition: background 0.2s;

    &:hover {
      background: #f5f7fb;
    }
  }

  .user-name {
    font-size: 14px;
    color: #555;
    font-weight: 500;
  }

  .user-avatar {
    background: linear-gradient(135deg, #667eea, #764ba2);
    color: #fff;
    font-weight: 600;
  }
}

// ========== 个人信息弹窗 ==========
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

// ========== 欢迎区 ==========
.welcome-section {
  max-width: 1200px;
  margin: 0 auto;
  padding: 32px 32px 0;
}

.welcome-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: linear-gradient(135deg, #667eea, #764ba2);
  border-radius: 20px;
  padding: 36px 40px;
  color: #fff;
}

.welcome-text {
  h1 {
    font-size: 28px;
    font-weight: 700;
    margin: 0 0 8px;
  }

  p {
    font-size: 15px;
    opacity: 0.85;
    margin: 0;
  }
}

.sprint-card {
  background: rgba(255, 255, 255, 0.15);
  backdrop-filter: blur(10px);
  border-radius: 16px;
  padding: 20px 32px;
  text-align: center;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.sprint-label {
  font-size: 13px;
  opacity: 0.85;
  margin-bottom: 8px;
}

.sprint-days {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 4px;

  .days-number {
    font-size: 48px;
    font-weight: 800;
    line-height: 1;
  }

  .days-unit {
    font-size: 16px;
    opacity: 0.85;
  }
}

.sprint-date {
  font-size: 12px;
  opacity: 0.7;
  margin-top: 4px;
}

// ========== 今日备考晨报行动卡（v3.3） ==========
.briefing-section {
  max-width: 1200px;
  margin: 0 auto;
  padding: 24px 32px 0;
}

.briefing-card {
  background: #fff;
  border-radius: 20px;
  padding: 24px 28px;
  border: 1px solid #e8ebf5;
  box-shadow: 0 6px 24px rgba(26, 29, 38, 0.04);
}

.briefing-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
  flex-wrap: wrap;
}

.briefing-title-wrap {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.briefing-badge {
  font-size: 14px;
  font-weight: 700;
  color: #4F63F0;
  background: #4F63F015;
  padding: 4px 12px;
  border-radius: 10px;
}

.briefing-date, .briefing-roadmap {
  font-size: 12px;
  color: #909399;
}

.briefing-metrics {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px;
}

.briefing-metric {
  background: #f8f9fd;
  border-radius: 12px;
  padding: 14px 12px;
  text-align: center;
  cursor: pointer;
  transition: background 0.2s;

  &:hover { background: #eef1fc; }
}

.briefing-metric-value {
  display: block;
  font-size: 24px;
  font-weight: 800;
  color: #1a1a2e;
  line-height: 1.2;
}

.briefing-metric-label {
  display: block;
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

.briefing-advice {
  margin-top: 16px;
  padding: 10px 14px;
  border-radius: 10px;
  background: #4F63F00d;
  color: #3d4b8c;
  font-size: 13px;
  line-height: 1.6;
}

.briefing-risk-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 12px;
}

.briefing-risk-label {
  font-size: 12px;
  color: #909399;
  flex-shrink: 0;
}

.briefing-risk-chip {
  font-size: 12px;
  color: #c45656;
  background: #fef0f0;
  border-radius: 8px;
  padding: 4px 10px;
  max-width: 260px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
}

// ========== 统计卡片 ==========
.stats-section {
  max-width: 1200px;
  margin: 0 auto;
  padding: 24px 32px;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
}

.stat-card {
  background: #fff;
  border-radius: 16px;
  padding: 24px;
  display: flex;
  align-items: center;
  gap: 16px;
  border: 1px solid #f0f0f0;
  transition: all 0.3s;

  &:hover {
    box-shadow: 0 8px 30px rgba(0, 0, 0, 0.06);
  }

  &.clickable {
    cursor: pointer;

    &:hover {
      transform: translateY(-2px);
      border-color: #667eea40;
    }
  }
}

.stat-icon {
  width: 48px;
  height: 48px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  flex-shrink: 0;
}

.stat-value {
  font-size: 28px;
  font-weight: 800;
  color: #1a1a2e;
}

.stat-label {
  font-size: 13px;
  color: #999;
  margin-top: 2px;
}

// ========== 快捷入口 ==========
.shortcuts-section {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 32px;
}

.shortcuts-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
}

.shortcut-card {
  background: #fff;
  border-radius: 16px;
  padding: 28px;
  display: flex;
  align-items: center;
  gap: 20px;
  border: 1px solid #f0f0f0;
  cursor: pointer;
  transition: all 0.3s;

  &.primary {
    background: linear-gradient(135deg, #667eea10, #764ba210);
    border-color: #667eea30;

    &:hover {
      transform: translateY(-4px);
      box-shadow: 0 12px 40px rgba(102, 126, 234, 0.15);
      border-color: #667eea60;
    }
  }

  &.disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

.shortcut-icon {
  font-size: 36px;
  width: 56px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f8f9fd;
  border-radius: 16px;
  flex-shrink: 0;
}

.shortcut-info {
  flex: 1;
}

.shortcut-title {
  font-size: 17px;
  font-weight: 600;
  color: #1a1a2e;
  margin-bottom: 4px;
}

.shortcut-desc {
  font-size: 13px;
  color: #999;
}

.shortcut-arrow {
  color: #667eea;
  font-size: 20px;
}

.coming-soon {
  font-size: 12px;
  color: #bbb;
  background: #f5f5f5;
  padding: 4px 12px;
  border-radius: 10px;
}

// ========== 今日推荐 ==========
.recommend-section {
  max-width: 1200px;
  margin: 0 auto;
  padding: 40px 32px 0;
}

.section-header {
  margin-bottom: 24px;

  h2 {
    font-size: 22px;
    font-weight: 700;
    color: #1a1a2e;
    margin: 0 0 4px;
  }

  p {
    font-size: 14px;
    color: #999;
    margin: 0;
  }
}

.recommend-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
}

.recommend-card {
  background: #fff;
  border-radius: 16px;
  padding: 24px;
  border: 1px solid #f0f0f0;
  cursor: pointer;
  transition: all 0.3s;

  &:hover {
    transform: translateY(-4px);
    box-shadow: 0 12px 40px rgba(0, 0, 0, 0.06);
  }
}

.recommend-top-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.recommend-subject {
  font-size: 12px;
  font-weight: 600;
  color: #667eea;
  background: linear-gradient(135deg, #667eea15, #764ba215);
  padding: 4px 12px;
  border-radius: 10px;
  display: inline-block;
}

.recommend-status {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 10px;

  &.status-0 {
    color: #9e9e9e;
    background: #9e9e9e15;
  }

  &.status-1 {
    color: #e6a23c;
    background: #e6a23c15;
  }

  &.status-2 {
    color: #67c23a;
    background: #67c23a15;
  }
}

.recommend-content {
  font-size: 15px;
  color: #333;
  line-height: 1.6;
  margin-bottom: 16px;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.recommend-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.difficulty {
  font-size: 12px;
  padding: 2px 10px;
  border-radius: 8px;

  &.level-1 {
    background: #67c23a15;
    color: #67c23a;
  }

  &.level-2 {
    background: #e6a23c15;
    color: #e6a23c;
  }

  &.level-3 {
    background: #f56c6c15;
    color: #f56c6c;
  }
}

.go-study {
  font-size: 13px;
  color: #667eea;
  font-weight: 500;
}

// ========== 响应式 ==========
@media (max-width: 768px) {
  .welcome-inner {
    flex-direction: column;
    text-align: center;
    gap: 20px;
    padding: 28px 24px;
  }

  .briefing-metrics {
    grid-template-columns: repeat(2, 1fr);
  }

  .stats-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .shortcuts-grid {
    grid-template-columns: 1fr;
  }

  .recommend-grid {
    grid-template-columns: 1fr;
  }
}
</style>
