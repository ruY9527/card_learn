<template>
  <div>
    <div class="toolbar">
      <el-button type="primary" @click="emit('create')">新建卡组</el-button>
      <el-input
        :model-value="shareCode"
        placeholder="输入他人分享码预览/克隆"
        style="width: 260px"
        @update:model-value="emit('update:shareCode', $event)"
      />
      <el-button @click="emit('preview')">预览</el-button>
      <el-button type="primary" @click="emit('clone')">克隆</el-button>
      <el-button plain @click="importVisible = true">文本导入预演</el-button>
    </div>

    <el-dialog v-model="importVisible" title="卡组文本导入（预演 & 一键入库）" width="760px">
      <el-form label-width="90px">
        <el-form-item label="目标卡组">
          <el-select v-model="targetDeckId" placeholder="请选择要导入的卡组" style="width: 260px">
            <el-option v-for="d in decks" :key="d.deckId" :label="`${d.deckName}（${d.cardCount} 张）`" :value="d.deckId" />
          </el-select>
        </el-form-item>
        <el-form-item label="格式与文件">
          <div class="import-row">
            <el-select v-model="importFormat" style="width: 180px">
              <el-option label="自动识别 (AUTO)" value="AUTO" />
              <el-option label="JSON" value="JSON" />
              <el-option label="Markdown" value="MARKDOWN" />
              <el-option label="Anki TSV" value="ANKI_TSV" />
            </el-select>
            <input
              ref="fileInputRef"
              type="file"
              accept=".json,.md,.markdown,.tsv,.csv,.txt"
              style="display: none"
              @change="onFileSelected"
            />
            <el-button plain @click="triggerFilePick">选择本地文件</el-button>
            <span v-if="importFileName" class="import-filename">{{ importFileName }}</span>
          </div>
        </el-form-item>
        <el-form-item label="去重策略">
          <el-switch v-model="skipDuplicates" active-text="跳过正面重复卡片" />
        </el-form-item>
        <el-form-item label="卡片文本">
          <el-input
            v-model="importContent"
            type="textarea"
            :rows="6"
            placeholder="粘贴或选择文件：JSON 数组、Markdown（## 问题 / 答案 / ---）或 Anki TSV（正面\t反面）"
          />
        </el-form-item>
      </el-form>
      <el-alert
        v-if="importResult"
        :type="importResult.errors && importResult.errors.length > 0 ? 'warning' : 'success'"
        :closable="false"
        style="margin-top: 8px"
        :title="`识别格式：${importResult.detectedFormat} · 共解析 ${importResult.totalParsed} 张${importResult.truncated ? '（已按 500 张上限截断预览）' : ''}`"
        :description="importResult.errors && importResult.errors.length > 0 ? importResult.errors.join('；') : '格式校验通过，可点击「一键导入」写入目标卡组。'"
      />
      <div v-if="previewRows.length > 0" class="preview-table-wrap">
        <div class="preview-table-tip">
          预览前 {{ previewRows.length }} 条{{ importResult && importResult.totalParsed > previewRows.length ? `（共 ${importResult.totalParsed} 条）` : '' }}
        </div>
        <el-table :data="previewRows" size="small" border max-height="220">
          <el-table-column prop="frontContent" label="正面" min-width="180" show-overflow-tooltip />
          <el-table-column prop="backContent" label="反面" min-width="200" show-overflow-tooltip />
          <el-table-column prop="cardType" label="类型" width="76" align="center" />
          <el-table-column prop="difficultyLevel" label="难度" width="64" align="center" />
        </el-table>
      </div>
      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button :loading="importing" @click="runPreview">预演解析</el-button>
        <el-button
          type="primary"
          :loading="committing"
          :disabled="!importContent.trim() || !targetDeckId"
          @click="runCommit"
        >
          一键导入
        </el-button>
      </template>
    </el-dialog>
    <div class="deck-grid">
      <el-card v-for="deck in decks" :key="deck.deckId" class="deck-card" shadow="hover">
        <template #header>
          <div class="deck-head">
            <span>{{ deck.deckName }}</span>
            <el-tag v-if="deck.isPublic === 1" size="small" type="success">公开</el-tag>
          </div>
        </template>
        <div class="deck-desc">{{ deck.description || '暂无简介' }}</div>
        <div class="deck-stats">
          卡片 {{ deck.cardCount }} 张 · 已掌握 {{ deck.masteredCount }} 张
        </div>
        <div v-if="deck.shareCode" class="deck-share">分享码 {{ deck.shareCode }}</div>
        <div class="deck-actions">
          <el-button link type="primary" @click="goStudyDeck(deck)">开刷</el-button>
          <el-button link type="primary" @click="goQuizDeck(deck)">快测</el-button>
          <el-button link type="primary" @click="emit('openCards', deck)">卡片</el-button>
          <el-button link type="primary" @click="emit('edit', deck)">编辑</el-button>
          <el-button link type="primary" @click="emit('merge', deck)">合并</el-button>
          <el-button link type="warning" @click="emit('prune', deck)">瘦身</el-button>
          <el-button link type="primary" @click="goPrintDeck(deck)">打印</el-button>
          <el-button link type="success" @click="emit('export', deck, 'MARKDOWN')">MD</el-button>
          <el-button link type="warning" @click="emit('export', deck, 'ANKI_TSV')">Anki</el-button>
          <el-button link type="danger" @click="emit('delete', deck)">删除</el-button>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { previewDeckImport, importDeckText } from '@/api/deepStudy'
