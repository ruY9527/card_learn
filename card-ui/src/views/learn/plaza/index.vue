<template>
  <div class="plaza-page">
    <!-- 顶部粘性导航 -->
    <header class="plaza-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text :icon="ArrowLeft" class="back-btn" @click="$router.push('/learn/home')">
            返回学习中心
          </el-button>
          <h1>卡组广场与研友自习室</h1>
        </div>
        <div class="nav-right">
          <el-tag type="success" effect="light" round class="exp-badge">
            累计共创经验 +{{ rewardSummary.totalExpAwarded }} XP
          </el-tag>
        </div>
      </div>
    </header>

    <div class="page-body">
      <!-- 顶部概览横幅 -->
      <section class="plaza-hero">
        <div class="hero-copy">
          <h2>发现优质共享卡组，结伴沉浸自习</h2>
          <p>一键订阅学长学姐精选卡包，或加入研友自习室实时专注、打卡比拼</p>
        </div>
        <div class="hero-stats">
          <div class="hero-stat-pill">
            <span class="num">{{ decks.length }}</span>
            <span class="lbl">公开卡组</span>
          </div>
          <div class="hero-stat-pill">
            <span class="num">{{ groups.length }}</span>
            <span class="lbl">自习小组</span>
          </div>
          <div class="hero-stat-pill">
            <span class="num accent">+{{ rewardSummary.totalExpAwarded }}</span>
            <span class="lbl">共创 XP</span>
          </div>
        </div>
      </section>

      <!-- 主内容卡片 -->
      <section class="plaza-main-card">
        <el-tabs v-model="activeTab" class="plaza-tabs">
          <!-- Tab 1: 共享卡组广场 -->
          <el-tab-pane label="共享卡组广场" name="plaza">
            <div class="toolbar-card">
              <el-input
                v-model="keyword"
                placeholder="搜索公开卡组名称或关键词..."
                clearable
                class="search-input"
                @keyup.enter="loadDecks"
              >
                <template #prefix>
                  <el-icon><Search /></el-icon>
                </template>
              </el-input>
              <el-select v-model="sortBy" class="sort-select" @change="loadDecks">
                <el-option label="按热度排序" value="hot" />
                <el-option label="按评分排序" value="rating" />
                <el-option label="按最新排序" value="latest" />
              </el-select>
              <div class="toolbar-actions">
                <el-button type="primary" :icon="Search" @click="loadDecks">搜索</el-button>
                <el-button :icon="Refresh" @click="resetDecks">重置</el-button>
              </div>
            </div>

            <div v-loading="loadingDecks" class="decks-container">
              <div v-if="decks.length > 0" class="deck-grid">
                <article v-for="deck in decks" :key="deck.deckId" class="deck-card">
                  <div class="deck-card-top">
                    <div class="deck-icon">{{ (deck.deckName || '卡').slice(0, 1) }}</div>
                    <div class="deck-title-wrap">
                      <h3 class="deck-name">{{ deck.deckName }}</h3>
                      <span class="deck-id-chip">#{{ deck.deckId }}</span>
                    </div>
                  </div>
                  <p class="deck-desc">{{ deck.description || '创作者暂未填写简介，点击订阅即可开始学习' }}</p>
                  <div class="deck-metrics">
                    <span class="metric-chip">订阅 {{ deck.subscriberCount ?? 0 }}</span>
                    <span class="metric-chip rating">评分 {{ deck.ratingAvg ?? '—' }}</span>
                    <span class="metric-chip hot">热度 {{ deck.hotScore ?? 0 }}</span>
                  </div>
                  <div class="deck-actions">
                    <el-button
                      size="small"
                      round
                      :type="deck.subscribed ? 'default' : 'primary'"
                      @click="handleSubscribe(deck)"
                    >
                      {{ deck.subscribed ? '已订阅' : '订阅卡组' }}
                    </el-button>
                    <el-button v-if="deck.hasUpdate" size="small" round type="warning" plain @click="handleSync(deck.deckId)">
                      同步更新
                    </el-button>
                    <el-button size="small" link type="primary" @click="handleRate(deck.deckId)">
                      评 5 星
                    </el-button>
                  </div>
                </article>
              </div>
              <div v-else class="empty-wrap">
                <el-empty description="暂无公开共享卡组" :image-size="90">
                  <template #extra>
                    <el-button type="primary" round plain @click="$router.push('/learn/study')">
                      去学习中心看看
                    </el-button>
                  </template>
                </el-empty>
              </div>
            </div>
          </el-tab-pane>

          <!-- Tab 2: 研友自习室 -->
          <el-tab-pane label="研友自习室" name="groups">
            <div class="toolbar-card">
              <el-input
                v-model="inviteCode"
                placeholder="输入邀请码加入小组..."
                clearable
                class="search-input"
                @keyup.enter="handleJoinByCode"
              />
              <el-button plain @click="handleJoinByCode">邀请码加入</el-button>
              <div class="toolbar-actions">
                <el-button type="primary" :icon="Plus" @click="createVisible = true">创建小组</el-button>
              </div>
            </div>

            <!-- 实时专注成员条 -->
            <div v-if="activeGroupId" class="presence-banner">
              <div class="presence-header">
                <span class="presence-title">
                  实时专注中（{{ presence ? presence.focusingCount : 0 }} 人）
                </span>
                <div class="presence-header-actions">
                  <el-button link type="primary" size="small" :icon="Refresh" @click="loadPresence">
                    刷新
                  </el-button>
                  <el-button link type="info" size="small" :icon="Close" @click="closePresence">
                    收起
                  </el-button>
                </div>
              </div>
              <div v-if="!presence || presence.members.length === 0" class="presence-empty">
                当前暂无小组研友正在专注番茄钟，去开启第一轮专注吧！
              </div>
              <div v-else class="presence-grid">
                <div v-for="m in presence.members" :key="m.userId" class="presence-item">
                  <div class="presence-avatar">{{ (m.nickname || '研').slice(0, 1) }}</div>
                  <div class="presence-info">
                    <div class="presence-name">{{ m.nickname || '研友' }}</div>
                    <div class="presence-sub">剩余 {{ m.remainingMinutes }} 分钟 · 已获 {{ m.cheerCount }} 次加油</div>
                  </div>
                  <el-button size="small" type="warning" round plain @click="handleCheer(m.userId)">
                    加油
                  </el-button>
                </div>
              </div>
            </div>

            <!-- 小组列表 + 周打卡榜 -->
            <div class="groups-grid">
              <div class="groups-col">
                <div class="sub-card-title">全部自习小组</div>
                <el-table :data="groups" v-loading="loadingGroups" border stripe class="groups-table">
                  <el-table-column prop="groupName" label="小组名称" min-width="160" />
                  <el-table-column prop="inviteCode" label="邀请码" width="120" align="center">
                    <template #default="{ row }">
                      <el-tag size="small" type="info" effect="plain">{{ row.inviteCode }}</el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column label="人数" width="100" align="center">
                    <template #default="{ row }">{{ row.memberCount }} / {{ row.maxMembers }}</template>
                  </el-table-column>
                  <el-table-column label="操作" width="210" align="center">
                    <template #default="{ row }">
                      <div class="row-actions">
                        <el-button v-if="!row.joined" size="small" type="primary" round @click="handleJoin(row.groupId)">
                          加入
                        </el-button>
                        <template v-else>
                          <el-button size="small" type="success" plain round @click="handleCheckin(row.groupId)">打卡</el-button>
                          <el-button size="small" link type="primary" @click="loadRanking(row.groupId)">榜单</el-button>
                          <el-button size="small" link type="warning" @click="selectPresenceGroup(row.groupId)">
                            {{ activeGroupId === row.groupId ? '收起实时' : '实时' }}
                          </el-button>
                        </template>
                      </div>
                    </template>
                  </el-table-column>
                </el-table>
              </div>

              <div class="ranking-col">
                <div class="ranking-panel">
                  <div class="ranking-header">
                    <span class="sub-card-title">本周打卡榜</span>
                    <el-tag v-if="ranking" size="small" type="success" effect="light" round>
                      今日打卡率 {{ ranking.todayCheckinRatePercent }}%
                    </el-tag>
                  </div>
                  <el-empty v-if="!ranking" description="点击左侧「榜单」查看组内排名" :image-size="68" />
                  <el-table v-else :data="ranking.rankings" size="small" border stripe>
                    <el-table-column prop="rank" label="#" width="56" align="center" />
                    <el-table-column prop="userId" label="用户 ID" width="96" align="center" />
                    <el-table-column prop="checkinDays" label="打卡天数" width="96" align="center" />
                    <el-table-column prop="totalCards" label="累计卡数" align="center" />
                  </el-table>
                </div>
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </section>
    </div>

    <el-dialog v-model="createVisible" title="创建研友自习室小组" width="440px">
      <el-form label-width="90px">
        <el-form-item label="小组名称">
          <el-input v-model="newGroup.groupName" placeholder="例如：408 早鸟打卡组" maxlength="30" show-word-limit />
        </el-form-item>
        <el-form-item label="小组简介">
          <el-input v-model="newGroup.description" type="textarea" :rows="3" placeholder="介绍一下小组的学习目标与节奏" />
        </el-form-item>
        <el-form-item label="每日目标">
          <el-input-number v-model="newGroup.dailyTargetCards" :min="5" :max="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="handleCreateGroup">创建小组</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onActivated, onDeactivated, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Search, Refresh, Plus, Close } from '@element-plus/icons-vue'
