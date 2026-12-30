<template>
  <div class="ai-page">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>AI 智能工作站</span>
          <span class="header-tip">粘贴大段 Markdown / 笔记，两阶段抽取原子考点并生成可编辑闪卡</span>
        </div>
      </template>

      <el-form ref="formRef" :model="formData" :rules="rules" label-width="110px">
        <el-row :gutter="16">
          <el-col :span="10">
            <el-form-item label="选择科目" prop="subjectId">
              <el-select v-model="formData.subjectId" placeholder="请选择科目" style="width: 100%">
                <el-option
                  v-for="subject in subjectList"
                  :key="subject.subjectId"
                  :label="subject.subjectName"
                  :value="subject.subjectId"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="7">
            <el-form-item label="生成张数上限">
              <el-input-number v-model="formData.maxCards" :min="1" :max="30" />
            </el-form-item>
          </el-col>
          <el-col :span="7">
            <el-form-item label="解析模式">
              <el-radio-group v-model="formData.mode">
                <el-radio label="LLM">大模型抽取</el-radio>
                <el-radio label="RULE">本地规则</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>

        <el-tabs v-model="sourceTab" style="margin-bottom: 12px">
          <el-tab-pane label="文本 / Markdown 抽卡" name="TEXT">
            <el-form-item label="知识内容" prop="content">
              <el-input
                v-model="formData.content"
                type="textarea"
                :rows="10"
                maxlength="20000"
                show-word-limit
                placeholder="请粘贴大段 Markdown / 笔记 / 教材原文，AI 将先抽取不重复的原子考点，再生成结构化闪卡"
              />
            </el-form-item>
          </el-tab-pane>
          <el-tab-pane label="文章 / 视频 URL 抽卡" name="URL">
            <UrlConvertPanel
              :subject-id="formData.subjectId"
              :max-cards="formData.maxCards"
              :mode="formData.mode"
              @extracted="handleUrlExtracted"
            />
          </el-tab-pane>
        </el-tabs>

        <el-form-item label="入库模式">
          <el-radio-group v-model="formData.saveTarget">
            <el-radio label="PUBLISHED">直接发布到卡片库</el-radio>
            <el-radio label="AUDIT">提交审批（进入待审核列表）</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item>
          <el-button v-if="sourceTab === 'TEXT'" type="primary" :loading="loading" @click="handleConvert">智能解析</el-button>
          <el-button type="success" :loading="saving" :disabled="previewData.length === 0" @click="handleBatchSave">
            批量保存（{{ previewData.length }} 张）
          </el-button>
          <el-button :disabled="previewData.length === 0" @click="previewData = []">清空结果</el-button>
        </el-form-item>
      </el-form>

      <el-divider content-position="left">解析结果（可编辑预览）</el-divider>

      <el-empty v-if="previewData.length === 0" description="暂无解析结果，请先粘贴内容并点击智能解析" />

      <div class="card-list" v-else>
        <el-card v-for="(card, index) in previewData" :key="index" shadow="hover" class="card-item">
          <template #header>
            <div class="card-item-header">
              <div class="card-item-title">
                <span class="index">#{{ index + 1 }}</span>
                <el-tag :type="scoreTagType(card.qualityScore)" size="small" effect="dark">
                  质检 {{ card.qualityScore ?? '-' }} 分
                </el-tag>
                <el-tag
                  v-for="warning in card.warnings || []"
                  :key="warning"
                  type="warning"
                  size="small"
                  class="warning-tag"
                >
                  {{ warning }}
                </el-tag>
              </div>
              <div class="card-item-actions">
                <el-button link type="primary" @click="toggleEdit(card)">
                  {{ card.editing ? '完成编辑' : '编辑' }}
                </el-button>
                <el-button link type="danger" @click="removeCard(index)">剔除</el-button>
              </div>
            </div>
          </template>

          <div v-if="card.editing" class="edit-form">
            <div class="field-label">正面内容（问题）</div>
            <el-input v-model="card.frontContent" type="textarea" :rows="3" />
            <div class="field-label">反面内容（答案 / 解析，支持 Markdown 与 LaTeX）</div>
            <el-input v-model="card.backContent" type="textarea" :rows="6" />
            <div class="edit-row">
              <div>
                <span class="field-label inline">难度：</span>
                <el-rate v-model="card.difficultyLevel" :max="5" />
              </div>
              <div class="tag-input">
                <span class="field-label inline">标签（逗号分隔）：</span>
                <el-input v-model="card.tagsText" placeholder="如：计算机网络, TCP" />
              </div>
            </div>
          </div>

          <div v-else class="preview-area">
            <div class="preview-block">
              <div class="field-label">正面</div>
              <div class="markdown-body" v-html="renderSafeMarkdown(card.frontContent)"></div>
            </div>
            <div class="preview-block">
              <div class="field-label">反面</div>
              <div class="markdown-body" v-html="renderSafeMarkdown(card.backContent)"></div>
            </div>
            <div class="preview-meta">
              <span>难度：</span>
              <el-rate :model-value="card.difficultyLevel" :max="5" disabled />
              <span class="meta-tags">
                <el-tag v-for="tag in parseTags(card.tagsText)" :key="tag" size="small" style="margin-right: 6px">
                  {{ tag }}
                </el-tag>
                <el-tag
                  v-for="res in card.resources || []"
                  :key="res.url"
                  type="success"
                  size="small"
                  effect="plain"
                  style="margin-right: 6px"
                >
                  溯源: {{ res.title || res.url }}
                </el-tag>
              </span>
            </div>
          </div>
        </el-card>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import request from '@/api/request'
