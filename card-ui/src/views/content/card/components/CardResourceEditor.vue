<template>
  <div class="resource-editor">
    <div v-if="!cardId" class="resource-tip">
      保存卡片后即可挂载文章/视频链接，也可点击下方「AI 结合外链优化」粘贴临时参考链接直接润色。
    </div>

    <template v-else>
      <div class="add-panel">
        <div class="url-row">
          <el-input
            v-model="draft.url"
            placeholder="粘贴文章、B站/YouTube 视频或文档链接 (http/https)"
            clearable
          />
          <el-button :loading="previewing" @click="handlePreviewUrl">解析标题/摘要</el-button>
          <el-button type="primary" :loading="adding" @click="handleAdd">添加资料</el-button>
        </div>
        <div class="meta-row">
          <el-select v-model="draft.resourceType" style="width: 110px">
            <el-option label="文章" value="ARTICLE" />
            <el-option label="视频" value="VIDEO" />
            <el-option label="文档" value="DOC" />
          </el-select>
          <el-input v-model="draft.title" placeholder="资料标题（留空自动识别）" style="flex: 1" />
          <el-input-number
            v-if="draft.resourceType === 'VIDEO'"
            v-model="draft.startSeconds"
            :min="0"
            :max="86400"
            placeholder="起始秒"
            style="width: 130px"
          />
        </div>
        <el-input
          v-model="draft.extractedSummary"
          type="textarea"
          :rows="2"
          placeholder="可选：精炼知识要点摘要（留空时添加后自动尝试抓取，将用于 AI 优化与伴学讲解）"
        />
      </div>

      <div v-loading="loading" class="resource-list">
        <el-empty v-if="resources.length === 0" :image-size="48" description="暂未挂载文章或视频资料" />
        <div v-for="item in resources" :key="item.resourceId" class="resource-card">
          <div class="resource-head">
            <div class="resource-tags">
              <el-tag size="small" :type="item.resourceType === 'VIDEO' ? 'warning' : 'primary'">
                {{ resourceTypeLabel(item.resourceType) }}
              </el-tag>
              <el-tag size="small" type="info">{{ platformLabel(item.platform) }}</el-tag>
              <el-tag v-if="item.startSeconds" size="small" effect="plain">
                {{ formatResourceTimestamp(item.startSeconds) }}
              </el-tag>
              <el-tag v-if="item.linkStatus === 'BROKEN'" size="small" type="danger">链接失效</el-tag>
              <el-tag v-if="item.scope === 'PRIVATE'" size="small" type="success">个人</el-tag>
            </div>
            <div class="resource-ops">
              <el-button link type="primary" size="small" :loading="refreshingId === item.resourceId" @click="handleRefresh(item)">
                抓取摘要
              </el-button>
              <el-button link type="danger" size="small" @click="handleDelete(item)">删除</el-button>
            </div>
          </div>
          <a class="resource-title" :href="item.jumpUrl || item.url" target="_blank" rel="noopener noreferrer">
            {{ item.title }}
          </a>
          <div v-if="item.extractedSummary" class="resource-summary">{{ item.extractedSummary }}</div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  addCardResource,
  deleteCardResource,
  fetchResourceSummary,
  formatResourceTimestamp,
  getCardResources,
  platformLabel,
  previewResourceUrl,
  resourceTypeLabel
} from '@/api/cardResource'
import type { CardResourceVO } from '@/api/cardResource'

const props = defineProps<{
  cardId?: number
}>()

const emit = defineEmits<{
  (e: 'change', resources: CardResourceVO[]): void
}>()

const loading = ref(false)
const previewing = ref(false)
const adding = ref(false)
const refreshingId = ref<number | null>(null)
const resources = ref<CardResourceVO[]>([])

const draft = reactive({
  url: '',
  title: '',
  resourceType: 'ARTICLE',
  startSeconds: undefined as number | undefined,
  extractedSummary: ''
})

const loadResources = async () => {
  if (!props.cardId) {
    resources.value = []
    emit('change', [])
    return
  }
  loading.value = true
  try {
    const res = await getCardResources(props.cardId)
    resources.value = res.data || []
    emit('change', resources.value)
  } finally {
    loading.value = false
  }
}

watch(() => props.cardId, () => {
  loadResources()
}, { immediate: true })

const handlePreviewUrl = async () => {
  if (!draft.url.trim()) {
    ElMessage.warning('请先粘贴外链 URL')
    return
  }
  previewing.value = true
  try {
    const res = await previewResourceUrl(draft.url.trim())
    const info = res.data
    if (info) {
      draft.title = info.title || draft.title
      draft.resourceType = String(info.resourceType || 'ARTICLE')
      if (info.startSeconds) draft.startSeconds = info.startSeconds
      if (info.extractedSummary) draft.extractedSummary = info.extractedSummary
      ElMessage.success(info.fetchMessage || '解析完成')
    }
  } finally {
    previewing.value = false
  }
}

const handleAdd = async () => {
  if (!props.cardId) return
  if (!draft.url.trim()) {
    ElMessage.warning('请先填写外链 URL')
    return
  }
  adding.value = true
  try {
    await addCardResource(props.cardId, {
      url: draft.url.trim(),
      title: draft.title.trim() || undefined,
      resourceType: draft.resourceType,
      startSeconds: draft.resourceType === 'VIDEO' ? (draft.startSeconds || null) : null,
      extractedSummary: draft.extractedSummary.trim() || undefined,
      autoFetchSummary: !draft.extractedSummary.trim()
    })
    draft.url = ''
    draft.title = ''
    draft.startSeconds = undefined
    draft.extractedSummary = ''
    ElMessage.success('扩展资料已挂载')
    await loadResources()
  } finally {
    adding.value = false
  }
}

const handleRefresh = async (item: CardResourceVO) => {
  refreshingId.value = item.resourceId
  try {
    await fetchResourceSummary(item.resourceId)
    ElMessage.success('摘要与连通性已刷新')
    await loadResources()
  } finally {
    refreshingId.value = null
  }
}

const handleDelete = async (item: CardResourceVO) => {
  await deleteCardResource(item.resourceId)
  ElMessage.success('已删除资料')
  await loadResources()
}

defineExpose({ reload: loadResources, resources })
</script>

<style scoped lang="scss">
.resource-editor {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.resource-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  padding: 10px 12px;
  border-radius: 8px;
}

.add-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px;
  border-radius: 8px;
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--el-border-color-lighter);
}

.url-row,
.meta-row {
  display: flex;
  gap: 8px;
  align-items: center;
}

.resource-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.resource-card {
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px solid var(--el-border-color-lighter);
  background: var(--el-bg-color);
}

.resource-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.resource-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.resource-title {
  display: inline-block;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-color-primary);
  text-decoration: none;
  word-break: break-all;

  &:hover {
    text-decoration: underline;
  }
}

.resource-summary {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

@media (max-width: 768px) {
  .url-row,
  .meta-row {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
