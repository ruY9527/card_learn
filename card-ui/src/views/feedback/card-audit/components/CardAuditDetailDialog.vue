<template>
  <el-dialog
    :model-value="visible"
    title="卡片详情"
    width="800px"
    @update:model-value="emit('update:visible', $event)"
  >
    <el-descriptions :column="2" border>
      <el-descriptions-item label="卡片ID">{{ currentCard?.cardId }}</el-descriptions-item>
      <el-descriptions-item label="所属科目">{{ currentCard?.subjectName }}</el-descriptions-item>
      <el-descriptions-item label="难度系数">
        <el-tag :type="getDifficultyType(currentCard?.difficultyLevel)">
          {{ getDifficultyLabel(currentCard?.difficultyLevel) }}
        </el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="审批状态">
        <el-tag :type="getStatusTagType(currentCard?.auditStatus)">
          {{ currentCard?.auditStatusText || getStatusLabel(currentCard?.auditStatus) }}
        </el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="提交用户">{{ currentCard?.createUserNickname || '未知用户' }}</el-descriptions-item>
      <el-descriptions-item label="提交时间">{{ currentCard?.createTime }}</el-descriptions-item>
      <el-descriptions-item label="审批人" v-if="currentCard?.auditUserNickname">
        {{ currentCard?.auditUserNickname }}
      </el-descriptions-item>
      <el-descriptions-item label="审批时间" v-if="currentCard?.auditTime">
        {{ currentCard?.auditTime }}
      </el-descriptions-item>
      <el-descriptions-item label="卡片正面" :span="2">
        <div class="content-detail" v-html="renderSafeMarkdown(currentCard?.frontContent || '')"></div>
      </el-descriptions-item>
      <el-descriptions-item label="卡片反面" :span="2">
        <div class="content-detail" v-html="renderSafeMarkdown(currentCard?.backContent || '')"></div>
      </el-descriptions-item>
      <el-descriptions-item label="审批备注" :span="2" v-if="currentCard?.auditRemark">
        {{ currentCard?.auditRemark }}
      </el-descriptions-item>
    </el-descriptions>

    <el-divider v-if="currentCard?.auditStatus === '0'" />
    <el-form v-if="currentCard?.auditStatus === '0'" :model="auditForm" label-width="100px">
      <el-form-item label="审批结果">
        <el-radio-group v-model="auditForm.auditStatus">
          <el-radio value="1">通过</el-radio>
          <el-radio value="2">拒绝</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="审批备注">
        <el-input
          v-model="auditForm.auditRemark"
          type="textarea"
          :rows="3"
          placeholder="填写审批备注（拒绝时建议填写原因）"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="emit('update:visible', false)">关闭</el-button>
      <template v-if="currentCard?.auditStatus === '0'">
        <el-button
          type="danger"
          :loading="auditLoading"
          @click="auditForm.auditStatus = '2'; emit('audit')"
        >拒绝</el-button>
        <el-button
          type="success"
          :loading="auditLoading"
          @click="auditForm.auditStatus = '1'; emit('audit')"
        >通过</el-button>
      </template>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import type { CardAuditVO } from '@/api/types'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'

defineProps<{
  visible: boolean
  auditLoading: boolean
  currentCard: CardAuditVO | null
  auditForm: { auditStatus: string; auditRemark: string }
  getDifficultyType: (level: number | undefined) => string
  getDifficultyLabel: (level: number | undefined) => string
  getStatusTagType: (status: string | undefined) => string
  getStatusLabel: (status: string | undefined) => string
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'audit'): void
}>()
</script>

<style scoped lang="scss">
.content-detail {
  line-height: 1.8;

  strong { font-weight: bold; color: #409eff; }
  em { font-style: italic; }
  code { background-color: #f5f5f5; padding: 2px 6px; border-radius: 4px; font-family: monospace; color: #e96900; }
  h1, h2, h3 { margin: 8px 0; color: var(--text-color-primary, #303133); }
  br { display: block; content: ''; margin-top: 8px; }
}
</style>