import {
  checkinStudyGroup,
  cheerStudyGroupMember,
  createStudyGroup,
  getStudyGroupPresence,
  getStudyGroupRanking,
  type GroupPresenceVO,
  joinStudyGroup,
  listMyContributions,
  listPlazaDecks,
  listStudyGroups,
  ratePlazaDeck,
  syncDeckSubscription,
  toggleDeckSubscribe,
  type GroupRankingVO,
  type PlazaDeckVO,
  type StudyGroupVO
} from '@/api/communityPlaza'

const activeTab = ref('plaza')
const loadingDecks = ref(false)
const loadingGroups = ref(false)
const keyword = ref('')
const sortBy = ref('hot')
const inviteCode = ref('')
const decks = ref<PlazaDeckVO[]>([])
const groups = ref<StudyGroupVO[]>([])
const ranking = ref<GroupRankingVO | null>(null)
const rewardSummary = reactive({ totalExpAwarded: 0, count: 0 })
const createVisible = ref(false)
const newGroup = reactive({ groupName: '', description: '', dailyTargetCards: 20 })
const activeGroupId = ref<number | null>(null)
const presence = ref<GroupPresenceVO | null>(null)
let presenceTimer: ReturnType<typeof setInterval> | null = null

const loadDecks = async () => {
  loadingDecks.value = true
  try {
    const res = await listPlazaDecks({ keyword: keyword.value || undefined, sortBy: sortBy.value })
    decks.value = res.data || []
  } finally {
    loadingDecks.value = false
  }
}