import type { UserDeckVO } from '@/api/deepStudy'

const props = defineProps<{
  decks: UserDeckVO[]
  shareCode: string
}>()

const router = useRouter()
const fileInputRef = ref<HTMLInputElement | null>(null)
const importVisible = ref(false)
const importFormat = ref('AUTO')
const importFileName = ref('')
const importContent = ref('')
const targetDeckId = ref<number | undefined>(undefined)
const skipDuplicates = ref(true)
const importing = ref(false)
const committing = ref(false)
const importResult = ref<{ detectedFormat: string; totalParsed: number; truncated: boolean; items?: any[]; errors: string[] } | null>(null)

const previewRows = computed(() => (importResult.value?.items || []).slice(0, 20))

const triggerFilePick = () => {
  fileInputRef.value?.click()
}

const onFileSelected = (event: Event) => {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  importFileName.value = file.name
  const reader = new FileReader()
  reader.onload = () => {
    importContent.value = String(reader.result || '')
    importResult.value = null
    if (!targetDeckId.value && props.decks.length > 0) {
      targetDeckId.value = props.decks[0].deckId
    }
    ElMessage.success(`已读取文件「${file.name}」，可点击「预演解析」查看明细`)
  }
  reader.onerror = () => {
    ElMessage.error('读取文件失败，请确认文件为 UTF-8 编码文本')
  }
  reader.readAsText(file, 'UTF-8')
  input.value = ''
}

const runPreview = async () => {
  if (!importContent.value.trim()) {
    ElMessage.warning('请先粘贴卡片文本或选择本地文件')
    return
  }
  if (!targetDeckId.value && props.decks.length > 0) {
    targetDeckId.value = props.decks[0].deckId
  }
  importing.value = true
  try {
    const res = await previewDeckImport({
      content: importContent.value,
      fileName: importFileName.value || undefined,
      format: importFormat.value
    })
    importResult.value = res.data
  } finally {
    importing.value = false
  }
}

const runCommit = async () => {
  if (!targetDeckId.value) {
    ElMessage.warning('请先选择目标卡组')
    return
  }
  if (!importContent.value.trim()) {
    ElMessage.warning('请先粘贴卡片文本或选择本地文件')
    return
  }
  committing.value = true
  try {
    const res = await importDeckText(targetDeckId.value, {
      content: importContent.value,
      fileName: importFileName.value || undefined,
      format: importFormat.value,
      skipDuplicates: skipDuplicates.value
    })
    const d = res.data
    ElMessage.success(
      `导入完成：新增 ${d.createdCount} 张，跳过 ${d.skippedCount} 张，当前卡组共 ${d.totalInDeck} 张`
    )
    importVisible.value = false
    importContent.value = ''
    importFileName.value = ''
    importResult.value = null
    emit('imported')
  } finally {
    committing.value = false
  }
}

const goStudyDeck = (deck: UserDeckVO) => {
  router.push({
    path: `/learn/study/deck/${deck.deckId}`,
    query: { deckName: deck.deckName }
  })
}

const goQuizDeck = (deck: UserDeckVO) => {
  router.push({
    path: '/learn/quiz',
    query: { mode: 'DECK', deckId: String(deck.deckId) }
  })
}

const goPrintDeck = (deck: UserDeckVO) => {
  router.push({
    path: '/learn/wrong-book/print',
    query: { mode: 'deck', deckId: String(deck.deckId), deckName: deck.deckName }
  })
}

const emit = defineEmits<{
  (e: 'update:shareCode', value: string): void
  (e: 'create'): void
  (e: 'edit', deck: UserDeckVO): void
  (e: 'merge', deck: UserDeckVO): void
  (e: 'prune', deck: UserDeckVO): void
  (e: 'preview'): void
  (e: 'clone'): void
  (e: 'openCards', deck: UserDeckVO): void
  (e: 'export', deck: UserDeckVO, format: 'MARKDOWN' | 'ANKI_TSV' | 'JSON'): void
  (e: 'delete', deck: UserDeckVO): void
  (e: 'imported'): void
}>()
</script>

<style scoped lang="scss">
.toolbar { display: flex; gap: 10px; align-items: center; margin-bottom: 16px; flex-wrap: wrap; }
.deck-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 14px; }
.deck-head { display: flex; justify-content: space-between; align-items: center; }
.deck-desc { font-size: 13px; color: #606266; min-height: 36px; }
.deck-stats { font-size: 12px; color: #909399; margin-top: 8px; }
.deck-share { font-size: 12px; color: #4f63f0; margin-top: 6px; }
.deck-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 6px; margin-top: 10px; }
.import-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.import-filename { font-size: 12px; color: #606266; }
.preview-table-wrap { margin-top: 12px; }
.preview-table-tip { font-size: 12px; color: #909399; margin-bottom: 6px; }
</style>
