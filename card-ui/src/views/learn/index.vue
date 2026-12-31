<template>
  <div class="learn-home">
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

    <LearnProfileDialog
      v-model:visible="showProfile"
      :saving="profileSaving"
      :username="userStore.userInfo?.username"
      :email="userStore.userInfo?.email"
      :form="profileForm"
      @save="handleSaveProfile"
    />

    <section class="welcome-section">
      <div class="welcome-inner">
        <div class="welcome-text">
          <h1>Hi, {{ userStore.userInfo?.nickname || '同学' }} 👋</h1>
          <p>{{ welcomeSubtitle }}</p>
        </div>
        <div v-if="sprintConfig?.enabled && !sprintConfig?.isExpired" class="sprint-card">
          <div class="sprint-label">{{ sprintConfig.examName }}</div>
          <div class="sprint-days">
            <span class="days-number">{{ sprintConfig.daysRemaining }}</span>
            <span class="days-unit">天</span>
          </div>
          <div class="sprint-date">倒计时</div>
        </div>
        <div v-else class="welcome-actions">
          <button type="button" class="hero-cta-btn" @click="router.push('/learn/study')">
            开始今日复习 →
          </button>
        </div>
      </div>
    </section>

    <div class="stage-bar-wrap">
      <StageSwitcherBar
        :model-value="activeStage"
        :majors="stageMajors"
        @update:model-value="handleStageChange"
      />
      <StudySessionResumeBar
        :session="lastSession"
        @resume="handleResumeStudy"
        @dismiss="handleDismissResume"
      />
    </div>
    <DailyBriefingCard :briefing="briefing" />
    <TodayGoalProgressCard
      :briefing="briefing"
      :today-focus-minutes="todayFocusMinutes"
      :question-summary="todayQuestionSummary"
    />
    <HomeDeckProgressStrip :decks="myDecks" />
    <LearnStatsSection :stats="stats" />
    <LearnShortcutsGrid />
    <LearnRecommendSection :cards="recommendCards" />
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { User, SwitchButton, WarningFilled } from '@element-plus/icons-vue'
import { ElMessageBox, ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { getLearnStats, getSprintConfigData, getRecommendCards, getMajorList, deleteAccount } from '@/api/learn'
import { getStageHeroSubtitle } from '@/utils/learningStage'
import {
  readStoredStageCode,
  saveStoredStageCode,
  readLastStudySession,
  clearLastStudySession
} from '@/utils/stageWorkspace'
import type { LastStudySession } from '@/utils/stageWorkspace'
import StageSwitcherBar from './components/StageSwitcherBar.vue'
import StudySessionResumeBar from './components/StudySessionResumeBar.vue'
import { getTodayBriefing } from '@/api/briefing'
import type { DailyBriefingVO } from '@/api/briefing'
import { getDeckList } from '@/api/deepStudy'
import type { UserDeckVO } from '@/api/deepStudy'
import { getLearnerTodayQuestionSummary } from '@/api/questionBank'
import type { QuestionTodaySummaryVO } from '@/api/questionBank'
import request from '@/api/request'
import { updateProfile } from '@/api/auth'
import NotificationBell from '@/components/NotificationBell.vue'
import DailyBriefingCard from './components/DailyBriefingCard.vue'
import TodayGoalProgressCard from './components/TodayGoalProgressCard.vue'
import HomeDeckProgressStrip from './components/HomeDeckProgressStrip.vue'
import LearnShortcutsGrid from './components/LearnShortcutsGrid.vue'
import LearnStatsSection from './components/LearnStatsSection.vue'
import LearnRecommendSection from './components/LearnRecommendSection.vue'
import LearnProfileDialog from './components/LearnProfileDialog.vue'

const router = useRouter()
const userStore = useUserStore()

const stats = ref<any>({})
const sprintConfig = ref<any>(null)
const recommendCards = ref<any[]>([])
const briefing = ref<DailyBriefingVO | null>(null)
const todayFocusMinutes = ref(0)
const todayQuestionSummary = ref<QuestionTodaySummaryVO | null>(null)
const myDecks = ref<UserDeckVO[]>([])
const activeStage = ref<string>(readStoredStageCode())
const stageMajors = ref<Array<{ majorId: number; majorName: string }>>([])
const lastSession = ref<LastStudySession | null>(readLastStudySession())

const welcomeSubtitle = computed(() => getStageHeroSubtitle(activeStage.value))

const loadStageMajors = async (code: string) => {
  try {
    const res = await getMajorList(code || undefined)
    stageMajors.value = (res.data || []) as Array<{ majorId: number; majorName: string }>
  } catch {
    stageMajors.value = []
  }
}

const handleStageChange = (code: string) => {
  activeStage.value = code
  saveStoredStageCode(code)
  loadStageMajors(code)
}

const handleResumeStudy = (route: string) => {
  router.push(route)
}

const handleDismissResume = () => {
  clearLastStudySession()
  lastSession.value = null
}

const showProfile = ref(false)
const profileSaving = ref(false)
const profileForm = reactive({ nickname: '', avatar: '' })

const handleUserCommand = (command: string) => {
  if (command === 'profile') {
    profileForm.nickname = userStore.userInfo?.nickname || ''
    profileForm.avatar = userStore.userInfo?.avatar || ''
    showProfile.value = true
  } else if (command === 'logout') {
    userStore.logout()
    router.push('/login')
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
    userStore.setUserInfo({ ...userStore.userInfo, nickname: profileForm.nickname, avatar: profileForm.avatar })
    ElMessage.success('保存成功')
    showProfile.value = false
  } catch {
    // 错误已由拦截器处理
  } finally {
    profileSaving.value = false
  }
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
  loadStageMajors(activeStage.value)
  try {
    const [statsRes, sprintRes, recommendRes, briefingRes, focusRes, deckRes, qSumRes] = await Promise.allSettled([
      getLearnStats(userStore.userInfo?.userId),
      getSprintConfigData(),
      getRecommendCards(),
      getTodayBriefing(),
      request.get<any, { data: { todayMinutes?: number } }>('/learning/focus/summary'),
      getDeckList(),
      getLearnerTodayQuestionSummary()
    ])
    if (statsRes.status === 'fulfilled') stats.value = statsRes.value.data
    if (sprintRes.status === 'fulfilled') sprintConfig.value = sprintRes.value.data
    if (recommendRes.status === 'fulfilled') recommendCards.value = recommendRes.value.data
    if (briefingRes.status === 'fulfilled') briefing.value = briefingRes.value.data
    if (focusRes.status === 'fulfilled') todayFocusMinutes.value = focusRes.value.data?.todayMinutes || 0
    if (deckRes.status === 'fulfilled') myDecks.value = deckRes.value.data || []
    if (qSumRes.status === 'fulfilled') todayQuestionSummary.value = qSumRes.value.data || null
  } catch {
    // 静默处理
  }
})
</script>

