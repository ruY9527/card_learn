<template>
  <div class="tag-page">
    <el-card shadow="never" class="tag-card">
      <template #header>
        <div class="card-header">
          <div class="header-title-group">
            <span class="header-title">标签管理</span>
            <el-tag size="small" type="info" effect="plain" round>共 {{ total }} 个</el-tag>
          </div>
          <div class="header-actions">
            <el-radio-group v-model="viewMode" size="small" @change="handleViewModeChange">
              <el-radio-button value="table">列表</el-radio-button>
              <el-radio-button value="wall">标签墙</el-radio-button>
            </el-radio-group>
            <el-button type="primary" :icon="Plus" @click="handleAdd">新增标签</el-button>
          </div>
        </div>
      </template>

      <!-- 搜索表单 -->
      <el-form :inline="true" class="search-form">
        <el-form-item label="标签名称">
          <el-input
            v-model="queryParams.tagName"
            placeholder="请输入标签名称"
            clearable
            class="search-input"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="所属科目">
          <el-select
            v-model="queryParams.subjectId"
            placeholder="全部科目"
            clearable
            class="subject-select"
          >
            <el-option label="通用标签" value="null" />
            <el-option
              v-for="subject in subjectList"
              :key="subject.subjectId"
              :label="subject.subjectName"
              :value="subject.subjectId"
            />
          </el-select>
        </el-form-item>
        <el-form-item class="search-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 列表视图 -->
      <template v-if="viewMode === 'table'">
        <el-table :data="tableData" border stripe v-loading="tableLoading" class="tag-table">
          <el-table-column prop="tagId" label="ID" width="80" align="center" />
          <el-table-column prop="tagName" label="标签名称" min-width="240">
            <template #default="{ row }">
              <el-tag :type="getTagColor(row.tagId)" effect="light" round class="tag-pill">
                # {{ row.tagName }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="subjectName" label="所属科目" min-width="200">
            <template #default="{ row }">
              <el-tag
                :type="row.subjectId ? getSubjectTagType(row.subjectId) : 'primary'"
                :effect="row.subjectId ? 'light' : 'plain'"
                round
              >
                {{ row.subjectId ? row.subjectName : '通用标签' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="作用域" width="130" align="center">
            <template #default="{ row }">
              <span class="scope-text" :class="{ global: !row.subjectId }">
                {{ row.subjectId ? '科目专属' : '跨科目通用' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160" align="center" fixed="right">
            <template #default="{ row }">
              <div class="action-btns">
                <el-button type="primary" size="small" plain @click="handleEdit(row)">编辑</el-button>
                <el-button type="danger" size="small" plain @click="handleDelete(row)">删除</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>

        <!-- 分页 -->
        <el-pagination
          v-model:current-page="queryParams.pageNum"
          v-model:page-size="queryParams.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="fetchData"
          @current-change="fetchData"
        />
      </template>

      <!-- 按科目分组的标签墙视图 -->
      <div v-else v-loading="tableLoading" class="tag-wall">
        <div v-if="groupedTags.length === 0" class="wall-empty">暂无匹配标签</div>
        <div v-for="group in groupedTags" :key="group.key" class="wall-group">
          <div class="wall-group-header">
            <span class="group-title">{{ group.name }}</span>
            <el-tag size="small" type="info" effect="plain" round>{{ group.items.length }} 个</el-tag>
          </div>
          <div class="wall-group-body">
            <el-tag
              v-for="tag in group.items"
              :key="tag.tagId"
              :type="getTagColor(tag.tagId)"
              effect="light"
              round
              closable
              class="wall-tag-item"
              @click="handleEdit(tag)"
              @close="handleDelete(tag)"
            >
              # {{ tag.tagName }}
            </el-tag>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 新增/编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑标签' : '新增标签'" width="460px">
      <el-form ref="formRef" :model="formData" :rules="rules" label-width="100px">
        <el-form-item label="所属科目" prop="subjectId">
          <el-select v-model="formData.subjectId" placeholder="选择科目（不选为通用标签）" clearable style="width: 100%">
            <el-option
              v-for="subject in subjectList"
              :key="subject.subjectId"
              :label="subject.subjectName"
              :value="subject.subjectId"
            />
          </el-select>
          <div class="form-tip">不选择科目则为通用标签，可在任意科目卡片中使用</div>
        </el-form-item>
        <el-form-item label="标签名称" prop="tagName">
          <el-input v-model="formData.tagName" placeholder="请输入标签名称" maxlength="30" show-word-limit />
          <div v-if="formData.tagName.trim()" class="tag-preview-row">
            <span class="preview-label">效果预览：</span>
            <el-tag :type="getTagColor(formData.tagId)" effect="light" round>
              # {{ formData.tagName.trim() }}
            </el-tag>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="loading" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import type { FormInstance, FormRules } from 'element-plus'
import { getTagPage, createTag, updateTag, deleteTag, getSubjectList } from '@/api/content'
import type { Tag, Subject } from '@/api/types'

const formRef = ref<FormInstance>()
const loading = ref(false)
const tableLoading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const viewMode = ref<'table' | 'wall'>('table')
const tableData = ref<Tag[]>([])
const subjectList = ref<Subject[]>([])
const total = ref(0)

const queryParams = reactive({
  tagName: '' as string,
  subjectId: undefined as number | string | undefined,
  pageNum: 1,
  pageSize: 10
})

const formData = reactive<Tag>({
  tagId: undefined,
  tagName: '',
  subjectId: undefined
})

const rules: FormRules = {
  tagName: [{ required: true, message: '请输入标签名称', trigger: 'blur' }]
}

const getTagColor = (id?: number): '' | 'success' | 'warning' | 'danger' | 'info' => {
  const palette: Array<'' | 'success' | 'warning' | 'danger' | 'info'> = ['', 'success', 'warning', 'info']
  if (!id) return ''
  return palette[id % palette.length]
}

const getSubjectTagType = (subjectId?: number): '' | 'success' | 'warning' | 'danger' | 'info' => {
  const palette: Array<'' | 'success' | 'warning' | 'danger' | 'info'> = ['', 'success', 'warning', 'info', 'danger']
  if (!subjectId) return ''
  return palette[subjectId % palette.length]
}

const groupedTags = computed(() => {
  const map = new Map<string, { key: string; name: string; items: Tag[] }>()
  for (const tag of tableData.value) {
    const key = tag.subjectId ? `s-${tag.subjectId}` : 'global'
    const name = tag.subjectId ? (tag.subjectName || `科目 ${tag.subjectId}`) : '通用标签'
    if (!map.has(key)) {
      map.set(key, { key, name, items: [] })
    }
    map.get(key)!.items.push(tag)
  }
  return Array.from(map.values())
})

const fetchData = async () => {
  tableLoading.value = true
  try {
    const params = {
      tagName: queryParams.tagName || undefined,
      subjectId: queryParams.subjectId as number | undefined,
      pageNum: viewMode.value === 'wall' ? 1 : queryParams.pageNum,
      pageSize: viewMode.value === 'wall' ? 200 : queryParams.pageSize
    }
    const res = await getTagPage(params)
    tableData.value = res.data.records
    total.value = res.data.total
  } catch (error) {
    console.error(error)
  } finally {
    tableLoading.value = false
  }
}

const handleViewModeChange = () => {
  queryParams.pageNum = 1
  fetchData()
}

const handleSearch = () => {
  queryParams.pageNum = 1
  fetchData()
}

const fetchSubjectList = async () => {
  try {
    const res = await getSubjectList()
    subjectList.value = res.data
  } catch (error) {
    console.error(error)
  }
}

const handleReset = () => {
  queryParams.tagName = ''
  queryParams.subjectId = undefined
  queryParams.pageNum = 1
  fetchData()
}

const handleAdd = () => {
  isEdit.value = false
  formData.tagId = undefined
  formData.tagName = ''
  formData.subjectId = undefined
  dialogVisible.value = true
}

const handleEdit = (row: Tag) => {
  isEdit.value = true
  formData.tagId = row.tagId
  formData.tagName = row.tagName
  formData.subjectId = row.subjectId
  dialogVisible.value = true
}

const handleDelete = async (row: Tag) => {
  if (!(await ElMessageBox.confirm('确定删除该标签？删除后关联该标签的卡片将失去此标签关联。', '提示', { type: 'warning' }).catch(() => false))) return
  try {
    await deleteTag(row.tagId!)
    ElMessage.success('删除成功')
    fetchData()
  } catch (error) {
    console.error(error)
  }
}

const handleSubmit = async () => {
  await formRef.value?.validate()
  loading.value = true
  try {
    if (isEdit.value) {
      await updateTag(formData)
      ElMessage.success('更新成功')
    } else {
      await createTag(formData)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchData()
  fetchSubjectList()
})
</script>

<style scoped lang="scss">
.tag-page {
  .tag-card {
    border-radius: 12px;
    border: 1px solid var(--el-border-color-lighter);
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;

    .header-title-group {
      display: flex;
      align-items: center;
      gap: 10px;
    }

    .header-title {
      font-size: 16px;
      font-weight: 600;
      color: var(--el-text-color-primary);
    }

    .header-actions {
      display: flex;
      align-items: center;
      gap: 10px;
    }
  }

  .search-form {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px 0;
    padding: 16px 16px 0;
    margin-bottom: 16px;
    background: var(--el-fill-color-lighter);
    border-radius: 10px;

    .search-input {
      width: 220px;
    }

    .subject-select {
      width: 200px;
    }

    .search-actions {
      margin-left: auto;
    }
  }

  .tag-table {
    width: 100%;
    border-radius: 8px;
    overflow: hidden;

    :deep(.el-table__cell) {
      padding: 12px 0;
    }
  }

  .tag-pill {
    font-weight: 500;
    padding: 0 12px;
  }

  .scope-text {
    font-size: 12px;
    color: var(--el-text-color-secondary);

    &.global {
      color: var(--el-color-primary);
      font-weight: 500;
    }
  }

  .action-btns {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
  }

  .tag-wall {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
    gap: 14px;
  }

  .wall-empty {
    grid-column: 1 / -1;
    text-align: center;
    padding: 40px 0;
    color: var(--el-text-color-placeholder);
  }

  .wall-group {
    border: 1px solid var(--el-border-color-lighter);
    border-radius: 12px;
    padding: 14px 16px;
    background: var(--el-fill-color-lighter);
  }

  .wall-group-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;

    .group-title {
      font-size: 14px;
      font-weight: 600;
      color: var(--el-text-color-primary);
    }
  }

  .wall-group-body {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }

  .wall-tag-item {
    cursor: pointer;
    font-weight: 500;
    transition: transform 0.15s ease;

    &:hover {
      transform: translateY(-1px);
    }
  }

  .el-pagination {
    margin-top: 18px;
    justify-content: flex-end;
  }

  .form-tip {
    font-size: 12px;
    color: var(--el-text-color-secondary);
    margin-top: 4px;
  }

  .tag-preview-row {
    margin-top: 8px;
    display: flex;
    align-items: center;
    gap: 8px;

    .preview-label {
      font-size: 12px;
      color: var(--el-text-color-secondary);
    }
  }
}
</style>