const resetDecks = () => {
  keyword.value = ''
  sortBy.value = 'hot'
  loadDecks()
}

const loadGroups = async () => {
  loadingGroups.value = true
  try {
    const res = await listStudyGroups()
    groups.value = res.data || []
  } finally {
    loadingGroups.value = false
  }
}

const loadRewards = async () => {
  try {
    const res = await listMyContributions()
    rewardSummary.totalExpAwarded = res.data?.totalExpAwarded || 0
    rewardSummary.count = res.data?.count || 0
  } catch {
    // ignore if unauthenticated
  }
}

const handleSubscribe = async (row: PlazaDeckVO) => {
  const res = await toggleDeckSubscribe(row.deckId)
  ElMessage.success(res.data.subscribed ? '订阅成功' : '已取消订阅')
  loadDecks()
}

const handleSync = async (deckId: number) => {
  await syncDeckSubscription(deckId)
  ElMessage.success('已同步至最新版本')
  loadDecks()
}

const handleRate = async (deckId: number) => {
  await ratePlazaDeck(deckId, 5)
  ElMessage.success('评分成功')
  loadDecks()
}

const handleJoin = async (groupId: number) => {
  await joinStudyGroup({ groupId })
  ElMessage.success('加入小组成功')
  loadGroups()
}

