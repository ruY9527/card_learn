<template>
  <aside class="split-pane" aria-label="分屏延伸资料伴读区">
    <!-- 顶部控制条：资料信息 + 补充链接 + 锁定 + 比例 + 关闭 -->
    <div class="pane-header">
      <div class="pane-title-row">
        <div class="pane-badges">
          <template v-if="activeResource">
            <el-tag size="small" :type="activeResource.resourceType === 'VIDEO' ? 'warning' : 'primary'">
              {{ resourceTypeLabel(activeResource.resourceType) }}
            </el-tag>
            <el-tag size="small" type="info">{{ platformLabel(activeResource.platform) }}</el-tag>
            <el-tag v-if="activeResource.startSeconds" size="small" effect="plain">
              {{ formatResourceTimestamp(activeResource.startSeconds) }}
            </el-tag>
          </template>
          <span v-else class="pane-heading">分屏伴读资料</span>
        </div>
        <div class="pane-controls">
          <el-button v-if="cardId" size="small" type="primary" plain @click="openAddDialog">
            + 补充链接
          </el-button>
          <el-tooltip :content="pinned ? '已锁定：切换卡片时保持当前资料不中断' : '未锁定：切换卡片时自动同步新卡资料'">
            <el-button
              size="small"
              :type="pinned ? 'warning' : 'default'"
              plain
              @click="emit('update:pinned', !pinned)"
            >
              {{ pinned ? '已锁定' : '锁定' }}
            </el-button>
          </el-tooltip>
          <el-radio-group
            :model-value="ratio"
            size="small"
            class="ratio-group"
            @update:model-value="emit('update:ratio', $event as SplitRatioKey)"
          >
            <el-radio-button value="60-40">6:4</el-radio-button>
            <el-radio-button value="50-50">5:5</el-radio-button>
            <el-radio-button value="40-60">4:6</el-radio-button>
          </el-radio-group>
          <el-button size="small" text @click="emit('close')">关闭</el-button>
        </div>
      </div>

      <!-- 多资料快切条 -->
      <div v-if="resources.length > 0" class="resource-tabs">
        <button
          v-for="item in resources"
          :key="item.resourceId"
          type="button"
          class="res-tab"
          :class="{ active: item.resourceId === activeResource?.resourceId }"
          @click="emit('select', item)"
        >
          <span class="tab-type">{{ resourceTypeLabel(item.resourceType) }}</span>
          <span class="tab-name">{{ item.title }}</span>
        </button>
      </div>

      <!-- 视图模式栏（内嵌播放/阅读 vs 纯净伴读 vs 删除/外链） -->
      <div v-if="activeResource" class="mode-bar">
        <el-radio-group v-model="viewMode" size="small">
          <el-radio-button value="embed">
            {{ activeResource.embedUrl ? '内嵌视频' : '内嵌网页' }}
          </el-radio-button>
          <el-radio-button value="reader">纯净伴读</el-radio-button>
        </el-radio-group>
        <div class="mode-right">
          <el-button
            v-if="activeResource.editable"
            size="small"
            link
            type="primary"
            :loading="refreshing"
            @click="handleRefreshSummary"
          >
            抓取摘要
          </el-button>
          <el-button
            v-if="activeResource.editable"
            size="small"
            link
            type="danger"
            @click="handleDeleteActive"
          >
            删除
          </el-button>
          <a
            class="origin-link"
            :href="activeResource.jumpUrl || activeResource.url"
            target="_blank"
            rel="noopener noreferrer"
          >
            新标签打开
          </a>
        </div>
      </div>
    </div>

    <!-- 内容主体区 -->
    <div v-if="activeResource" class="pane-body">
      <template v-if="viewMode === 'embed'">
        <div v-if="activeResource.embedUrl" class="video-embed-box">
          <iframe
            :key="activeResource.embedUrl"
            :src="activeResource.embedUrl"
            class="embed-frame video-frame"
            allowfullscreen
            referrerpolicy="no-referrer"
            sandbox="allow-scripts allow-same-origin allow-presentation"
          />
          <div v-if="activeResource.extractedSummary" class="video-notes">
            <div class="notes-label">视频/资料核心要点（边看边对照左侧卡片）</div>
            <div class="notes-text">{{ activeResource.extractedSummary }}</div>
          </div>
        </div>
        <div v-else class="web-embed-box">
          <div class="iframe-hint-bar">
            <span>若目标站点禁止内嵌导致空白，可一键切换</span>
            <el-button link type="primary" size="small" @click="viewMode = 'reader'">纯净伴读模式</el-button>
          </div>
          <iframe
            :key="activeResource.jumpUrl || activeResource.url"
            :src="activeResource.jumpUrl || activeResource.url"
            class="embed-frame web-frame"
            referrerpolicy="no-referrer"
            sandbox="allow-scripts allow-same-origin allow-forms allow-popups allow-presentation"
          />
        </div>
      </template>

      <!-- 纯净伴读模式：零 X-Frame-Options 限制，直接左右对照 -->
      <div v-else class="reader-box">
        <h3 class="reader-title">{{ activeResource.title }}</h3>
        <div class="reader-url">{{ activeResource.jumpUrl || activeResource.url }}</div>
        <div v-if="activeResource.extractedSummary" class="reader-content">
          {{ activeResource.extractedSummary }}
        </div>
        <el-empty v-else :image-size="56" description="该资料暂未提取正文摘要">
          <el-button
            v-if="activeResource.editable"
            type="primary"
            size="small"
            :loading="refreshing"
            @click="handleRefreshSummary"
          >
            立即安全抓取摘要
          </el-button>
          <a
            v-else
            class="origin-btn"
            :href="activeResource.jumpUrl || activeResource.url"
            target="_blank"
            rel="noopener noreferrer"
          >
            前往原页面查看
          </a>
        </el-empty>
      </div>
    </div>

    <div v-else class="pane-empty">
      <el-empty :image-size="60" description="当前卡片暂未挂载文章或视频资料">
        <el-button v-if="cardId" type="primary" @click="openAddDialog">
          + 添加文章或视频链接（同步分屏看）
        </el-button>
      </el-empty>
    </div>

    <!-- 同屏快捷补充文章/视频链接 -->
    <el-dialog
      v-model="addVisible"
      title="添加文章 / 视频学习链接"
      width="520px"
      append-to-body
    >
      <el-form label-width="76px">
        <el-form-item label="外链URL">
          <el-input v-model="newForm.url" placeholder="粘贴文章、官方文档、B站或 YouTube 视频链接" />
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="newForm.title" placeholder="留空将自动识别页面标题" />
        </el-form-item>
        <el-form-item label="类型">
          <el-radio-group v-model="newForm.resourceType">
            <el-radio-button value="ARTICLE">文章</el-radio-button>
            <el-radio-button value="VIDEO">视频</el-radio-button>
            <el-radio-button value="DOC">文档</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="newForm.resourceType === 'VIDEO'" label="空降秒数">
          <el-input-number v-model="newForm.startSeconds" :min="0" :max="86400" />
        </el-form-item>
        <el-form-item label="要点摘要">
          <el-input
            v-model="newForm.extractedSummary"
            type="textarea"
            :rows="2"
            placeholder="可选：留空将自动尝试抓取，同时会注入 AI 伴学讲解"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAdd">保存并在右侧打开</el-button>
      </template>
    </el-dialog>
  </aside>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { addCardResource, deleteCardResource, fetchResourceSummary } from '@/api/cardResource'
