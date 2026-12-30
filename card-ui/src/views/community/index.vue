<template>
  <div class="community-admin-page">
    <div class="page-head">
      <div>
        <h2>卡组广场与研友自习室治理</h2>
        <p class="page-sub">管理全站公开/私密卡组上下架与官方精选创建，以及研友自习室审核、成员管理与违规解散</p>
      </div>
      <div class="head-actions">
        <el-button type="primary" @click="openOfficialDeckDialog">新建官方精选卡组</el-button>
        <el-button @click="refreshActive">刷新</el-button>
      </div>
    </div>

    <el-card shadow="never">
      <el-tabs v-model="activeTab" @tab-change="refreshActive">
        <!-- Tab 1: 卡组广场治理 -->
        <el-tab-pane label="公开卡组广场治理" name="decks">
          <el-form inline class="filter-bar">
            <el-form-item label="状态">
              <el-select v-model="deckFilter.isPublic" clearable placeholder="全部" style="width: 120px" @change="loadDecks">
                <el-option label="已公开" :value="1" />
                <el-option label="私密/已下架" :value="0" />
              </el-select>
            </el-form-item>
            <el-form-item label="科目">
              <el-select v-model="deckFilter.subjectId" clearable placeholder="全部科目" style="width: 160px" @change="loadDecks">
                <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
            <el-form-item label="关键词">
              <el-input v-model="deckFilter.keyword" clearable placeholder="搜索卡组名称" style="width: 200px" @keyup.enter="loadDecks" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" plain @click="loadDecks">查询</el-button>
            </el-form-item>
          </el-form>

          <el-table :data="decks" v-loading="deckLoading" border stripe size="small">
            <el-table-column prop="deckId" label="ID" width="70" />
            <el-table-column label="卡组名称" min-width="200">
              <template #default="{ row }">
                <span>{{ row.deckName }}</span>
                <el-tag v-if="row.coverTheme === 'official'" size="small" type="warning" effect="dark" style="margin-left: 6px">官方精选</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="ownerName" label="创建人" width="120" show-overflow-tooltip />
            <el-table-column label="科目" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ subjectNameOf(row.subjectId) }}</template>
            </el-table-column>
            <el-table-column prop="cardCount" label="卡片数" width="80" align="center" />
            <el-table-column prop="subscriberCount" label="订阅" width="75" align="center" />
            <el-table-column prop="cloneCount" label="克隆" width="75" align="center" />
            <el-table-column label="评分" width="90" align="center">
              <template #default="{ row }">{{ row.ratingAvg || 0 }} ({{ row.ratingCount }})</template>
            </el-table-column>
            <el-table-column label="广场状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="row.isPublic === 1 ? 'success' : 'info'" size="small">
                  {{ row.isPublic === 1 ? '公开展示' : '已下架/私密' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="240" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openEditDeck(row)">编辑</el-button>
                <el-button
                  v-if="row.isPublic === 1"
                  link
                  type="warning"
                  @click="toggleDeckVisibility(row, 0)"
                >强制下架</el-button>
                <el-button
                  v-else
                  link
                  type="success"
                  @click="toggleDeckVisibility(row, 1)"
                >设为公开</el-button>
                <el-button link type="danger" @click="handleDeleteDeck(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- Tab 2: 研友自习室治理 -->
        <el-tab-pane label="研友自习室管理" name="groups">
          <el-form inline class="filter-bar">
            <el-form-item label="可见性">
              <el-select v-model="groupFilter.isPublic" clearable placeholder="全部" style="width: 120px" @change="loadGroups">
                <el-option label="公开自习室" :value="1" />
                <el-option label="私密小组" :value="0" />
              </el-select>
            </el-form-item>
            <el-form-item label="科目">
              <el-select v-model="groupFilter.subjectId" clearable placeholder="全部科目" style="width: 160px" @change="loadGroups">
                <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
            <el-form-item label="关键词">
              <el-input v-model="groupFilter.keyword" clearable placeholder="搜索自习室名称" style="width: 200px" @keyup.enter="loadGroups" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" plain @click="loadGroups">查询</el-button>
            </el-form-item>
          </el-form>

          <el-table :data="groups" v-loading="groupLoading" border stripe size="small">
            <el-table-column prop="groupId" label="ID" width="70" />
            <el-table-column prop="groupName" label="自习室名称" min-width="180" show-overflow-tooltip />
            <el-table-column prop="ownerName" label="创建人" width="120" show-overflow-tooltip />
            <el-table-column label="关联科目" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ subjectNameOf(row.subjectId) }}</template>
            </el-table-column>
            <el-table-column label="成员 / 上限" width="110" align="center">
              <template #default="{ row }">{{ row.memberCount }} / {{ row.maxMembers }}</template>
            </el-table-column>
            <el-table-column prop="dailyTargetCards" label="日目标卡数" width="100" align="center" />
            <el-table-column prop="weeklyCheckins" label="近7天打卡" width="100" align="center" />
            <el-table-column prop="inviteCode" label="邀请码" width="105" />
            <el-table-column label="可见性" width="90" align="center">
              <template #default="{ row }">
                <el-tag :type="row.isPublic === 1 ? 'success' : 'info'" size="small">
                  {{ row.isPublic === 1 ? '公开' : '私密' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="220" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openMembersDrawer(row)">成员</el-button>
                <el-button link type="primary" @click="openEditGroup(row)">编辑</el-button>
                <el-button link type="danger" @click="handleDissolveGroup(row)">解散</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 新建/编辑卡组弹窗 -->
    <el-dialog v-model="deckDialogVisible" :title="editingDeck ? '编辑卡组' : '新建官方精选卡组'" width="520px">
      <el-form :model="deckForm" label-width="96px">
        <el-form-item label="卡组名称" required>
          <el-input v-model="deckForm.deckName" placeholder="如：408 核心高频必背 100 题" />
        </el-form-item>
        <el-form-item label="所属科目">
          <el-select v-model="deckForm.subjectId" clearable placeholder="可选" style="width: 100%">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="主题标识">
          <el-select v-model="deckForm.coverTheme" style="width: 100%">
            <el-option label="官方精选 (official)" value="official" />
            <el-option label="靛蓝主题 (indigo)" value="indigo" />
            <el-option label="翡翠主题 (emerald)" value="emerald" />
            <el-option label="琥珀主题 (amber)" value="amber" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="editingDeck" label="广场可见">
          <el-switch v-model="deckForm.isPublicBool" active-text="公开展示" inactive-text="私密/下架" />
        </el-form-item>
        <el-form-item label="卡组简介">
          <el-input v-model="deckForm.description" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deckDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="deckSaving" @click="saveDeck">保存</el-button>
      </template>
    </el-dialog>

    <!-- 编辑自习室弹窗 -->
    <el-dialog v-model="groupDialogVisible" title="编辑研友自习室" width="520px">
      <el-form :model="groupForm" label-width="104px">
        <el-form-item label="自习室名称" required>
          <el-input v-model="groupForm.groupName" />
        </el-form-item>
        <el-form-item label="关联科目">
          <el-select v-model="groupForm.subjectId" clearable placeholder="全科通用" style="width: 100%">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="成员上限">
          <el-input-number v-model="groupForm.maxMembers" :min="2" :max="500" />
        </el-form-item>
        <el-form-item label="每日目标卡数">
          <el-input-number v-model="groupForm.dailyTargetCards" :min="5" :max="300" />
        </el-form-item>
        <el-form-item label="公开状态">
          <el-switch v-model="groupForm.isPublicBool" active-text="公开可见" inactive-text="私密" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="groupForm.description" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="groupDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="groupSaving" @click="saveGroup">保存</el-button>
      </template>
    </el-dialog>

    <!-- 自习室成员抽屉 -->
    <el-drawer v-model="memberDrawerVisible" :title="`成员管理 - ${activeGroup?.groupName || ''}`" size="460px">
      <el-table :data="groupMembers" v-loading="memberLoading" border size="small">
        <el-table-column prop="userId" label="UID" width="70" />
        <el-table-column prop="nickname" label="昵称" min-width="120" />
        <el-table-column label="角色" width="85" align="center">
          <template #default="{ row }">
            <el-tag :type="row.role === 'OWNER' ? 'warning' : 'info'" size="small">
              {{ row.role === 'OWNER' ? '组长' : '成员' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ row }">
            <el-button link type="danger" @click="handleRemoveMember(row)">移出</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  adminListPlazaDecks,
  adminCreateOfficialDeck,
  adminUpdatePlazaDeck,
  adminSetPlazaDeckVisibility,
  adminDeletePlazaDeck,
  adminListStudyGroups,
  adminUpdateStudyGroup,
  adminListGroupMembers,
  adminRemoveGroupMember,
  adminDissolveStudyGroup,
  type AdminPlazaDeckItem,
  type AdminStudyGroupItem,
  type AdminGroupMemberItem
} from '@/api/adminGovernance'

const activeTab = ref('decks')
const subjects = ref<any[]>([])

const deckLoading = ref(false)
const decks = ref<AdminPlazaDeckItem[]>([])
const deckFilter = reactive<{ isPublic?: number; subjectId?: number; keyword: string }>({ keyword: '' })

const groupLoading = ref(false)
const groups = ref<AdminStudyGroupItem[]>([])
const groupFilter = reactive<{ isPublic?: number; subjectId?: number; keyword: string }>({ keyword: '' })

const deckDialogVisible = ref(false)
const deckSaving = ref(false)
const editingDeck = ref<AdminPlazaDeckItem | null>(null)
const deckForm = reactive({
  deckName: '',
  description: '',
  subjectId: undefined as number | undefined,
  coverTheme: 'official',
  isPublicBool: true
})

const groupDialogVisible = ref(false)
const groupSaving = ref(false)
const editingGroup = ref<AdminStudyGroupItem | null>(null)
const groupForm = reactive({
  groupName: '',
  description: '',
  subjectId: undefined as number | undefined,
  maxMembers: 50,
  dailyTargetCards: 20,
  isPublicBool: true
})

const memberDrawerVisible = ref(false)
const memberLoading = ref(false)
const activeGroup = ref<AdminStudyGroupItem | null>(null)
const groupMembers = ref<AdminGroupMemberItem[]>([])

const subjectNameOf = (id?: number | null) => {
  if (id == null) return '通用/未绑定'
  const hit = subjects.value.find((s) => Number(s.subjectId) === Number(id))
  return hit ? hit.subjectName : `科目#${id}`
}

const loadDecks = async () => {
  deckLoading.value = true
  try {
    const res = await adminListPlazaDecks({
      isPublic: deckFilter.isPublic,
      subjectId: deckFilter.subjectId,
      keyword: deckFilter.keyword || undefined
    })
    decks.value = res.data || []
  } finally {
    deckLoading.value = false
  }
}

const loadGroups = async () => {
  groupLoading.value = true
  try {
    const res = await adminListStudyGroups({
      isPublic: groupFilter.isPublic,
      subjectId: groupFilter.subjectId,
      keyword: groupFilter.keyword || undefined
    })
    groups.value = res.data || []
  } finally {
    groupLoading.value = false
  }
}

const refreshActive = () => {
  if (activeTab.value === 'decks') {
    loadDecks()
  } else {
    loadGroups()
  }
}

const openOfficialDeckDialog = () => {
  editingDeck.value = null
  deckForm.deckName = ''
  deckForm.description = ''
  deckForm.subjectId = undefined
  deckForm.coverTheme = 'official'
  deckForm.isPublicBool = true
  deckDialogVisible.value = true
}

const openEditDeck = (row: AdminPlazaDeckItem) => {
  editingDeck.value = row
  deckForm.deckName = row.deckName
  deckForm.description = row.description || ''
  deckForm.subjectId = row.subjectId ?? undefined
  deckForm.coverTheme = row.coverTheme || 'indigo'
  deckForm.isPublicBool = row.isPublic === 1
  deckDialogVisible.value = true
}

const saveDeck = async () => {
  if (!deckForm.deckName.trim()) {
    ElMessage.warning('请输入卡组名称')
    return
  }
  deckSaving.value = true
  try {
    if (editingDeck.value) {
      await adminUpdatePlazaDeck(editingDeck.value.deckId, {
        deckName: deckForm.deckName.trim(),
        description: deckForm.description,
        subjectId: deckForm.subjectId ?? null,
        coverTheme: deckForm.coverTheme,
        isPublic: deckForm.isPublicBool ? 1 : 0
      })
      ElMessage.success('卡组信息已更新')
    } else {
      await adminCreateOfficialDeck({
        deckName: deckForm.deckName.trim(),
        description: deckForm.description,
        subjectId: deckForm.subjectId,
        coverTheme: deckForm.coverTheme
      })
      ElMessage.success('官方精选卡组创建成功')
    }
    deckDialogVisible.value = false
    await loadDecks()
  } finally {
    deckSaving.value = false
  }
}

const toggleDeckVisibility = async (row: AdminPlazaDeckItem, isPublic: number) => {
  await adminSetPlazaDeckVisibility(row.deckId, isPublic)
  ElMessage.success(isPublic === 1 ? '已设为公开展示' : '已强制下架转为私密')
  await loadDecks()
}

const handleDeleteDeck = async (row: AdminPlazaDeckItem) => {
  await ElMessageBox.confirm(`确认删除卡组「${row.deckName}」？删除后订阅记录也将同步清理。`, '删除确认', {
    type: 'warning'
  })
  await adminDeletePlazaDeck(row.deckId)
  ElMessage.success('已删除卡组')
  await loadDecks()
}

const openEditGroup = (row: AdminStudyGroupItem) => {
  editingGroup.value = row
  groupForm.groupName = row.groupName
  groupForm.description = row.description || ''
  groupForm.subjectId = row.subjectId ?? undefined
  groupForm.maxMembers = row.maxMembers || 50
  groupForm.dailyTargetCards = row.dailyTargetCards || 20
  groupForm.isPublicBool = row.isPublic === 1
  groupDialogVisible.value = true
}

const saveGroup = async () => {
  if (!editingGroup.value || !groupForm.groupName.trim()) {
    ElMessage.warning('请输入自习室名称')
    return
  }
  groupSaving.value = true
  try {
    await adminUpdateStudyGroup(editingGroup.value.groupId, {
      groupName: groupForm.groupName.trim(),
      description: groupForm.description,
      subjectId: groupForm.subjectId ?? null,
      maxMembers: groupForm.maxMembers,
      dailyTargetCards: groupForm.dailyTargetCards,
      isPublic: groupForm.isPublicBool ? 1 : 0
    })
    ElMessage.success('自习室配置已更新')
    groupDialogVisible.value = false
    await loadGroups()
  } finally {
    groupSaving.value = false
  }
}

const openMembersDrawer = async (row: AdminStudyGroupItem) => {
  activeGroup.value = row
  memberDrawerVisible.value = true
  memberLoading.value = true
  try {
    const res = await adminListGroupMembers(row.groupId)
    groupMembers.value = res.data || []
  } finally {
    memberLoading.value = false
  }
}

const handleRemoveMember = async (member: AdminGroupMemberItem) => {
  if (!activeGroup.value) return
  await ElMessageBox.confirm(`确认将「${member.nickname}」移出该自习室？`, '移出成员', { type: 'warning' })
  await adminRemoveGroupMember(activeGroup.value.groupId, member.userId)
  ElMessage.success('已移出成员')
  await openMembersDrawer(activeGroup.value)
  await loadGroups()
}

const handleDissolveGroup = async (row: AdminStudyGroupItem) => {
  await ElMessageBox.confirm(`确认解散自习室「${row.groupName}」？该操作不可恢复。`, '解散确认', { type: 'warning' })
  await adminDissolveStudyGroup(row.groupId)
  ElMessage.success('自习室已解散')
  await loadGroups()
}

onMounted(async () => {
  try {
    const res = await getSubjectList()
    subjects.value = res.data || []
  } catch { /* ignore */ }
  await Promise.all([loadDecks(), loadGroups()])
})
</script>

<style scoped lang="scss">
.community-admin-page {
  padding: 4px 0;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;

  h2 {
    margin: 0;
    font-size: 20px;
  }

  .page-sub {
    margin: 4px 0 0;
    font-size: 13px;
    color: var(--el-text-color-secondary, #909399);
  }
}

.head-actions {
  display: flex;
  gap: 8px;
}

.filter-bar {
  margin-bottom: 12px;
}
</style>