import { convertTextV2, batchSaveAiCards } from '@/api/ai'
import type { AiCardDTO } from '@/api/ai'
import type { CardResourceDTO } from '@/api/cardResource'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import UrlConvertPanel from './components/UrlConvertPanel.vue'

interface Subject {
  subjectId: number
  subjectName: string
}

interface EditableCard {
  frontContent: string
  backContent: string
  difficultyLevel: number
  tagsText: string
  qualityScore?: number
  warnings?: string[]
  resources?: CardResourceDTO[]
  editing: boolean
}

const formRef = ref<FormInstance>()
const sourceTab = ref<'TEXT' | 'URL'>('TEXT')
const loading = ref(false)
const saving = ref(false)
const subjectList = ref<Subject[]>([])

const formData = reactive({
  subjectId: undefined as number | undefined,
  content: '',
  maxCards: 15,
  mode: 'LLM' as 'LLM' | 'RULE',
  saveTarget: 'PUBLISHED' as 'PUBLISHED' | 'AUDIT'
})

const rules: FormRules = {
  subjectId: [{ required: true, message: '请选择科目', trigger: 'change' }],
  content: [{ required: true, message: '请输入知识内容', trigger: 'blur' }]
}

const previewData = ref<EditableCard[]>([])

const fetchSubjectList = async () => {
  try {
    const res = await request.get('/subject/list')
    subjectList.value = res.data || []
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

const parseTags = (tagsText: string): string[] => {
  if (!tagsText) return []
  return tagsText
    .split(/[,，、]/)
    .map((tag) => tag.trim())
    .filter((tag) => tag.length > 0)
}

const scoreTagType = (score?: number): 'success' | 'warning' | 'danger' | 'info' => {
  if (score === undefined || score === null) return 'info'
  if (score >= 85) return 'success'
  if (score >= 70) return 'warning'
  return 'danger'
}

const toggleEdit = (card: EditableCard) => {
  card.editing = !card.editing
}

const removeCard = (index: number) => {
  previewData.value.splice(index, 1)
}

const handleConvert = async () => {
  await formRef.value?.validate()
  if (!formData.subjectId) {
    ElMessage.warning('请选择科目')
    return
  }
  loading.value = true
  try {
    const res = await convertTextV2({
      subjectId: formData.subjectId,
      content: formData.content,
      maxCards: formData.maxCards,
      mode: formData.mode
    })
    previewData.value = (res.data || []).map((card: AiCardDTO) => ({
      frontContent: card.frontContent || '',
      backContent: card.backContent || '',
      difficultyLevel: card.difficultyLevel || 3,
      tagsText: (card.tags || []).join(', '),
      qualityScore: card.qualityScore,
      warnings: card.warnings || [],
      resources: card.resources || [],
      editing: false
    }))
    ElMessage.success(`解析成功，生成 ${previewData.value.length} 张卡片`)
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}

const handleUrlExtracted = (payload: { cards: AiCardDTO[]; sourceResource: CardResourceDTO }) => {
  previewData.value = (payload.cards || []).map((card: AiCardDTO) => ({
    frontContent: card.frontContent || '',
    backContent: card.backContent || '',
    difficultyLevel: card.difficultyLevel || 3,
    tagsText: (card.tags || []).join(', '),
    qualityScore: card.qualityScore,
    warnings: card.warnings || [],
    resources: card.resources && card.resources.length ? card.resources : [payload.sourceResource],
    editing: false
  }))
}

const handleBatchSave = async () => {
  if (previewData.value.length === 0) {
    ElMessage.warning('请先解析内容')
    return
  }
  if (!formData.subjectId) {
    ElMessage.warning('请选择科目')
    return
  }
  const invalid = previewData.value.find(
    (card) => !card.frontContent.trim() || !card.backContent.trim()
  )
  if (invalid) {
    ElMessage.warning('存在正面或反面为空的卡片，请补充或剔除后再保存')
    return
  }
  saving.value = true
  try {
    const cards: AiCardDTO[] = previewData.value.map((card) => ({
      frontContent: card.frontContent.trim(),
      backContent: card.backContent.trim(),
      difficultyLevel: card.difficultyLevel,
      tags: parseTags(card.tagsText),
      qualityScore: card.qualityScore,
      warnings: card.warnings || [],
      resources: card.resources || []
    }))
    await batchSaveAiCards(formData.subjectId, cards, formData.saveTarget)
    ElMessage.success(
      formData.saveTarget === 'AUDIT' ? '已提交审批，请在卡片审核中查看' : '批量保存成功，卡片已发布'
    )
    previewData.value = []
    formData.content = ''
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  fetchSubjectList()
})
</script>

<style scoped lang="scss">
.ai-page {
  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;
  }

  .header-tip {
    font-size: 12px;
    color: #909399;
    font-weight: normal;
  }

  .card-list {
    display: flex;
    flex-direction: column;
    gap: 16px;
  }

  .card-item-header {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    gap: 12px;

    .card-item-title {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px;

      .index {
        font-weight: 600;
        color: #303133;
      }

      .warning-tag {
        margin-left: 2px;
      }
    }

    .card-item-actions {
      white-space: nowrap;
    }
  }

  .field-label {
    font-size: 13px;
    color: #606266;
    margin-bottom: 6px;
    font-weight: 500;

    &.inline {
      margin-bottom: 0;
      margin-right: 8px;
    }
  }

  .edit-form {
    .field-label {
      margin-top: 8px;
    }

    .edit-row {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 24px;
      margin-top: 12px;

      .tag-input {
        display: flex;
        align-items: center;
        flex: 1;
        min-width: 280px;
      }
    }
  }

  .preview-area {
    .preview-block {
      margin-bottom: 12px;
    }

    .preview-meta {
      display: flex;
      align-items: center;
      gap: 8px;
      font-size: 13px;
      color: #606266;
    }

    .markdown-body {
      padding: 12px;
      border-radius: 6px;
      background: #fafafa;
      line-height: 1.7;
      word-break: break-word;

      :deep(p) {
        margin: 6px 0;
      }

      :deep(table) {
        border-collapse: collapse;

        th,
        td {
          border: 1px solid #dcdfe6;
          padding: 6px 10px;
        }
      }
    }
  }
}
</style>