import type { CardResourceVO } from '@/api/cardResource'
import {
  formatResourceTimestamp,
  platformLabel,
  resolveDefaultPaneMode,
  resourceTypeLabel
} from '@/utils/cardResourceFormat'
import type { SplitPaneMode, SplitRatioKey } from '@/utils/cardResourceFormat'

const props = defineProps<{
  cardId?: number
  resources: CardResourceVO[]
  activeResource: CardResourceVO | null
  ratio: SplitRatioKey
  pinned: boolean
}>()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'select', item: CardResourceVO): void
  (e: 'update:ratio', ratio: SplitRatioKey): void
  (e: 'update:pinned', pinned: boolean): void
  (e: 'updated', item: CardResourceVO): void
  (e: 'reload', preferred?: CardResourceVO): void
}>()

const userStore = useUserStore()
const viewMode = ref<SplitPaneMode>('embed')
const refreshing = ref(false)
const addVisible = ref(false)
const saving = ref(false)

const newForm = reactive({
  url: '',
  title: '',
  resourceType: 'ARTICLE',
  startSeconds: 0,
  extractedSummary: ''
})

watch(
  () => props.activeResource?.resourceId,
  () => {
    viewMode.value = resolveDefaultPaneMode(props.activeResource)
  },
  { immediate: true }
)

const openAddDialog = () => {
  if (!userStore.token) {
    ElMessage.warning('请先登录后再添加个人学习链接')
    return
  }
  newForm.url = ''
  newForm.title = ''
  newForm.resourceType = 'ARTICLE'
  newForm.startSeconds = 0
  newForm.extractedSummary = ''
  addVisible.value = true
}

