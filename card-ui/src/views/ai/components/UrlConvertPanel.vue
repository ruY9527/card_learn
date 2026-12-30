<template>
  <div class="url-convert-form">
    <el-form-item label="文章/视频 URL">
      <div class="url-input-row">
        <el-input
          v-model="urlForm.url"
          placeholder="粘贴技术文章、官方文档、B站或 YouTube 视频链接 (http/https)"
          clearable
        />
        <el-button :loading="previewing" @click="handlePreview">探测元信息</el-button>
      </div>
    </el-form-item>

    <el-row :gutter="16">
      <el-col :xs="24" :sm="8">
        <el-form-item label="资料类型">
          <el-select v-model="urlForm.resourceType" style="width: 100%">
            <el-option label="文章 (ARTICLE)" value="ARTICLE" />
            <el-option label="视频 (VIDEO)" value="VIDEO" />
            <el-option label="文档 (DOC)" value="DOC" />
          </el-select>
        </el-form-item>
      </el-col>
      <el-col :xs="24" :sm="10">
        <el-form-item label="来源标题">
          <el-input v-model="urlForm.title" placeholder="留空则自动识别网页标题" />
        </el-form-item>
      </el-col>
      <el-col :xs="24" :sm="6">
        <el-form-item v-if="urlForm.resourceType === 'VIDEO'" label="空降秒数">
          <el-input-number v-model="urlForm.startSeconds" :min="0" :max="86400" style="width: 100%" />
        </el-form-item>
      </el-col>
    </el-row>

    <el-form-item label="补充文本/字幕">
      <el-input
        v-model="urlForm.supplementText"
        type="textarea"
        :rows="5"
        maxlength="18000"
        show-word-limit
        placeholder="可选：遇到视频字幕或动态渲染/需登录的网页时，可粘贴视频字幕或核心笔记，AI 会融合抽取并自动挂载原 URL 溯源"
      />
    </el-form-item>

    <el-form-item>
      <el-button type="primary" :loading="extracting" @click="handleExtract">
        从 URL 抽取闪卡（自动挂载溯源链接）
      </el-button>
    </el-form-item>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { convertUrlToCards } from '@/api/ai'
import type { AiCardDTO } from '@/api/ai'
import { previewResourceUrl } from '@/api/cardResource'
import type { CardResourceDTO } from '@/api/cardResource'

const props = defineProps<{
  subjectId?: number
  maxCards: number
  mode: 'LLM' | 'RULE'
}>()

const emit = defineEmits<{
  (e: 'extracted', payload: { cards: AiCardDTO[]; sourceResource: CardResourceDTO }): void
}>()

const previewing = ref(false)
const extracting = ref(false)

const urlForm = reactive({
  url: '',
  title: '',
  resourceType: 'ARTICLE',
  startSeconds: 0,
  supplementText: ''
})

const handlePreview = async () => {
  if (!urlForm.url.trim()) {
    ElMessage.warning('请先输入文章或视频链接')
    return
  }
  previewing.value = true
  try {
    const res = await previewResourceUrl(urlForm.url.trim())
    const info = res.data
    if (info) {
      urlForm.title = info.title || urlForm.title
      urlForm.resourceType = String(info.resourceType || 'ARTICLE')
      urlForm.startSeconds = info.startSeconds || 0
      ElMessage.success(info.fetchMessage || '探测成功')
    }
  } finally {
    previewing.value = false
  }
}

const handleExtract = async () => {
  if (!props.subjectId) {
    ElMessage.warning('请先在上方选择目标科目')
    return
  }
  if (!urlForm.url.trim()) {
    ElMessage.warning('请输入文章或视频链接')
    return
  }
  extracting.value = true
  try {
    const res = await convertUrlToCards({
      url: urlForm.url.trim(),
      title: urlForm.title.trim() || undefined,
      resourceType: urlForm.resourceType,
      startSeconds: urlForm.resourceType === 'VIDEO' && urlForm.startSeconds > 0 ? urlForm.startSeconds : null,
      supplementText: urlForm.supplementText.trim() || undefined,
      maxCards: props.maxCards,
      mode: props.mode
    })
    const data = res.data
    emit('extracted', {
      cards: data.cards || [],
      sourceResource: data.sourceResource
    })
    ElMessage.success(`抽取完成，生成 ${(data.cards || []).length} 张带溯源链接的闪卡`)
  } finally {
    extracting.value = false
  }
}
</script>

<style scoped lang="scss">
.url-input-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

@media (max-width: 768px) {
  .url-input-row {
    flex-direction: column;
  }
}
</style>