const handleJoinByCode = async () => {
  if (!inviteCode.value.trim()) return
  await joinStudyGroup({ inviteCode: inviteCode.value.trim() })
  ElMessage.success('加入小组成功')
  inviteCode.value = ''
  loadGroups()
}

const handleCreateGroup = async () => {
  if (!newGroup.groupName.trim()) return
  await createStudyGroup(newGroup)
  createVisible.value = false
  newGroup.groupName = ''
  newGroup.description = ''
  ElMessage.success('小组创建成功')
  loadGroups()
}

const handleCheckin = async (groupId: number) => {
  await checkinStudyGroup(groupId, { studiedCards: 20, note: '今日已完成打卡' })
  ElMessage.success('打卡成功')
  loadRanking(groupId)
}

const loadRanking = async (groupId: number) => {
  const res = await getStudyGroupRanking(groupId)
  ranking.value = res.data
}

const loadPresence = async () => {
  if (!activeGroupId.value) return
  try {
    const res = await getStudyGroupPresence(activeGroupId.value)
    presence.value = res.data
  } catch {
    presence.value = null
  }
}

const stopPresencePolling = () => {
  if (presenceTimer) {
    clearInterval(presenceTimer)
    presenceTimer = null
  }
}

const startPresencePolling = () => {
  stopPresencePolling()
  if (activeTab.value !== 'groups' || !activeGroupId.value) return
  loadPresence()
  presenceTimer = setInterval(loadPresence, 30000)
}

const closePresence = () => {
  activeGroupId.value = null
  presence.value = null
  stopPresencePolling()
}

const selectPresenceGroup = (groupId: number) => {
  if (activeGroupId.value === groupId) {
    closePresence()
    return
  }
  activeGroupId.value = groupId
  startPresencePolling()
}

const handleCheer = async (targetUserId: number) => {
  if (!activeGroupId.value) return
  try {
    const res = await cheerStudyGroupMember(activeGroupId.value, targetUserId)
    ElMessage.info(res.data.message || '加油已送出')
    loadPresence()
  } catch {
    ElMessage.error('送出加油失败，请稍后重试')
  }
}

watch([activeTab, activeGroupId], () => {
  startPresencePolling()
})

onMounted(() => {
  loadDecks()
  loadGroups().then(() => {
    const joined = groups.value.find((g) => g.joined)
    if (joined) activeGroupId.value = joined.groupId
    startPresencePolling()
  })
  loadRewards()
})

onActivated(() => startPresencePolling())
onDeactivated(() => stopPresencePolling())
onUnmounted(() => stopPresencePolling())
</script>

<style scoped lang="scss">
.plaza-page {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}

.plaza-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--el-bg-color, #fff);
  border-bottom: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.nav-inner {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 28px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.nav-left {
  display: flex;
  align-items: center;
  gap: 12px;

  h1 {
    margin: 0;
    font-size: 19px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
  }
}

.exp-badge {
  font-weight: 600;
}

.page-body {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 24px 28px 56px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.plaza-hero {
  border-radius: 18px;
  padding: 24px 28px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  color: #fff;
  box-shadow: 0 10px 26px rgba(79, 110, 247, 0.22);

  h2 {
    margin: 0 0 6px;
    font-size: 20px;
    font-weight: 700;
  }

  p {
    margin: 0;
    font-size: 13.5px;
    opacity: 0.88;
  }
}

.hero-stats {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.hero-stat-pill {
  min-width: 88px;
  padding: 10px 14px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.16);
  backdrop-filter: blur(8px);
  border: 1px solid rgba(255, 255, 255, 0.22);
  display: flex;
  flex-direction: column;
  align-items: center;

  .num {
    font-size: 20px;
    font-weight: 800;
    line-height: 1.1;
    font-variant-numeric: tabular-nums;
  }

  .lbl {
    font-size: 11px;
    opacity: 0.85;
    margin-top: 2px;
  }
}

.plaza-main-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 18px;
  padding: 14px 24px 24px;
  box-shadow: 0 6px 24px rgba(15, 23, 42, 0.04);
}

.toolbar-card {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  padding: 14px 16px;
  margin-bottom: 18px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);

  .search-input {
    width: 260px;
  }

  .sort-select {
    width: 140px;
  }

  .toolbar-actions {
    margin-left: auto;
    display: flex;
    gap: 8px;
  }
}

