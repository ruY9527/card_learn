<template>
  <div class="chapter-page">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>章节目录树管理</span>
          <div class="header-actions">
            <el-select v-model="subjectId" placeholder="请选择科目" clearable style="width: 200px" @change="loadTree">
              <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
            <el-button type="primary" :disabled="!subjectId" @click="openAdd(null)">新增顶级章</el-button>
          </div>
        </div>
      </template>

      <el-table :data="tree" row-key="chapterId" :tree-props="{ children: 'children' }" border stripe default-expand-all>
        <el-table-column prop="chapterName" label="章节名称" min-width="220" />
        <el-table-column prop="orderNum" label="排序" width="80" />
        <el-table-column prop="totalCards" label="卡片数" width="100" />
        <el-table-column prop="masteredCards" label="已掌握" width="100" />
        <el-table-column label="掌握率" width="160">
          <template #default="{ row }">
            <el-progress :percentage="Math.round(row.masteryRate)" :stroke-width="8" />
          </template>
        </el-table-column>
        <el-table-column prop="description" label="考点简介" show-overflow-tooltip />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openAdd(row)">加子节</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="match-bar">
        <span class="match-tip">按卡片标签名与章节名模糊匹配，可先预览再落库</span>
        <el-button :disabled="!subjectId" @click="handleAutoMatch(true)">预览匹配</el-button>
        <el-button type="primary" :disabled="!subjectId || suggestions.length === 0" @click="handleAutoMatch(false)">
          确认归类（{{ suggestions.length }}）
        </el-button>
      </div>

      <el-table v-if="suggestions.length > 0" :data="suggestions" border size="small" class="match-table">
        <el-table-column prop="cardId" label="卡片ID" width="90" />
        <el-table-column prop="frontContent" label="正面内容" show-overflow-tooltip />
        <el-table-column prop="matchedTagName" label="命中标签" width="140" />
        <el-table-column prop="suggestedChapterName" label="建议章节" width="160" />
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="章节名称" prop="chapterName">
          <el-input v-model="form.chapterName" maxlength="128" />
        </el-form-item>
        <el-form-item label="父章节">
          <el-cascader
            v-model="parentPath"
            :options="cascaderOptions"
            :props="{ checkStrictly: true, value: 'chapterId', label: 'chapterName', emitPath: true }"
            clearable
            placeholder="顶级章可不选"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.orderNum" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="考点简介">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="512" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  getChapterTree, createChapter, updateChapter, deleteChapter, autoMatchChapters
} from '@/api/deepStudy'
import type { ChapterDTO, ChapterTreeVO, ChapterAutoMatchVO } from '@/api/deepStudy'

const subjects = ref<any[]>([])
const subjectId = ref<number | undefined>(undefined)
const tree = ref<ChapterTreeVO[]>([])
const suggestions = ref<ChapterAutoMatchVO[]>([])
const dialogVisible = ref(false)
const dialogTitle = ref('新增章节')
const saving = ref(false)
const formRef = ref<FormInstance>()
const parentPath = ref<number[]>([])
const form = reactive<ChapterDTO>({
  subjectId: 0, chapterName: '', parentId: 0, orderNum: 0, description: ''
})

const rules: FormRules = {
  chapterName: [{ required: true, message: '请输入章节名称', trigger: 'blur' }]
}

const cascaderOptions = computed(() => tree.value)

const loadTree = async () => {
  if (!subjectId.value) {
    tree.value = []
    return
  }
  try {
    const res = await getChapterTree(subjectId.value)
    tree.value = res.data || []
  } catch {
    tree.value = []
  }
}

const loadSubjects = async () => {
  try {
    const res = await getSubjectList()
    subjects.value = res.data || []
  } catch {
    subjects.value = []
  }
}

const openAdd = (parent: ChapterTreeVO | null) => {
  dialogTitle.value = parent ? '新增子章节' : '新增顶级章'
  form.chapterId = undefined
  form.subjectId = subjectId.value as number
  form.chapterName = ''
  form.orderNum = 0
  form.description = ''
  parentPath.value = parent ? [parent.chapterId] : []
  dialogVisible.value = true
}

const openEdit = (row: ChapterTreeVO) => {
  dialogTitle.value = '编辑章节'
  form.chapterId = row.chapterId
  form.subjectId = row.subjectId
  form.chapterName = row.chapterName
  form.orderNum = row.orderNum
  form.description = row.description || ''
  parentPath.value = []
  dialogVisible.value = true
}

const handleSave = async () => {
  await formRef.value?.validate()
  saving.value = true
  try {
    form.parentId = parentPath.value.length > 0 ? parentPath.value[parentPath.value.length - 1] : 0
    if (form.chapterId) {
      await updateChapter(form)
      ElMessage.success('更新成功')
    } else {
      await createChapter(form)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    loadTree()
  } finally {
    saving.value = false
  }
}

const handleDelete = async (row: ChapterTreeVO) => {
  if (!(await ElMessageBox.confirm(`确定删除「${row.chapterName}」？其下卡片将取消归类。`, '提示', { type: 'warning' }).catch(() => false))) return
  await deleteChapter(row.chapterId)
  ElMessage.success('删除成功')
  loadTree()
}

const handleAutoMatch = async (dryRun: boolean) => {
  if (!subjectId.value) return
  const res = await autoMatchChapters(subjectId.value, dryRun)
  suggestions.value = res.data || []
  ElMessage.success(dryRun
    ? `预览到 ${suggestions.value.length} 条建议`
    : `已归类 ${suggestions.value.length} 张卡片`)
  if (!dryRun) {
    loadTree()
    suggestions.value = []
  }
}

onMounted(loadSubjects)
</script>

<style scoped lang="scss">
.chapter-page {
  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .header-actions {
    display: flex;
    gap: 10px;
    align-items: center;
  }

  .match-bar {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-top: 18px;

    .match-tip {
      flex: 1;
      font-size: 12px;
      color: #909399;
    }
  }

  .match-table {
    margin-top: 12px;
  }
}
</style>