<style scoped lang="scss">
.learn-home { min-height: 100vh; background: #f5f7fb; padding-bottom: 80px; }
.learn-nav { background: #fff; border-bottom: 1px solid #f0f0f0; position: sticky; top: 0; z-index: 50; }
.nav-inner { max-width: min(1680px, 94vw); margin: 0 auto; padding: 0 32px; height: 64px; display: flex; align-items: center; justify-content: space-between; }

.nav-brand {
  display: flex; align-items: center; gap: 10px; font-size: 20px; font-weight: 700; color: #1a1a2e;
  .brand-icon { font-size: 24px; }
}

.nav-user {
  display: flex; align-items: center; gap: 10px;
  .user-dropdown-trigger {
    display: flex; align-items: center; gap: 10px; cursor: pointer; padding: 4px 8px; border-radius: 8px; transition: background 0.2s;
    &:hover { background: #f5f7fb; }
  }
  .user-name { font-size: 14px; color: #555; font-weight: 500; }
  .user-avatar { background: linear-gradient(135deg, #667eea, #764ba2); color: #fff; font-weight: 600; }
}

.welcome-section { max-width: min(1680px, 94vw); margin: 0 auto; padding: 28px 32px 0; box-sizing: border-box; }
.stage-bar-wrap { max-width: min(1680px, 94vw); margin: 16px auto 0; padding: 0 32px; box-sizing: border-box; }
.welcome-inner {
  position: relative;
  overflow: hidden;
  display: flex; align-items: center; justify-content: space-between;
  gap: 24px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 20px; padding: 34px 40px; color: #fff;
  box-shadow: 0 10px 28px rgba(102, 126, 234, 0.24);

  &::after {
    content: '';
    position: absolute;
    right: -60px;
    top: -60px;
    width: 240px;
    height: 240px;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.08);
    pointer-events: none;
  }
}
.welcome-text {
  position: relative;
  z-index: 1;
  h1 { font-size: 28px; font-weight: 700; margin: 0 0 8px; letter-spacing: 0.3px; }
  p { font-size: 15px; opacity: 0.88; margin: 0; }
}
.welcome-actions {
  position: relative;
  z-index: 1;
  flex-shrink: 0;
}
.hero-cta-btn {
  padding: 11px 22px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.35);
  background: rgba(255, 255, 255, 0.18);
  backdrop-filter: blur(8px);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: transform 0.18s ease, background 0.18s ease;

  &:hover {
    background: rgba(255, 255, 255, 0.28);
    transform: translateY(-1px);
  }
}
.sprint-card {
  position: relative;
  z-index: 1;
  background: rgba(255, 255, 255, 0.15); backdrop-filter: blur(10px);
  border-radius: 16px; padding: 20px 32px; text-align: center;
  border: 1px solid rgba(255, 255, 255, 0.2);
}
.sprint-label { font-size: 13px; opacity: 0.85; margin-bottom: 8px; }
.sprint-days {
  display: flex; align-items: baseline; justify-content: center; gap: 4px;
  .days-number { font-size: 48px; font-weight: 800; line-height: 1; }
  .days-unit { font-size: 16px; opacity: 0.85; }
}
.sprint-date { font-size: 12px; opacity: 0.7; margin-top: 4px; }

@media (max-width: 768px) {
  .welcome-inner { flex-direction: column; text-align: center; gap: 20px; padding: 28px 24px; }
}
</style>
