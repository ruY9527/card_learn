<template>
  <el-drawer :model-value="modelValue" title="多维动态筛卡" size="420px" @update:model-value="emit('update:modelValue', $event)">
    <div class="smart-filter-body">
      <el-form label-width="92px" class="smart-filter-form">
        <el-form-item label="科目">
          <el-select v-model="smartFilterForm.subjectId" placeholder="全部科目" clearable @change="handleSubjectChange">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="章节">
          <el-select v-model="smartFilterForm.chapterId" placeholder="全部章节" clearable :disabled="!smartFilterForm.subjectId">
            <el-option v-for="c in smartFilterChapters" :key="c.chapterId" :label="c.chapterName" :value="c.chapterId" />
          </el-select>
        </el-form-item>
        <el-form-item label="最低难度">
          <el-select v-model="smartFilterForm.minDifficulty" placeholder="不限" clearable>
            <el-option v-for="d in [1, 2, 3, 4, 5]" :key="d" :label="`难度 ≥ ${d}`" :value="d" />
          </el-select>
        </el-form-item>
        <el-form-item label="题型">
          <el-select v-model="smartFilterForm.cardType" placeholder="全部题型" clearable>
            <el-option label="问答 (QA)" value="QA" />
            <el-option label="挖空 (CLOZE)" value="CLOZE" />
          </el-select>
        </el-form-item>
        <el-form-item label="掌握状态">
          <el-select v-model="smartFilterForm.statusFilter" placeholder="全部">
            <el-option label="全部" value="all" />
            <el-option label="未学" value="unlearned" />
            <el-option label="不熟" value="weak" />
            <el-option label="模糊" value="fuzzy" />
          </el-select>
        </el-form-item>
        <el-form-item label="数量上限">
          <el-input-number v-model="smartFilterForm.limit" :min="1" :max="100" :step="5" />
        </el-form-item>
      </el-form>

      <div class="smart-filter-presets">
        <div class="preset-head">
          <span class="preset-title">常用筛选预设</span>
          <el-button text type="primary" size="small" @click="savePreset">保存当前条件</el-button>
        </div>
        <div v-if="smartFilterPresets.length === 0" class="preset-empty">暂无预设，设置条件后可保存以便下次一键加载</div>
        <div v-else class="preset-list">
          <div v-for="preset in smartFilterPresets" :key="preset.name" class="preset-item">
            <span class="preset-name" @click="loadPreset(preset)">{{ preset.name }}</span>
            <el-button text type="danger" size="small" @click="removePreset(preset.name)">删除</el-button>
          </div>
        </div>
      </div>
    </div>
    <template #footer>
      <el-button @click="resetFilter">重置</el-button>
      <el-button type="primary" :loading="loading" @click="applyFilter">应用筛选并刷题</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getChapterTree } from '@/api/deepStudy'
import type { ChapterTreeVO } from '@/api/deepStudy'
import type { SmartFilterParams } from '@/api/briefing'

const props = defineProps<{
  modelValue: boolean
  subjects: any[]
  loading?: boolean
}>()
const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'apply', params: SmartFilterParams): void
}>()

const SMART_FILTER_PRESETS_KEY = 'card_learn_smart_filter_presets'
interface SmartFilterPreset {
  name: string
  params: SmartFilterParams
}
const smartFilterChapters = ref<ChapterTreeVO[]>([])
const smartFilterPresets = ref<SmartFilterPreset[]>([])
const defaultSmartFilterForm = (): SmartFilterParams => ({
  subjectId: undefined,
  chapterId: undefined,
  minDifficulty: undefined,
  cardType: undefined,
  statusFilter: 'all',
  limit: 20
})
const smartFilterForm = ref<SmartFilterParams>(defaultSmartFilterForm())

const loadSmartFilterPresets = () => {
  try {
    const raw = localStorage.getItem(SMART_FILTER_PRESETS_KEY)
    const parsed = raw ? JSON.parse(raw) : []
    smartFilterPresets.value = Array.isArray(parsed) ? parsed : []
  } catch { smartFilterPresets.value = [] }
}
const persistSmartFilterPresets = () => {
  try { localStorage.setItem(SMART_FILTER_PRESETS_KEY, JSON.stringify(smartFilterPresets.value)) } catch { /* 静默 */ }
}
watch(() => props.modelValue, (visible) => { if (visible) loadSmartFilterPresets() })

const handleSubjectChange = async () => {
  smartFilterForm.value.chapterId = undefined
  if (!smartFilterForm.value.subjectId) { smartFilterChapters.value = []; return }
  try {
    const flatten = (nodes: ChapterTreeVO[]): ChapterTreeVO[] => {
      const result: ChapterTreeVO[] = []
      nodes.forEach((n) => { result.push(n); if (n.children) result.push(...flatten(n.children)) })
      return result
    }
    smartFilterChapters.value = flatten((await getChapterTree(smartFilterForm.value.subjectId)).data || [])
  } catch { smartFilterChapters.value = [] }
}
const applyFilter = () => emit('apply', { ...smartFilterForm.value })
const resetFilter = () => {
  smartFilterForm.value = defaultSmartFilterForm()
  smartFilterChapters.value = []
}
const savePreset = async () => {
  try {
    const { value } = await ElMessageBox.prompt('请输入预设名称', '保存筛选预设', {
      confirmButtonText: '保存', cancelButtonText: '取消', inputPlaceholder: '如：操作系统难度4+不熟'
    })
    const name = (value || '').trim()
    if (!name) return
    const next = smartFilterPresets.value.filter((p) => p.name !== name)
    next.push({ name, params: { ...smartFilterForm.value } })
    smartFilterPresets.value = next
    persistSmartFilterPresets()
    ElMessage.success('筛选预设已保存')
  } catch { /* 取消 */ }
}
const loadPreset = (preset: SmartFilterPreset) => {
  smartFilterForm.value = { ...defaultSmartFilterForm(), ...preset.params }
  if (smartFilterForm.value.subjectId) handleSubjectChange()
  ElMessage.success(`已加载预设「${preset.name}」`)
}
const removePreset = (name: string) => {
  smartFilterPresets.value = smartFilterPresets.value.filter((p) => p.name !== name)
  persistSmartFilterPresets()
}
</script>

<style scoped lang="scss">
.smart-filter-body { display: flex; flex-direction: column; gap: 16px; }
.smart-filter-presets {
  border-top: 1px solid #f0f0f0;
  padding-top: 14px;
  .preset-head { display: flex; align-items: center; justify-content: space-between; }
  .preset-title { font-size: 14px; font-weight: 600; color: #1a1a2e; }
  .preset-empty { font-size: 12px; color: #909399; margin-top: 10px; line-height: 1.5; }
  .preset-list { margin-top: 8px; display: flex; flex-direction: column; gap: 6px; }
  .preset-item { display: flex; align-items: center; justify-content: space-between; background: #f8f9fd; border-radius: 8px; padding: 6px 10px; }
  .preset-name { font-size: 13px; color: #4F63F0; cursor: pointer; }
}
</style>