const submitAdd = async () => {
  if (!props.cardId) return
  if (!newForm.url.trim()) {
    ElMessage.warning('请先填写外链 URL')
    return
  }
  saving.value = true
  try {
    const res = await addCardResource(props.cardId, {
      url: newForm.url.trim(),
      title: newForm.title.trim() || undefined,
      resourceType: newForm.resourceType,
      startSeconds: newForm.resourceType === 'VIDEO' && newForm.startSeconds > 0 ? newForm.startSeconds : null,
      extractedSummary: newForm.extractedSummary.trim() || undefined,
      scope: 'PRIVATE',
      autoFetchSummary: !newForm.extractedSummary.trim()
    })
    addVisible.value = false
    ElMessage.success('已添加并在右侧打开')
    emit('reload', res.data)
  } finally {
    saving.value = false
  }
}

const handleRefreshSummary = async () => {
  if (!props.activeResource) return
  refreshing.value = true
  try {
    const res = await fetchResourceSummary(props.activeResource.resourceId)
    if (res.data) {
      emit('updated', res.data)
      ElMessage.success('已刷新最新摘要')
    }
  } finally {
    refreshing.value = false
  }
}

const handleDeleteActive = async () => {
  if (!props.activeResource) return
  await deleteCardResource(props.activeResource.resourceId)
  ElMessage.success('已删除资料')
  emit('reload')
}
</script>

<style scoped lang="scss">
.split-pane {
  position: sticky;
  top: 76px;
  height: calc(100vh - 96px);
  display: flex;
  flex-direction: column;
  border-radius: 16px;
  border: 1px solid var(--el-border-color-lighter);
  background: var(--el-bg-color);
  box-shadow: var(--el-box-shadow-light);
  overflow: hidden;
  min-width: 0;
}

.pane-header {
  padding: 12px 14px 10px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter);
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex-shrink: 0;
}

.pane-title-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.pane-heading {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.pane-badges,
.pane-controls {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.resource-tabs {
  display: flex;
  gap: 6px;
  overflow-x: auto;
  padding-bottom: 2px;
}

.res-tab {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 220px;
  padding: 4px 10px;
  border-radius: 8px;
  border: 1px solid var(--el-border-color);
  background: var(--el-bg-color);
  color: var(--el-text-color-regular);
  font-size: 12px;
  cursor: pointer;
  flex-shrink: 0;

  &.active {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
    font-weight: 600;
  }
}

.tab-type {
  font-size: 11px;
  opacity: 0.8;
}

.tab-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mode-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.mode-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.origin-link,
.origin-btn {
  font-size: 12px;
  color: var(--el-color-primary);
  text-decoration: none;

  &:hover {
    text-decoration: underline;
  }
}

.pane-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.video-embed-box {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow-y: auto;
}

.embed-frame {
  width: 100%;
  border: 0;
  background: var(--el-bg-color-page);
}

.video-frame {
  aspect-ratio: 16 / 9;
  min-height: 260px;
  background: #000;
  flex-shrink: 0;
}

.video-notes {
  padding: 14px 16px;
  border-top: 1px solid var(--el-border-color-lighter);
}

.notes-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  margin-bottom: 6px;
}

.notes-text {
  font-size: 13px;
  line-height: 1.7;
  color: var(--el-text-color-primary);
  white-space: pre-wrap;
}

.web-embed-box {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.iframe-hint-bar {
  padding: 6px 12px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  background: var(--el-color-info-light-9);
  border-bottom: 1px solid var(--el-border-color-lighter);
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.web-frame {
  flex: 1;
  min-height: 360px;
}

.reader-box {
  flex: 1;
  overflow-y: auto;
  padding: 18px 20px;
}

.reader-title {
  margin: 0 0 6px;
  font-size: 16px;
  line-height: 1.45;
  color: var(--el-text-color-primary);
}

.reader-url {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  word-break: break-all;
  margin-bottom: 14px;
  padding-bottom: 10px;
  border-bottom: 1px dashed var(--el-border-color-lighter);
}

.reader-content {
  font-size: 14px;
  line-height: 1.85;
  color: var(--el-text-color-primary);
  white-space: pre-wrap;
}

.pane-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

@media (max-width: 1024px) {
  .split-pane {
    position: static;
    height: 620px;
  }
  .ratio-group {
    display: none;
  }
}
</style>
