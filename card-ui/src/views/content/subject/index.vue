<template>
  <div class="subject-page">
    <el-card shadow="never" class="subject-card">
      <template #header>
        <div class="card-header">
          <div class="header-title-group">
            <span class="header-title">科目管理</span>
            <el-tag size="small" type="info" effect="plain" round>共 {{ total }} 门</el-tag>
          </div>
          <el-button type="primary" :icon="Plus" @click="handleAdd">新增科目</el-button>
        </div>
      </template>

      <!-- 搜索表单 -->
      <el-form :inline="true" class="search-form">
        <el-form-item label="所属专业">
          <el-select
            v-model="queryParams.majorId"
            placeholder="请选择专业"
            clearable
            class="major-select"
          >
            <el-option
              v-for="item in majorList"
              :key="item.majorId"
              :label="item.majorName"
              :value="item.majorId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="科目名称">
          <el-input
            v-model="queryParams.subjectName"
            placeholder="请输入科目名称"
            clearable
            class="search-input"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item class="search-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="tableData" border stripe v-loading="loading" class="subject-table">
        <el-table-column prop="subjectId" label="ID" width="80" align="center" />
        <el-table-column prop="icon" label="图标" width="88" align="center">
          <template #default="{ row }">
            <div class="icon-cell">
              <el-image
                v-if="row.icon"
                :src="row.icon"
                :preview-src-list="[row.icon]"
                preview-teleported
                class="subject-icon-img"
                fit="cover"
              />
              <div v-else class="subject-icon-placeholder">无</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="subjectName" label="科目名称" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="subject-name-text">{{ row.subjectName }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="majorName" label="所属专业" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag :type="getMajorTagType(row.majorId)" effect="light" round class="major-tag">
              {{ row.majorName || '未分类' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="orderNum" label="排序" width="80" align="center" />
        <el-table-column prop="createTime" label="创建时间" width="180" align="center" />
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
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px">
      <el-form ref="formRef" :model="formData" :rules="rules" label-width="100px">
        <el-form-item label="所属专业" prop="majorId">
          <el-select
            v-model="formData.majorId"
            placeholder="请选择专业"
            style="width: 100%"
          >
            <el-option
              v-for="item in majorList"
              :key="item.majorId"
              :label="item.majorName"
              :value="item.majorId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="科目名称" prop="subjectName">
          <el-input v-model="formData.subjectName" placeholder="请输入科目名称" />
        </el-form-item>
        <el-form-item label="图标" prop="icon">
          <div class="icon-input-row">
            <el-input v-model="formData.icon" placeholder="请输入图标URL（可选）" />
            <el-image
              v-if="formData.icon"
              :src="formData.icon"
              class="dialog-icon-preview"
              fit="cover"
            />
          </div>
        </el-form-item>
        <el-form-item label="排序" prop="orderNum">
          <el-input-number v-model="formData.orderNum" :min="0" :max="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import type { FormInstance, FormRules } from 'element-plus'
import { getSubjectPage, createSubject, updateSubject, deleteSubject, getMajorList } from '@/api/content'
import type { Subject, Major } from '@/api/types'

const formRef = ref<FormInstance>()
const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('新增科目')
const tableData = ref<Subject[]>([])
const majorList = ref<Major[]>([])
const total = ref(0)

// 查询参数
const queryParams = reactive({
  majorId: undefined as number | undefined,
  subjectName: '',
  pageNum: 1,
  pageSize: 10
})

// 表单数据
const formData = reactive<Subject>({
  subjectId: undefined,
  majorId: undefined as number | undefined,
  subjectName: '',
  icon: '',
  orderNum: 0
})

const rules: FormRules = {
  majorId: [{ required: true, message: '请选择专业', trigger: 'change' }],
  subjectName: [{ required: true, message: '请输入科目名称', trigger: 'blur' }]
}

// 获取数据
const fetchData = async () => {
  loading.value = true
  try {
    const res = await getSubjectPage(queryParams)
    tableData.value = res.data.records
    total.value = res.data.total
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

// 获取专业列表（用于下拉选择）
const fetchMajorList = async () => {
  try {
    const res = await getMajorList()
    majorList.value = res.data
  } catch (error) {
    console.error(error)
  }
}

// 查询
const handleSearch = () => {
  queryParams.pageNum = 1
  fetchData()
}

// 重置查询
const handleReset = () => {
  queryParams.majorId = undefined
  queryParams.subjectName = ''
  queryParams.pageNum = 1
  fetchData()
}

// 新增
const handleAdd = () => {
  dialogTitle.value = '新增科目'
  formData.subjectId = undefined
  formData.majorId = undefined
  formData.subjectName = ''
  formData.icon = ''
  formData.orderNum = 0
  dialogVisible.value = true
}

// 编辑
const handleEdit = (row: Subject) => {
  dialogTitle.value = '编辑科目'
  formData.subjectId = row.subjectId
  formData.majorId = row.majorId
  formData.subjectName = row.subjectName
  formData.icon = row.icon || ''
  formData.orderNum = row.orderNum || 0
  dialogVisible.value = true
}

// 删除
const handleDelete = async (row: Subject) => {
  if (!(await ElMessageBox.confirm('确定删除该科目？', '提示', { type: 'warning' }).catch(() => false))) return
  try {
    await deleteSubject(row.subjectId!)
    ElMessage.success('删除成功')
    fetchData()
  } catch (error) {
    console.error(error)
  }
}

// 提交
const handleSubmit = async () => {
  await formRef.value?.validate()
  submitLoading.value = true
  try {
    if (formData.subjectId) {
      await updateSubject(formData)
      ElMessage.success('更新成功')
    } else {
      await createSubject(formData)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error(error)
  } finally {
    submitLoading.value = false
  }
}

const getMajorTagType = (majorId?: number): '' | 'success' | 'warning' | 'info' | 'danger' => {
  const types: Array<'' | 'success' | 'warning' | 'info' | 'danger'> = ['', 'success', 'warning', 'danger', 'info']
  if (!majorId) return 'info'
  return types[majorId % types.length]
}

onMounted(() => {
  fetchData()
  fetchMajorList()
})
</script>

<style scoped lang="scss">
.subject-page {
  .subject-card {
    border-radius: 12px;
    border: 1px solid var(--el-border-color-lighter);
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;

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

    .major-select {
      width: 220px;
    }

    .search-input {
      width: 220px;
    }

    .search-actions {
      margin-left: auto;
    }
  }

  .subject-table {
    width: 100%;
    border-radius: 8px;
    overflow: hidden;

    :deep(.el-table__cell) {
      padding: 12px 0;
    }
  }

  .icon-cell {
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .subject-icon-img {
    width: 42px;
    height: 42px;
    border-radius: 10px;
    border: 1px solid var(--el-border-color-lighter);
    box-shadow: 0 2px 6px rgba(15, 23, 42, 0.08);
    cursor: pointer;
    transition: transform 0.2s ease, box-shadow 0.2s ease;

    &:hover {
      transform: scale(1.08);
      box-shadow: 0 4px 12px rgba(15, 23, 42, 0.14);
    }
  }

  .subject-icon-placeholder {
    width: 42px;
    height: 42px;
    border-radius: 10px;
    border: 1px dashed var(--el-border-color);
    background: var(--el-fill-color-lighter);
    color: var(--el-text-color-secondary);
    font-size: 12px;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .subject-name-text {
    font-weight: 500;
    color: var(--el-text-color-primary);
  }

  .major-tag {
    max-width: 100%;
    white-space: nowrap;
  }

  .action-btns {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
  }

  .icon-input-row {
    display: flex;
    align-items: center;
    gap: 12px;
    width: 100%;
  }

  .dialog-icon-preview {
    width: 40px;
    height: 40px;
    border-radius: 8px;
    border: 1px solid var(--el-border-color-lighter);
    flex-shrink: 0;
  }

  .el-pagination {
    margin-top: 18px;
    justify-content: flex-end;
  }
}
</style>