.decks-container {
  min-height: 220px;
}

.deck-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.deck-card {
  border-radius: 14px;
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  background: var(--el-bg-color, #fff);
  padding: 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;

  &:hover {
    transform: translateY(-2px);
    border-color: rgba(79, 110, 247, 0.35);
    box-shadow: 0 10px 24px rgba(15, 23, 42, 0.08);
  }
}

.deck-card-top {
  display: flex;
  align-items: center;
  gap: 12px;
}

.deck-icon {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: linear-gradient(135deg, #4f6ef7 0%, #8b5cf6 100%);
  color: #fff;
  font-size: 18px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.deck-title-wrap {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 6px;

  .deck-name {
    margin: 0;
    font-size: 15px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .deck-id-chip {
    font-size: 11px;
    color: var(--el-text-color-secondary, #9ca3af);
  }
}

.deck-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.55;
  color: var(--el-text-color-secondary, #6b7280);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 40px;
}

.deck-metrics {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.metric-chip {
  font-size: 11.5px;
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--el-fill-color-lighter, #f3f4f6);
  color: var(--el-text-color-secondary, #6b7280);

  &.rating { background: rgba(245, 158, 11, 0.12); color: #d97706; }
  &.hot { background: rgba(239, 68, 68, 0.1); color: #dc2626; }
}

.deck-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: auto;
  padding-top: 8px;
  border-top: 1px solid var(--el-border-color-extra-light, #edf0f7);
}

.empty-wrap {
  padding: 36px 0;
}

.presence-banner {
  padding: 16px 18px;
  margin-bottom: 18px;
  border-radius: 14px;
  background: linear-gradient(135deg, rgba(79, 110, 247, 0.06) 0%, rgba(16, 185, 129, 0.05) 100%);
  border: 1px solid rgba(79, 110, 247, 0.16);
}

.presence-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;

  .presence-title {
    font-size: 14px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1f2937);
  }

  .presence-header-actions {
    display: flex;
    align-items: center;
    gap: 10px;
  }
}

.presence-empty {
  font-size: 13px;
  color: var(--el-text-color-secondary, #6b7280);
  padding: 8px 0;
}

.presence-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 10px;
}

.presence-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.presence-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  flex-shrink: 0;
  background: var(--el-color-primary-light-9, #eef1ff);
  color: var(--el-color-primary, #4f63f0);
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.presence-info {
  flex: 1;
  min-width: 0;
}

.presence-name {
  font-size: 13.5px;
  color: var(--el-text-color-primary, #303133);
  font-weight: 600;
}

.presence-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
}

.groups-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 0.9fr);
  gap: 18px;
  align-items: start;
}

.sub-card-title {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--el-text-color-primary, #1f2937);
  margin-bottom: 12px;
}

.ranking-panel {
  padding: 16px;
  border-radius: 14px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.ranking-header {
  display: flex;
  justify-content: space-between;
  align-items: center;

  .sub-card-title { margin-bottom: 10px; }
}

.row-actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
}

@media (max-width: 980px) {
  .deck-grid { grid-template-columns: repeat(2, 1fr); }
  .groups-grid { grid-template-columns: 1fr; }
}

@media (max-width: 640px) {
  .nav-inner, .page-body { padding-left: 14px; padding-right: 14px; }
  .deck-grid { grid-template-columns: 1fr; }
  .toolbar-card .search-input { width: 100%; }
  .toolbar-actions { margin-left: 0 !important; }
}
</style>
