<template>
  <div class="plaza-page">
    <div class="subpage-header">
      <el-button link @click="$router.push('/learn/home')">返回学习中心</el-button>
      <h2>卡组广场与研友自习室</h2>
      <div class="header-ops">
        <el-tag type="success">累计共创经验 +{{ rewardSummary.totalExpAwarded }} XP</el-tag>
      </div>
    </div>

    <el-tabs v-model="activeTab">
      <!-- 卡组广场 -->
      <el-tab-pane label="共享卡组广场" name="plaza">
        <div class="toolbar">
          <el-input v-model="keyword" placeholder="搜索公开卡组..." clearable style="width: 220px" @keyup.enter="loadDecks" />
          <el-select v-model="sortBy" style="width: 130px" @change="loadDecks">
            <el-option label="按热度" value="hot" />
            <el-option label="按评分" value="rating" />
            <el-option label="按最新" value="latest" />
          </el-select>
          <el-button type="primary" @click="loadDecks">搜索</el-button>
        </div>
        <el-table :data="decks" v-loading="loadingDecks" border>
          <el-table-column prop="deckName" label="卡组名称" min-width="180" />
          <el-table-column prop="description" label="简介" min-width="200" show-overflow-tooltip />
          <el-table-column prop="subscriberCount" label="订阅数" width="80" />
          <el-table-column prop="ratingAvg" label="评分" width="80" />
          <el-table-column prop="hotScore" label="热度" width="80" />
          <el-table-column label="操作" width="220">
            <template #default="{ row }">
              <el-button size="small" :type="row.subscribed ? 'default' : 'primary'" @click="handleSubscribe(row)">
                {{ row.subscribed ? '已订阅' : '订阅' }}
              </el-button>
              <el-button v-if="row.hasUpdate" size="small" type="warning" @click="handleSync(row.deckId)">同步更新</el-button>
              <el-button size="small" link type="primary" @click="handleRate(row.deckId)">评5星</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 研友自习室 -->
      <el-tab-pane label="研友自习室" name="groups">
        <div class="toolbar">
          <el-input v-model="inviteCode" placeholder="输入邀请码加入小组" style="width: 200px" />
          <el-button @click="handleJoinByCode">邀请码加入</el-button>
          <el-button type="primary" @click="createVisible = true">创建小组</el-button>
        </div>
        <el-card class="presence-card" v-if="activeGroupId">
          <template #header>
            <span>实时专注中（{{ presence ? presence.focusingCount : 0 }} 人）</span>
            <el-button link type="primary" size="small" @click="loadPresence">刷新</el-button>
          </template>
          <el-empty v-if="!presence || presence.members.length === 0" description="当前暂无小组研友正在专注番茄钟" :image-size="50" />
          <div v-else class="presence-list">
            <div v-for="m in presence.members" :key="m.userId" class="presence-item">
              <div class="presence-avatar">{{ (m.nickname || '研').slice(0, 1) }}</div>
              <div class="presence-info">
                <div class="presence-name">{{ m.nickname || '研友' }}</div>
                <div class="presence-sub">剩余 {{ m.remainingMinutes }} 分钟 · 已收到 {{ m.cheerCount }} 次加油</div>
              </div>
              <el-button size="small" type="warning" plain @click="handleCheer(m.userId)">加油</el-button>
            </div>
          </div>
        </el-card>
        <el-row :gutter="16">
          <el-col :span="14">
            <el-table :data="groups" v-loading="loadingGroups" border>
              <el-table-column prop="groupName" label="小组名称" min-width="160" />
              <el-table-column prop="inviteCode" label="邀请码" width="110" />
              <el-table-column label="人数" width="90">
                <template #default="{ row }">{{ row.memberCount }} / {{ row.maxMembers }}</template>
              </el-table-column>
              <el-table-column label="操作" width="200">
                <template #default="{ row }">
                  <el-button v-if="!row.joined" size="small" type="primary" @click="handleJoin(row.groupId)">加入</el-button>
                  <template v-else>
                    <el-button size="small" type="success" @click="handleCheckin(row.groupId)">打卡</el-button>
                    <el-button size="small" link @click="loadRanking(row.groupId)">榜单</el-button>
                    <el-button size="small" link type="warning" @click="selectPresenceGroup(row.groupId)">实时</el-button>
                  </template>
                </template>
              </el-table-column>
            </el-table>
          </el-col>
          <el-col :span="10">
            <el-card>
              <template #header>
                <span>本周打卡榜 {{ ranking ? `（今日打卡率 ${ranking.todayCheckinRatePercent}%）` : '' }}</span>
              </template>
              <el-empty v-if="!ranking" description="点击左侧「榜单」查看组内排名" :image-size="60" />
              <el-table v-else :data="ranking.rankings" size="small" border>
                <el-table-column prop="rank" label="#" width="50" />
                <el-table-column prop="userId" label="用户ID" width="90" />
                <el-table-column prop="checkinDays" label="打卡天数" width="90" />
                <el-table-column prop="totalCards" label="累计卡数" />
              </el-table>
            </el-card>
          </el-col>
        </el-row>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="createVisible" title="创建研友自习室小组" width="420px">
      <el-form label-width="90px">
        <el-form-item label="小组名称"><el-input v-model="newGroup.groupName" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="newGroup.description" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="每日目标"><el-input-number v-model="newGroup.dailyTargetCards" :min="5" :max="200" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="handleCreateGroup">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onActivated, onDeactivated, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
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

const selectPresenceGroup = (groupId: number) => {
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

<style scoped>
.plaza-page { padding: 4px 0; }
.subpage-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; flex-wrap: wrap; gap: 8px; }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; align-items: center; flex-wrap: wrap; }
.presence-card { margin-bottom: 14px; }
.presence-list { display: flex; flex-direction: column; gap: 10px; }
.presence-item { display: flex; align-items: center; gap: 12px; }
.presence-avatar {
  width: 36px; height: 36px; border-radius: 50%; flex-shrink: 0;
  background: var(--el-color-primary-light-9, #eef1ff); color: var(--el-color-primary, #4f63f0); font-weight: 600;
  display: flex; align-items: center; justify-content: center;
}
.presence-info { flex: 1; }
.presence-name { font-size: 14px; color: var(--el-text-color-primary, #303133); font-weight: 500; }
.presence-sub { font-size: 12px; color: var(--el-text-color-secondary, #909399); }
</style>
