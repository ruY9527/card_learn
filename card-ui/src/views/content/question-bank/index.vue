<template>
  <div class="question-bank-admin">
    <!-- 顶部统计概览 -->
    <div class="stats-grid">
      <div class="stat-card">
        <div class="stat-label">题库总题量</div>
        <div class="stat-value">{{ stats.totalQuestions }}</div>
        <div class="stat-sub">其中真题 {{ stats.realExamQuestions }} 道</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">权威题源字典</div>
        <div class="stat-value accent-blue">{{ stats.totalSources }}</div>
        <div class="stat-sub">统考 / 院校 / 教材 / 教辅</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">已关联知识卡</div>
        <div class="stat-value accent-green">{{ stats.linkedQuestions }}</div>
        <div class="stat-sub">未关联待补全 {{ stats.unlinkedQuestions }} 道</div>
      </div>
      <div class="stat-card clickable" @click="activeTab = 'pending'">
        <div class="stat-label">待审核题卡建议</div>
        <div class="stat-value accent-orange">{{ stats.pendingRelCount }}</div>
        <div class="stat-sub">点击前往批量审核 →</div>
      </div>
    </div>

    <!-- 题库健康度巡检条（v7.4 闭环） -->
    <div v-if="healthReport && (healthReport.missingAnalysisQuestions > 0 || healthReport.orphanRelCount > 0 || healthReport.unlinkedQuestions > 0)" class="health-bar">
      <span class="hb-title">🩺 题库健康度巡检：</span>
      <el-tag size="small" type="warning" effect="light">未关联卡片 {{ healthReport.unlinkedQuestions }} 题</el-tag>
      <el-tag size="small" type="info" effect="light">缺文字解析 {{ healthReport.missingAnalysisQuestions }} 题</el-tag>
      <el-tag v-if="healthReport.orphanRelCount > 0" size="small" type="danger" effect="light">
        孤儿题卡关联 {{ healthReport.orphanRelCount }} 条
      </el-tag>
      <el-button
        v-if="healthReport.orphanRelCount > 0"
        size="small"
        type="danger"
        plain
        :loading="cleaningOrphans"
        @click="handleCleanOrphans"
      >
        一键清理孤儿关联
      </el-button>
    </div>

    <el-card shadow="never" class="main-panel">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <!-- ==================== Tab 1: 统一题库管理 ==================== -->
        <el-tab-pane label="统一题库管理" name="questions">
          <div class="filter-bar">
            <el-select v-model="qQuery.subjectId" placeholder="全部科目" clearable style="width: 150px" @change="handleSearchQuestions">
              <el-option v-for="s in subjectList" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
            <el-select v-model="qQuery.sourceType" placeholder="题源类型" clearable style="width: 130px" @change="handleSearchQuestions">
              <el-option v-for="opt in SOURCE_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
            <el-select v-model="qQuery.sourceId" placeholder="具体题源" clearable filterable style="width: 210px" @change="handleSearchQuestions">
              <el-option v-for="src in sourceList" :key="src.sourceId" :label="src.sourceName" :value="src.sourceId" />
            </el-select>
            <el-select v-model="qQuery.questionType" placeholder="题型" clearable style="width: 120px" @change="handleSearchQuestions">
              <el-option v-for="opt in QUESTION_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
            <el-input
              v-model="qQuery.keyword"
              placeholder="搜索题干 / 出处 / 解析"
              clearable
              style="width: 220px"
              @keyup.enter="handleSearchQuestions"
              @clear="handleSearchQuestions"
            />
            <el-checkbox v-model="qQuery.onlyUnlinked" @change="handleSearchQuestions">仅看未关联卡片</el-checkbox>
            <el-tag v-if="qQuery.cardId" closable type="primary" @close="clearCardFilter">
              限定卡片 #{{ qQuery.cardId }}
            </el-tag>
            <el-tag v-if="qQuery.materialId" closable type="warning" @close="clearMaterialFilter">
              限定材料 #{{ qQuery.materialId }}
            </el-tag>
            <div class="filter-spacer" />
            <el-button @click="resetQuestionQuery">重置</el-button>
            <el-button type="warning" plain :loading="batchSuggesting" @click="handleBatchSuggestUnlinked">
              一键全库推卡
            </el-button>
            <el-button type="success" plain @click="importDialogVisible = true">批量导题</el-button>
            <el-button type="primary" :icon="Plus" @click="openCreateQuestion">新增题目</el-button>
          </div>

          <el-table v-loading="qLoading" :data="questionList" border stripe class="data-table">
            <el-table-column prop="questionId" label="ID" width="72" align="center" />
            <el-table-column label="题干与来源溯源" min-width="340">
              <template #default="{ row }">
                <div class="stem-cell">
                  <div class="stem-badges">
                    <el-tag size="small" effect="plain" round>{{ row.subjectName || '未分类' }}</el-tag>
                    <el-tag size="small" type="info" effect="light">{{ getQuestionTypeLabel(row.questionType) }}</el-tag>
                    <el-tag
                      v-if="row.sourceName || row.sourceType"
                      size="small"
                      :type="getSourceTypeMeta(row.sourceType).tagType"
                      effect="light"
                    >
                      {{ formatSourceBadge(row) }}
                    </el-tag>
                    <el-tag v-if="row.materialTitle" size="small" type="warning" effect="plain">
                      案例：{{ row.materialTitle }}
                    </el-tag>
                    <el-tag v-if="row.parentQuestionId" size="small" type="success" effect="plain">
                      变式 · 母题#{{ row.parentQuestionId }}
                    </el-tag>
                  </div>
                  <div class="stem-text clickable-stem" title="点击快速预览题目详情" @click="openPreviewQuestion(row)">
                    {{ stripText(row.stem, 120) }}
                  </div>
                  <div v-if="row.sourceDetail && row.originalQuestionNo" class="stem-sub">
                    出处定位：{{ row.sourceDetail }}
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="关联知识卡片（双向语义）" min-width="260">
              <template #default="{ row }">
                <div v-if="row.cardLinks && row.cardLinks.length > 0" class="link-chip-list">
                  <el-tooltip
                    v-for="link in row.cardLinks.slice(0, 3)"
                    :key="`${link.cardId}-${link.optionKey || ''}`"
                    :content="`${getRelationRoleMeta(link.relationRole).label}${link.optionKey ? `[选项${link.optionKey}]` : ''}：${link.cardFront || ''} ${link.relationNote ? '（' + link.relationNote + '）' : ''}`"
                    placement="top"
                  >
                    <el-tag
                      size="small"
                      :type="getRelationRoleMeta(link.relationRole).tagType"
                      :effect="link.auditStatus === 'PENDING' ? 'plain' : 'light'"
                      class="link-tag"
                    >
                      {{ getRelationRoleMeta(link.relationRole).label }} · {{ stripText(link.cardFront || `#${link.cardId}`, 16) }}
                    </el-tag>
                  </el-tooltip>
                  <el-tag v-if="row.cardLinks.length > 3" size="small" type="info" effect="plain">
                    +{{ row.cardLinks.length - 3 }}
                  </el-tag>
                </div>
                <span v-else class="muted-text">暂未关联卡片</span>
              </template>
            </el-table-column>
            <el-table-column label="难度" width="76" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="row.difficultyLevel >= 4 ? 'danger' : row.difficultyLevel >= 3 ? 'warning' : 'success'" round>
                  {{ row.difficultyLevel }}级
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="作答/正确率" width="118" align="center">
              <template #default="{ row }">
                <div class="acc-cell">
                  <span>{{ row.attemptCount || 0 }} 次</span>
                  <span class="acc-rate">{{ row.attemptCount ? `${Number(row.accuracyRate || 0).toFixed(0)}%` : '—' }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="154" align="center" fixed="right">
              <template #default="{ row }">
                <div class="row-actions">
                  <el-button size="small" type="primary" plain @click="openEditQuestion(row)">编辑</el-button>
                  <el-dropdown trigger="click" @command="(cmd: string) => handleRowCommand(cmd, row)">
                    <el-button size="small" plain>更多 ▾</el-button>
                    <template #dropdown>
                      <el-dropdown-menu>
                        <el-dropdown-item command="preview">快速预览</el-dropdown-item>
                        <el-dropdown-item command="variant">创建变式题</el-dropdown-item>
                        <el-dropdown-item command="suggest">智能推卡</el-dropdown-item>
                        <el-dropdown-item command="ai-card">AI 生成知识卡</el-dropdown-item>
                        <el-dropdown-item command="delete" divided>
                          <span style="color: var(--el-color-danger)">删除题目</span>
                        </el-dropdown-item>
                      </el-dropdown-menu>
                    </template>
                  </el-dropdown>
                </div>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="qQuery.pageNum"
              v-model:page-size="qQuery.pageSize"
              :total="qTotal"
              :page-sizes="[10, 15, 30, 50]"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="fetchQuestions"
              @current-change="fetchQuestions"
            />
          </div>
        </el-tab-pane>

        <!-- ==================== Tab 2: 题源字典管理 ==================== -->
        <el-tab-pane label="题源字典管理" name="sources">
          <div class="filter-bar">
            <el-select v-model="sourceFilter.sourceType" placeholder="全部题源类型" clearable style="width: 150px" @change="fetchSources">
              <el-option v-for="opt in SOURCE_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
            <el-select v-model="sourceFilter.subjectId" placeholder="全部科目" clearable style="width: 160px" @change="fetchSources">
              <el-option v-for="s in subjectList" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
            <el-input
              v-model="sourceFilter.keyword"
              placeholder="搜索题源名称 / 机构 / 版本"
              clearable
              style="width: 240px"
              @keyup.enter="fetchSources"
              @clear="fetchSources"
            />
            <div class="filter-spacer" />
            <el-button type="primary" :icon="Plus" @click="openCreateSource">新增题源</el-button>
          </div>

          <el-table v-loading="sLoading" :data="sourceList" border stripe class="data-table">
            <el-table-column prop="sourceId" label="ID" width="68" align="center" />
            <el-table-column label="题源名称" min-width="240">
              <template #default="{ row }">
                <div class="source-name-cell">
                  <span class="source-title">{{ row.sourceName }}</span>
                  <span v-if="row.description" class="source-desc">{{ row.description }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="题源类型" width="118" align="center">
              <template #default="{ row }">
                <el-tag :type="getSourceTypeMeta(row.sourceType).tagType" size="small" effect="light">
                  {{ getSourceTypeMeta(row.sourceType).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="科目/年份" width="150" align="center">
              <template #default="{ row }">
                <span>{{ row.subjectName || '跨科/通用' }}</span>
                <el-tag v-if="row.examYear" size="small" effect="plain" style="margin-left: 6px">{{ row.examYear }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="出题机构 / 版本" min-width="170">
              <template #default="{ row }">
                <div>{{ row.organization || '—' }}</div>
                <div v-if="row.editionOrRegion" class="muted-text">{{ row.editionOrRegion }}</div>
              </template>
            </el-table-column>
            <el-table-column label="权威度" width="128" align="center">
              <template #default="{ row }">
                <el-rate :model-value="row.authorityLevel" disabled size="small" />
              </template>
            </el-table-column>
            <el-table-column label="收录题数" width="96" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="filterQuestionsBySource(row.sourceId)">
                  {{ row.questionCount || 0 }} 道
                </el-button>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" align="center" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" plain @click="openEditSource(row)">编辑</el-button>
                <el-button size="small" type="danger" plain @click="handleDeleteSource(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- ==================== Tab 3: 题卡关联审核队列 ==================== -->
        <el-tab-pane name="pending">
          <template #label>
            <span>题卡关联审核</span>
            <el-badge v-if="stats.pendingRelCount > 0" :value="stats.pendingRelCount" type="warning" style="margin-left: 6px" />
          </template>

          <div class="filter-bar">
            <span class="muted-text">展示智能推荐或用户提交的待审核题卡关联，确认通过后将在学习端双向展示。</span>
            <div class="filter-spacer" />
            <el-button
              type="success"
              :disabled="selectedRelIds.length === 0"
              @click="handleBatchAudit('APPROVED')"
            >
              批量通过 ({{ selectedRelIds.length }})
            </el-button>
            <el-button
              type="danger"
              plain
              :disabled="selectedRelIds.length === 0"
              @click="handleBatchAudit('REJECTED')"
            >
              批量驳回
            </el-button>
          </div>

          <el-table
            v-loading="pLoading"
            :data="pendingList"
            border
            stripe
            class="data-table"
            @selection-change="handlePendingSelection"
          >
            <el-table-column type="selection" width="46" align="center" />
            <el-table-column label="题目题干" min-width="260">
              <template #default="{ row }">
                <div class="stem-text">#{{ row.questionId }} {{ stripText(row.questionStem || '', 90) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="建议关联知识卡" min-width="240">
              <template #default="{ row }">
                <div class="stem-text">#{{ row.cardId }} {{ stripText(row.cardFront || '', 80) }}</div>
                <div class="muted-text">{{ row.subjectName || '' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="角色 / 置信度" width="150" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="getRelationRoleMeta(row.relationRole).tagType">
                  {{ getRelationRoleMeta(row.relationRole).label }}
                </el-tag>
                <div class="muted-text" style="margin-top: 4px">
                  权重 {{ Number(row.weight || 0).toFixed(2) }}
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="relationNote" label="推荐理由" min-width="180" show-overflow-tooltip />
            <el-table-column label="操作" width="156" align="center">
              <template #default="{ row }">
                <el-button size="small" type="success" plain @click="handleSingleAudit(row.relId!, 'APPROVED')">通过</el-button>
                <el-button size="small" type="danger" plain @click="handleSingleAudit(row.relId!, 'REJECTED')">驳回</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="pendingPage"
              :page-size="15"
              :total="pendingTotal"
              layout="total, prev, pager, next"
              @current-change="fetchPendingRelations"
            />
          </div>
        </el-tab-pane>

        <!-- ==================== Tab 4: 共享材料 / 病例库 ==================== -->
        <el-tab-pane label="共享材料与病例库" name="materials">
          <div class="filter-bar">
            <span class="muted-text">管理 308 临床病例、408 系统场景与共享阅读材料，支持一材料挂载多道子题。</span>
            <div class="filter-spacer" />
            <el-button type="primary" :icon="Plus" @click="openCreateMaterial">新增共享材料</el-button>
          </div>

          <el-table :data="materialList" border stripe class="data-table">
            <el-table-column prop="materialId" label="ID" width="72" align="center" />
            <el-table-column prop="title" label="材料/病例标题" min-width="240" show-overflow-tooltip />
            <el-table-column label="类型" width="110" align="center">
              <template #default="{ row }">
                <el-tag size="small" type="warning" effect="light">
                  {{ materialTypeLabel(row.materialType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="所属科目" width="130" align="center">
              <template #default="{ row }">{{ row.subjectName || '通用' }}</template>
            </el-table-column>
            <el-table-column label="关联子题" width="100" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="filterQuestionsByMaterial(row.materialId)">
                  {{ row.questionCount || 0 }} 题
                </el-button>
              </template>
            </el-table-column>
            <el-table-column label="内容摘要" min-width="260" show-overflow-tooltip>
              <template #default="{ row }">{{ stripText(row.materialContent, 85) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="150" align="center" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" plain @click="openEditMaterial(row)">编辑</el-button>
                <el-button size="small" type="danger" plain @click="handleDeleteMaterial(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- ==================== 题目新增/编辑弹窗（含题卡双向绑定） ==================== -->
    <el-dialog
      v-model="qDialogVisible"
      :title="editingQuestionId ? `编辑题目 #${editingQuestionId}` : '新增统一题库题目'"
      width="860px"
      top="4vh"
      destroy-on-close
    >
      <el-form :model="qForm" label-width="96px" class="q-form">
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="所属科目" required>
              <el-select v-model="qForm.subjectId" placeholder="选择科目" style="width: 100%" @change="handleFormSubjectChange">
                <el-option v-for="s in subjectList" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="题目类型" required>
              <el-select v-model="qForm.questionType" style="width: 100%" @change="handleQuestionTypeChange">
                <el-option v-for="opt in QUESTION_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="难度等级">
              <el-rate v-model="qForm.difficultyLevel" :max="5" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="10">
            <el-form-item label="题目来源">
              <el-select v-model="qForm.sourceId" placeholder="选择真题/教材/教辅来源" clearable filterable style="width: 100%">
                <el-option
                  v-for="src in sourceList"
                  :key="src.sourceId"
                  :label="`[${getSourceTypeMeta(src.sourceType).label}] ${src.sourceName}`"
                  :value="src.sourceId"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="原题年份">
              <el-input-number v-model="qForm.sourceYear" :min="1990" :max="2035" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="原卷题号">
              <el-input v-model="qForm.originalQuestionNo" placeholder="如：第12题 / 41(2)" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="14">
            <el-form-item label="精确出处">
              <el-input v-model="qForm.sourceDetail" placeholder="如：2024年408统考真题·数据结构第12题 / 王道第3章P88" />
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="共享材料">
              <el-select v-model="qForm.materialId" placeholder="案例题/阅读题可选共享题干" clearable filterable style="width: 100%">
                <el-option v-for="m in materialList" :key="m.materialId" :label="m.title" :value="m.materialId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="10">
            <el-form-item label="关联母题ID">
              <el-input-number v-model="qForm.parentQuestionId" :min="1" controls-position="right" placeholder="变式题可填母题ID" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="变式类型">
              <el-select v-model="qForm.variationType" style="width: 100%">
                <el-option v-for="v in VARIATION_TYPE_OPTIONS" :key="v.value" :label="v.label" :value="v.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="4" style="display: flex; align-items: center; justify-content: flex-end; padding-bottom: 18px">
            <el-switch v-model="qFormPreview" size="small" inline-prompt active-text="预览" inactive-text="编辑" />
          </el-col>
        </el-row>

        <el-form-item label="题干内容" required>
          <div style="width: 100%">
            <el-input v-model="qForm.stem" type="textarea" :rows="3" placeholder="支持 Markdown 与 LaTeX 公式（$...$）" />
            <div v-if="qFormPreview && qForm.stem" class="q-live-preview markdown-body" v-html="renderSafeMarkdown(qForm.stem)" />
          </div>
        </el-form-item>

        <!-- 客观题选项编辑器 -->
        <el-form-item v-if="qForm.questionType === 'SINGLE' || qForm.questionType === 'MULTIPLE'" label="选项设置">
          <div class="options-editor">
            <div v-for="(opt, idx) in qForm.options" :key="idx" class="option-row">
              <el-input v-model="opt.key" style="width: 64px" placeholder="A" />
              <el-input v-model="opt.text" style="flex: 1" placeholder="输入选项内容" />
              <el-button type="danger" text @click="removeOption(idx)">移除</el-button>
            </div>
            <el-button size="small" plain :icon="Plus" @click="addOption">添加选项</el-button>
          </div>
        </el-form-item>

        <el-form-item label="参考答案" required>
          <el-input
            v-model="qForm.answer"
            :placeholder="qForm.questionType === 'MULTIPLE' ? '多选用逗号分隔，如：A,C,D' : qForm.questionType === 'JUDGE' ? '填 正确 或 错误' : '输入标准答案（填空多解用 || 分隔）'"
          />
        </el-form-item>

        <el-form-item label="详细解析">
          <div style="width: 100%">
            <el-input v-model="qForm.analysis" type="textarea" :rows="3" placeholder="考点拆解、逐项排错与解题思路（支持 Markdown / LaTeX）" />
            <div v-if="qFormPreview && qForm.analysis" class="q-live-preview analysis markdown-body" v-html="renderSafeMarkdown(qForm.analysis)" />
          </div>
        </el-form-item>

        <!-- 题卡 M:N 语义关联区 -->
        <el-divider content-position="left">关联知识卡片（支持一题多卡 + 角色语义）</el-divider>

        <div class="card-linker-box">
          <div class="card-linker-toolbar">
            <el-select
              v-model="pickerCardId"
              filterable
              remote
              clearable
              placeholder="输入关键词搜索要关联的知识卡片"
              :remote-method="searchCardsForPicker"
              :loading="cardSearchLoading"
              style="flex: 1"
            >
              <el-option
                v-for="c in cardSearchOptions"
                :key="c.cardId"
                :label="`#${c.cardId} [${c.subjectName || ''}] ${stripText(c.frontContent, 42)}`"
                :value="c.cardId"
              />
            </el-select>
            <el-select v-model="pickerRole" style="width: 130px">
              <el-option v-for="r in RELATION_ROLE_OPTIONS" :key="r.value" :label="r.label" :value="r.value" />
            </el-select>
            <el-input v-model="pickerOptionKey" placeholder="选项(如B)" style="width: 96px" />
            <el-button type="primary" plain @click="appendSelectedCardLink">添加关联</el-button>
            <el-button
              v-if="editingQuestionId"
              type="warning"
              plain
              :loading="suggestingInDialog"
              @click="handleSuggestInsideDialog"
            >
              智能推荐卡片
            </el-button>
          </div>

          <div v-if="qFormLinks.length === 0" class="empty-links-tip">
            暂无关联卡片，可搜索添加或在保存后点击「智能推荐卡片」自动匹配。
          </div>
          <div v-else class="linked-card-rows">
            <div v-for="(lk, idx) in qFormLinks" :key="`${lk.cardId}-${idx}`" class="linked-card-row">
              <el-tag :type="getRelationRoleMeta(lk.relationRole).tagType" size="small">
                {{ getRelationRoleMeta(lk.relationRole).label }}
              </el-tag>
              <span class="linked-card-title">#{{ lk.cardId }} {{ stripText(lk.cardFront || '知识卡片', 44) }}</span>
              <el-select v-model="lk.relationRole" size="small" style="width: 112px">
                <el-option v-for="r in RELATION_ROLE_OPTIONS" :key="r.value" :label="r.label" :value="r.value" />
              </el-select>
              <el-input v-model="lk.optionKey" size="small" placeholder="选项" style="width: 68px" />
              <el-input v-model="lk.relationNote" size="small" placeholder="考点映射说明（选填）" style="width: 180px" />
              <el-button type="danger" text size="small" @click="qFormLinks.splice(idx, 1)">移除</el-button>
            </div>
          </div>
        </div>
      </el-form>

      <template #footer>
        <el-button @click="qDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="qSaving" @click="submitQuestionForm">保存题目</el-button>
      </template>
    </el-dialog>

    <!-- ==================== 题源新增/编辑弹窗 ==================== -->
    <el-dialog
      v-model="sDialogVisible"
      :title="editingSourceId ? `编辑题源 #${editingSourceId}` : '新增题目来源'"
      width="580px"
      destroy-on-close
    >
      <el-form :model="sForm" label-width="96px">
        <el-form-item label="题源类型" required>
          <el-select v-model="sForm.sourceType" style="width: 100%">
            <el-option v-for="opt in SOURCE_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="题源名称" required>
          <el-input v-model="sForm.sourceName" placeholder="如：2024年全国硕士研究生招生考试408真题" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="所属科目">
              <el-select v-model="sForm.subjectId" placeholder="跨科可留空" clearable style="width: 100%">
                <el-option v-for="s in subjectList" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="年份">
              <el-input-number v-model="sForm.examYear" :min="1990" :max="2035" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="出题机构">
              <el-input v-model="sForm.organization" placeholder="如：教育部考试院 / 人民卫生出版社" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="版本/地区">
              <el-input v-model="sForm.editionOrRegion" placeholder="如：全国统考 / 第7版" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="权威度">
          <el-rate v-model="sForm.authorityLevel" :max="5" show-text :texts="['一般', '参考', '常用', '推荐', '官方权威']" />
        </el-form-item>
        <el-form-item label="参考链接">
          <el-input v-model="sForm.referenceUrl" placeholder="选填，官方大纲或真题勘误页 URL" />
        </el-form-item>
        <el-form-item label="题源说明">
          <el-input v-model="sForm.description" type="textarea" :rows="2" placeholder="简述该题源适用范围与特点" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="sDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="sSaving" @click="submitSourceForm">保存题源</el-button>
      </template>
    </el-dialog>

    <!-- ==================== 共享材料/病例新增/编辑弹窗 ==================== -->
    <el-dialog
      v-model="mDialogVisible"
      :title="editingMaterialId ? `编辑共享材料 #${editingMaterialId}` : '新增共享材料/临床病例'"
      width="680px"
      destroy-on-close
    >
      <el-form :model="mForm" label-width="92px">
        <el-form-item label="材料标题" required>
          <el-input v-model="mForm.title" placeholder="如：308临床病例：急性心肌梗死合并心律失常" />
        </el-form-item>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="材料类型">
              <el-select v-model="mForm.materialType" style="width: 100%">
                <el-option v-for="mt in MATERIAL_TYPE_OPTIONS" :key="mt.value" :label="mt.label" :value="mt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属科目">
              <el-select v-model="mForm.subjectId" placeholder="选择科目" clearable style="width: 100%">
                <el-option v-for="s in subjectList" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="关联题源">
          <el-select v-model="mForm.sourceId" placeholder="可选关联题源" clearable filterable style="width: 100%">
            <el-option v-for="src in sourceList" :key="src.sourceId" :label="src.sourceName" :value="src.sourceId" />
          </el-select>
        </el-form-item>
        <el-form-item label="材料正文" required>
          <el-input v-model="mForm.materialContent" type="textarea" :rows="6" placeholder="支持 Markdown 与 LaTeX，将作为所有挂载子题的共享背景展示" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="mDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="mSaving" @click="submitMaterialForm">保存材料</el-button>
      </template>
    </el-dialog>

    <!-- ==================== 批量导题向导 ==================== -->
    <QuestionBatchImportDialog
      v-model="importDialogVisible"
      :subject-list="subjectList"
      :source-list="sourceList"
      @imported="handleAfterBatchImport"
    />

    <!-- 题目快速预览抽屉 -->
    <QuestionPreviewDrawer
      v-model="previewDrawerVisible"
      :question="previewQuestion"
      @edit="(q) => { previewDrawerVisible = false; openEditQuestion(q) }"
      @variant="(q) => { previewDrawerVisible = false; openCreateVariant(q) }"
      @suggest="(q) => handleQuickSuggest(q)"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getSubjectList, getCardPage } from '@/api/content'
import type { Subject, Card } from '@/api/types'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import QuestionBatchImportDialog from './components/QuestionBatchImportDialog.vue'
import QuestionPreviewDrawer from './components/QuestionPreviewDrawer.vue'
import {
  SOURCE_TYPE_OPTIONS,
  QUESTION_TYPE_OPTIONS,
  RELATION_ROLE_OPTIONS,
  VARIATION_TYPE_OPTIONS,
  MATERIAL_TYPE_OPTIONS,
  getSourceTypeMeta,
  getQuestionTypeLabel,
  getRelationRoleMeta,
  formatSourceBadge,
  getAdminQuestionBankStats,
  getAdminQuestionBankHealth,
  cleanAdminOrphanRelations,
  listAdminSources,
  createAdminSource,
  updateAdminSource,
  deleteAdminSource,
  listAdminMaterials,
  createAdminMaterial,
  updateAdminMaterial,
  deleteAdminMaterial,
  pageAdminQuestions,
  getAdminQuestionDetail,
  createAdminQuestion,
  updateAdminQuestion,
  deleteAdminQuestion,
  suggestAdminQuestionCards,
  batchSuggestAdminUnlinked,
  generateAdminCardFromQuestion,
  pageAdminPendingRelations,
  batchAuditAdminRelations
} from '@/api/questionBank'
import type {
  QuestionBankStatsVO,
  QuestionBankHealthVO,
  QuestionSourceVO,
  QuestionSourceSavePayload,
  QuestionMaterialVO,
  QuestionMaterialSavePayload,
  QuestionVO,
  QuestionSavePayload,
  QuestionQueryParams,
  QuestionCardLinkVO,
  RelationRole,
  QuestionOptionItem
} from '@/api/questionBank'

const route = useRoute()
const router = useRouter()

const activeTab = ref<'questions' | 'sources' | 'pending' | 'materials'>('questions')
const importDialogVisible = ref(false)
const previewDrawerVisible = ref(false)
const previewQuestion = ref<QuestionVO | null>(null)

const openPreviewQuestion = async (row: QuestionVO) => {
  previewQuestion.value = row
  previewDrawerVisible.value = true
  try {
    const res = await getAdminQuestionDetail(row.questionId)
    if (res.data) {
      previewQuestion.value = res.data
    }
  } catch {
    // 降级继续展示列表行已有数据
  }
}

const handleRowCommand = (cmd: string, row: QuestionVO) => {
  if (cmd === 'preview') openPreviewQuestion(row)
  else if (cmd === 'variant') openCreateVariant(row)
  else if (cmd === 'suggest') handleQuickSuggest(row)
  else if (cmd === 'ai-card') handleAiGenCardFromQ(row)
  else if (cmd === 'delete') handleDeleteQuestion(row)
}
const batchSuggesting = ref(false)
const healthReport = ref<QuestionBankHealthVO | null>(null)
const cleaningOrphans = ref(false)

const fetchHealth = async () => {
  try {
    const res = await getAdminQuestionBankHealth()
    healthReport.value = res.data || null
  } catch {
    healthReport.value = null
  }
}

const handleCleanOrphans = async () => {
  cleaningOrphans.value = true
  try {
    const res = await cleanAdminOrphanRelations()
    ElMessage.success(`已清理 ${res.data || 0} 条孤儿题卡关联`)
    await Promise.all([fetchHealth(), fetchStats()])
  } finally {
    cleaningOrphans.value = false
  }
}
const qFormPreview = ref(false)
const mDialogVisible = ref(false)
const mSaving = ref(false)
const editingMaterialId = ref<number | null>(null)
const mForm = reactive<QuestionMaterialSavePayload>({
  subjectId: null,
  sourceId: null,
  title: '',
  materialType: 'CLINICAL_CASE',
  materialContent: ''
})
const subjectList = ref<Subject[]>([])
const sourceList = ref<QuestionSourceVO[]>([])
const materialList = ref<QuestionMaterialVO[]>([])

const stats = reactive<QuestionBankStatsVO>({
  totalQuestions: 0,
  totalSources: 0,
  linkedQuestions: 0,
  unlinkedQuestions: 0,
  pendingRelCount: 0,
  realExamQuestions: 0,
  userAttemptedCount: 0,
  userWrongCount: 0,
  userFavoritedCount: 0
})

// ===== 题目列表状态 =====
const qLoading = ref(false)
const questionList = ref<QuestionVO[]>([])
const qTotal = ref(0)
const qQuery = reactive<QuestionQueryParams>({
  subjectId: undefined,
  sourceId: undefined,
  sourceType: undefined,
  questionType: undefined,
  cardId: undefined,
  keyword: '',
  onlyUnlinked: false,
  pageNum: 1,
  pageSize: 15
})

// ===== 题源列表状态 =====
const sLoading = ref(false)
const sourceFilter = reactive<{ sourceType?: string; subjectId?: number | null; keyword?: string }>({
  sourceType: undefined,
  subjectId: undefined,
  keyword: ''
})

// ===== 待审队列状态 =====
const pLoading = ref(false)
const pendingList = ref<QuestionCardLinkVO[]>([])
const pendingTotal = ref(0)
const pendingPage = ref(1)
const selectedRelIds = ref<number[]>([])

// ===== 题目编辑弹窗 =====
const qDialogVisible = ref(false)
const qSaving = ref(false)
const editingQuestionId = ref<number | null>(null)
const qForm = reactive<QuestionSavePayload>({
  subjectId: null,
  questionType: 'SINGLE',
  sourceId: null,
  sourceYear: new Date().getFullYear(),
  sourceDetail: '',
  originalQuestionNo: '',
  materialId: null,
  stem: '',
  options: [
    { key: 'A', text: '' },
    { key: 'B', text: '' },
    { key: 'C', text: '' },
    { key: 'D', text: '' }
  ],
  answer: '',
  analysis: '',
  difficultyLevel: 3,
  examFrequency: 1,
  status: '0'
})

interface EditableCardLink {
  cardId: number
  cardFront: string
  relationRole: RelationRole
  optionKey: string
  relationNote: string
  weight?: number
  linkSource?: string
}
const qFormLinks = ref<EditableCardLink[]>([])
const pickerCardId = ref<number | null>(null)
const pickerRole = ref<RelationRole>('PRIMARY')
const pickerOptionKey = ref('')
const cardSearchLoading = ref(false)
const cardSearchOptions = ref<Card[]>([])
const suggestingInDialog = ref(false)

// ===== 题源编辑弹窗 =====
const sDialogVisible = ref(false)
const sSaving = ref(false)
const editingSourceId = ref<number | null>(null)
const sForm = reactive<QuestionSourceSavePayload>({
  sourceType: 'UNIFIED_EXAM',
  stageCode: 'KAOYAN',
  subjectId: null,
  sourceName: '',
  examYear: new Date().getFullYear(),
  organization: '',
  editionOrRegion: '',
  authorityLevel: 5,
  referenceUrl: '',
  description: '',
  status: '0'
})

const stripText = (text?: string, maxLen = 90) => {
  if (!text) return ''
  const plain = text.replace(/[#*`>$\n\r]/g, ' ').replace(/\s+/g, ' ').trim()
  return plain.length > maxLen ? `${plain.slice(0, maxLen)}…` : plain
}

const fetchStats = async () => {
  try {
    const res = await getAdminQuestionBankStats()
    if (res.data) Object.assign(stats, res.data)
  } catch {
    // ignore
  }
}

const fetchSubjects = async () => {
  try {
    const res = await getSubjectList()
    subjectList.value = res.data || []
  } catch {
    subjectList.value = []
  }
}

const fetchSources = async () => {
  sLoading.value = true
  try {
    const res = await listAdminSources({
      subjectId: sourceFilter.subjectId || undefined,
      sourceType: sourceFilter.sourceType || undefined,
      keyword: sourceFilter.keyword || undefined
    })
    sourceList.value = res.data || []
  } finally {
    sLoading.value = false
  }
}

const fetchMaterials = async () => {
  try {
    const res = await listAdminMaterials()
    materialList.value = res.data || []
  } catch {
    materialList.value = []
  }
}

const fetchQuestions = async () => {
  qLoading.value = true
  try {
    const res = await pageAdminQuestions({
      ...qQuery,
      onlyUnlinked: qQuery.onlyUnlinked ? true : undefined
    })
    questionList.value = res.data?.records || []
    qTotal.value = res.data?.total || 0
  } finally {
    qLoading.value = false
  }
}

const fetchPendingRelations = async () => {
  pLoading.value = true
  try {
    const res = await pageAdminPendingRelations(pendingPage.value, 15)
    pendingList.value = res.data?.records || []
    pendingTotal.value = res.data?.total || 0
    selectedRelIds.value = []
  } finally {
    pLoading.value = false
  }
}

const handleTabChange = (tab: string | number) => {
  if (tab === 'sources') fetchSources()
  if (tab === 'pending') fetchPendingRelations()
  if (tab === 'materials') fetchMaterials()
  if (tab === 'questions') fetchQuestions()
}

const materialTypeLabel = (type?: string) => {
  return MATERIAL_TYPE_OPTIONS.find((m) => m.value === type)?.label || type || '材料'
}

const clearMaterialFilter = () => {
  qQuery.materialId = undefined
  handleSearchQuestions()
}

const filterQuestionsByMaterial = (materialId: number) => {
  qQuery.materialId = materialId
  qQuery.pageNum = 1
  activeTab.value = 'questions'
  fetchQuestions()
}

const openCreateMaterial = () => {
  editingMaterialId.value = null
  Object.assign(mForm, {
    subjectId: subjectList.value[0]?.subjectId || null,
    sourceId: null,
    title: '',
    materialType: 'CLINICAL_CASE',
    materialContent: ''
  })
  mDialogVisible.value = true
}

const openEditMaterial = (row: QuestionMaterialVO) => {
  editingMaterialId.value = row.materialId
  Object.assign(mForm, {
    subjectId: row.subjectId || null,
    sourceId: row.sourceId || null,
    title: row.title,
    materialType: (row.materialType as QuestionMaterialSavePayload['materialType']) || 'CLINICAL_CASE',
    materialContent: row.materialContent
  })
  mDialogVisible.value = true
}

const submitMaterialForm = async () => {
  if (!mForm.title.trim() || !mForm.materialContent.trim()) {
    ElMessage.warning('请填写材料标题与正文')
    return
  }
  mSaving.value = true
  try {
    if (editingMaterialId.value) {
      await updateAdminMaterial(editingMaterialId.value, mForm)
      ElMessage.success('共享材料已更新')
    } else {
      await createAdminMaterial(mForm)
      ElMessage.success('共享材料已创建')
    }
    mDialogVisible.value = false
    fetchMaterials()
  } finally {
    mSaving.value = false
  }
}

const handleDeleteMaterial = async (row: QuestionMaterialVO) => {
  await ElMessageBox.confirm(`确认删除材料「${row.title}」吗？`, '提示', { type: 'warning' })
  await deleteAdminMaterial(row.materialId)
  ElMessage.success('已删除材料')
  fetchMaterials()
}

const handleBatchSuggestUnlinked = async () => {
  batchSuggesting.value = true
  try {
    const res = await batchSuggestAdminUnlinked({
      subjectId: qQuery.subjectId || undefined,
      maxQuestions: 30
    })
    const processed = res.data?.processedQuestions || 0
    const created = res.data?.createdSuggestions || 0
    if (processed === 0) {
      ElMessage.info('当前范围内所有题目均已关联或已在待审核队列中')
    } else {
      ElMessage.success(`已扫描 ${processed} 道未关联题，生成 ${created} 条待审推荐关联`)
      fetchStats()
    }
  } finally {
    batchSuggesting.value = false
  }
}

const handleAfterBatchImport = () => {
  fetchQuestions()
  fetchStats()
  fetchSources()
}

const openCreateVariant = async (row: QuestionVO) => {
  try {
    const res = await getAdminQuestionDetail(row.questionId)
    const detail = res.data || row
    editingQuestionId.value = null
    Object.assign(qForm, {
      subjectId: detail.subjectId,
      questionType: detail.questionType,
      sourceId: detail.sourceId || null,
      sourceYear: new Date().getFullYear(),
      sourceDetail: `基于母题 #${detail.questionId} 改编变式`,
      originalQuestionNo: '',
      materialId: detail.materialId || null,
      parentQuestionId: detail.parentQuestionId || detail.questionId,
      variationType: 'CONDITION_TWIST',
      stem: `【变式】${detail.stem || ''}`,
      options: detail.options && detail.options.length > 0 ? detail.options.map((o) => ({ ...o })) : defaultOptions(),
      answer: detail.answer || '',
      analysis: detail.analysis || '',
      difficultyLevel: detail.difficultyLevel || 3,
      examFrequency: 1,
      status: '0'
    })
    qFormLinks.value = (detail.cardLinks || []).map((lk) => ({
      cardId: lk.cardId,
      cardFront: lk.cardFront || `#${lk.cardId}`,
      relationRole: lk.relationRole || 'PRIMARY',
      optionKey: lk.optionKey || '',
      relationNote: lk.relationNote || '',
      weight: lk.weight,
      linkSource: 'MANUAL'
    }))
    qDialogVisible.value = true
    searchCardsForPicker('')
  } catch {
    ElMessage.error('读取母题信息失败')
  }
}

const handleAiGenCardFromQ = async (row: QuestionVO) => {
  try {
    await ElMessageBox.confirm(`确认调用 AI 基于题目 #${row.questionId} 提炼知识卡片并自动建立主考关联吗？`, 'AI 以题生卡', {
      type: 'info'
    })
    const res = await generateAdminCardFromQuestion({
      questionId: row.questionId,
      cardType: 'QA',
      persist: true
    })
    ElMessage.success(`AI 已生成知识卡 #${res.data?.cardId || ''} 并自动关联到本题`)
    fetchQuestions()
    fetchStats()
  } catch {
    // cancelled or error handled by interceptor
  }
}

const handleSearchQuestions = () => {
  qQuery.pageNum = 1
  fetchQuestions()
}

const resetQuestionQuery = () => {
  qQuery.subjectId = undefined
  qQuery.sourceId = undefined
  qQuery.sourceType = undefined
  qQuery.questionType = undefined
  qQuery.cardId = undefined
  qQuery.materialId = undefined
  qQuery.keyword = ''
  qQuery.onlyUnlinked = false
  qQuery.pageNum = 1
  if (route.query.cardId) {
    router.replace({ query: {} })
  }
  fetchQuestions()
}

const clearCardFilter = () => {
  qQuery.cardId = undefined
  router.replace({ query: {} })
  handleSearchQuestions()
}

const filterQuestionsBySource = (sourceId: number) => {
  qQuery.sourceId = sourceId
  qQuery.pageNum = 1
  activeTab.value = 'questions'
  fetchQuestions()
}

// ===== 题目弹窗逻辑 =====

const defaultOptions = (): QuestionOptionItem[] => [
  { key: 'A', text: '' },
  { key: 'B', text: '' },
  { key: 'C', text: '' },
  { key: 'D', text: '' }
]

const openCreateQuestion = () => {
  editingQuestionId.value = null
  Object.assign(qForm, {
    subjectId: qQuery.subjectId || subjectList.value[0]?.subjectId || null,
    questionType: 'SINGLE',
    sourceId: qQuery.sourceId || null,
    sourceYear: new Date().getFullYear(),
    sourceDetail: '',
    originalQuestionNo: '',
    materialId: null,
    parentQuestionId: null,
    variationType: 'ORIGINAL',
    stem: '',
    options: defaultOptions(),
    answer: '',
    analysis: '',
    difficultyLevel: 3,
    examFrequency: 1,
    status: '0'
  })
  qFormLinks.value = []
  pickerCardId.value = null
  qDialogVisible.value = true
  searchCardsForPicker('')
}

const openEditQuestion = async (row: QuestionVO) => {
  try {
    const res = await getAdminQuestionDetail(row.questionId)
    const detail = res.data || row
    editingQuestionId.value = detail.questionId
    Object.assign(qForm, {
      subjectId: detail.subjectId,
      questionType: detail.questionType,
      sourceId: detail.sourceId || null,
      sourceYear: detail.sourceYear || null,
      sourceDetail: detail.sourceDetail || '',
      originalQuestionNo: detail.originalQuestionNo || '',
      materialId: detail.materialId || null,
      parentQuestionId: detail.parentQuestionId || null,
      variationType: detail.variationType || 'ORIGINAL',
      stem: detail.stem || '',
      options: detail.options && detail.options.length > 0 ? detail.options.map((o) => ({ ...o })) : defaultOptions(),
      answer: detail.answer || '',
      analysis: detail.analysis || '',
      difficultyLevel: detail.difficultyLevel || 3,
      examFrequency: detail.examFrequency || 1,
      status: detail.status || '0'
    })
    qFormLinks.value = (detail.cardLinks || []).map((lk) => ({
      cardId: lk.cardId,
      cardFront: lk.cardFront || `#${lk.cardId}`,
      relationRole: lk.relationRole || 'PRIMARY',
      optionKey: lk.optionKey || '',
      relationNote: lk.relationNote || '',
      weight: lk.weight,
      linkSource: lk.linkSource
    }))
    pickerCardId.value = null
    qDialogVisible.value = true
    searchCardsForPicker('')
  } catch {
    ElMessage.error('加载题目详情失败')
  }
}

const handleQuestionTypeChange = () => {
  if ((qForm.questionType === 'SINGLE' || qForm.questionType === 'MULTIPLE') && (!qForm.options || qForm.options.length === 0)) {
    qForm.options = defaultOptions()
  }
}

const handleFormSubjectChange = () => {
  searchCardsForPicker('')
}

const addOption = () => {
  if (!qForm.options) qForm.options = []
  const nextChar = String.fromCharCode(65 + qForm.options.length)
  qForm.options.push({ key: nextChar, text: '' })
}

const removeOption = (idx: number) => {
  qForm.options?.splice(idx, 1)
}

const searchCardsForPicker = async (query: string) => {
  cardSearchLoading.value = true
  try {
    const res = await getCardPage({
      subjectId: qForm.subjectId || undefined,
      frontContent: query || undefined,
      pageNum: 1,
      pageSize: 30
    })
    cardSearchOptions.value = res.data?.records || []
  } catch {
    cardSearchOptions.value = []
  } finally {
    cardSearchLoading.value = false
  }
}

const appendSelectedCardLink = () => {
  if (!pickerCardId.value) {
    ElMessage.warning('请先选择一张知识卡片')
    return
  }
  const picked = cardSearchOptions.value.find((c) => c.cardId === pickerCardId.value)
  const exists = qFormLinks.value.some(
    (item) => item.cardId === pickerCardId.value && (item.optionKey || '') === (pickerOptionKey.value || '').trim().toUpperCase()
  )
  if (exists) {
    ElMessage.warning('该卡片与选项已存在关联')
    return
  }
  qFormLinks.value.push({
    cardId: pickerCardId.value,
    cardFront: picked?.frontContent || `卡片 #${pickerCardId.value}`,
    relationRole: pickerRole.value,
    optionKey: pickerOptionKey.value.trim().toUpperCase(),
    relationNote: '',
    weight: 1,
    linkSource: 'MANUAL'
  })
  pickerCardId.value = null
  pickerOptionKey.value = ''
}

const handleSuggestInsideDialog = async () => {
  if (!editingQuestionId.value) return
  suggestingInDialog.value = true
  try {
    const res = await suggestAdminQuestionCards(editingQuestionId.value, 5, false)
    const suggestions = res.data || []
    if (suggestions.length === 0) {
      ElMessage.info('未找到新的高相关候选卡片')
      return
    }
    let added = 0
    for (const s of suggestions) {
      if (!qFormLinks.value.some((item) => item.cardId === s.cardId)) {
        qFormLinks.value.push({
          cardId: s.cardId,
          cardFront: s.cardFront || `#${s.cardId}`,
          relationRole: s.relationRole || 'SECONDARY',
          optionKey: '',
          relationNote: s.relationNote || '',
          weight: s.weight || 0.8,
          linkSource: 'AI_MATCH'
        })
        added++
      }
    }
    ElMessage.success(`已智能补充 ${added} 张候选卡片，点击「保存题目」即可生效`)
  } finally {
    suggestingInDialog.value = false
  }
}

const submitQuestionForm = async () => {
  if (!qForm.subjectId) {
    ElMessage.warning('请选择所属科目')
    return
  }
  if (!qForm.stem.trim() || !qForm.answer.trim()) {
    ElMessage.warning('请填写题干与参考答案')
    return
  }
  const cleanOptions = (qForm.questionType === 'SINGLE' || qForm.questionType === 'MULTIPLE')
    ? (qForm.options || []).filter((o) => o.key.trim() && o.text.trim())
    : []

  const payload: QuestionSavePayload = {
    ...qForm,
    options: cleanOptions,
    cardLinks: qFormLinks.value.map((lk, idx) => ({
      cardId: lk.cardId,
      relationRole: lk.relationRole,
      optionKey: lk.optionKey,
      relationNote: lk.relationNote,
      weight: lk.weight ?? 1,
      linkSource: lk.linkSource || 'MANUAL',
      auditStatus: 'APPROVED',
      sortOrder: idx
    }))
  }

  qSaving.value = true
  try {
    if (editingQuestionId.value) {
      await updateAdminQuestion(editingQuestionId.value, payload)
      ElMessage.success('题目更新成功')
    } else {
      await createAdminQuestion(payload)
      ElMessage.success('题目创建成功')
    }
    qDialogVisible.value = false
    fetchQuestions()
    fetchStats()
    fetchSources()
  } finally {
    qSaving.value = false
  }
}

const handleQuickSuggest = async (row: QuestionVO) => {
  try {
    const res = await suggestAdminQuestionCards(row.questionId, 3, true)
    const count = (res.data || []).length
    if (count === 0) {
      ElMessage.info('当前题目暂无新的候选关联卡')
    } else {
      ElMessage.success(`已生成 ${count} 条推荐关联并加入「题卡关联审核」队列`)
      fetchStats()
    }
  } catch {
    // handled by interceptor
  }
}

const handleDeleteQuestion = async (row: QuestionVO) => {
  await ElMessageBox.confirm(`确认删除题目 #${row.questionId} 吗？`, '提示', { type: 'warning' })
  await deleteAdminQuestion(row.questionId)
  ElMessage.success('已删除')
  fetchQuestions()
  fetchStats()
  fetchSources()
}

// ===== 题源弹窗逻辑 =====

const openCreateSource = () => {
  editingSourceId.value = null
  Object.assign(sForm, {
    sourceType: 'UNIFIED_EXAM',
    stageCode: 'KAOYAN',
    subjectId: null,
    sourceName: '',
    examYear: new Date().getFullYear(),
    organization: '',
    editionOrRegion: '',
    authorityLevel: 5,
    referenceUrl: '',
    description: '',
    status: '0'
  })
  sDialogVisible.value = true
}

const openEditSource = (row: QuestionSourceVO) => {
  editingSourceId.value = row.sourceId
  Object.assign(sForm, {
    sourceType: row.sourceType,
    stageCode: row.stageCode || 'KAOYAN',
    subjectId: row.subjectId || null,
    sourceName: row.sourceName,
    examYear: row.examYear || null,
    organization: row.organization || '',
    editionOrRegion: row.editionOrRegion || '',
    authorityLevel: row.authorityLevel || 3,
    referenceUrl: row.referenceUrl || '',
    description: row.description || '',
    status: row.status || '0'
  })
  sDialogVisible.value = true
}

const submitSourceForm = async () => {
  if (!sForm.sourceName.trim()) {
    ElMessage.warning('请填写题源名称')
    return
  }
  sSaving.value = true
  try {
    if (editingSourceId.value) {
      await updateAdminSource(editingSourceId.value, sForm)
      ElMessage.success('题源已更新')
    } else {
      await createAdminSource(sForm)
      ElMessage.success('题源已创建')
    }
    sDialogVisible.value = false
    fetchSources()
    fetchStats()
  } finally {
    sSaving.value = false
  }
}

const handleDeleteSource = async (row: QuestionSourceVO) => {
  await ElMessageBox.confirm(`确认删除题源「${row.sourceName}」吗？`, '提示', { type: 'warning' })
  await deleteAdminSource(row.sourceId)
  ElMessage.success('题源已删除')
  fetchSources()
  fetchStats()
}

// ===== 审核队列逻辑 =====

const handlePendingSelection = (rows: QuestionCardLinkVO[]) => {
  selectedRelIds.value = rows.map((r) => r.relId!).filter(Boolean)
}

const handleBatchAudit = async (status: 'APPROVED' | 'REJECTED') => {
  if (selectedRelIds.value.length === 0) return
  await batchAuditAdminRelations(selectedRelIds.value, status)
  ElMessage.success(status === 'APPROVED' ? '已批量通过关联' : '已批量驳回关联')
  fetchPendingRelations()
  fetchStats()
}

const handleSingleAudit = async (relId: number, status: 'APPROVED' | 'REJECTED') => {
  await batchAuditAdminRelations([relId], status)
  ElMessage.success(status === 'APPROVED' ? '已通过关联' : '已驳回关联')
  fetchPendingRelations()
  fetchStats()
}

onMounted(async () => {
  const cardIdParam = Number(route.query.cardId)
  if (cardIdParam > 0) {
    qQuery.cardId = cardIdParam
  }
  await Promise.all([fetchStats(), fetchHealth(), fetchSubjects(), fetchSources(), fetchMaterials()])
  await fetchQuestions()
})
</script>

<style scoped lang="scss">
.question-bank-admin {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}

.stat-card {
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 12px;
  padding: 16px 20px;
  transition: all 0.2s;
  &.clickable {
    cursor: pointer;
    &:hover {
      border-color: #e6a23c;
      transform: translateY(-2px);
    }
  }
  .stat-label {
    font-size: 13px;
    color: #909399;
    margin-bottom: 6px;
  }
  .stat-value {
    font-size: 28px;
    font-weight: 700;
    color: #303133;
    line-height: 1.2;
    &.accent-blue { color: #409eff; }
    &.accent-green { color: #67c23a; }
    &.accent-orange { color: #e6a23c; }
  }
  .stat-sub {
    font-size: 12px;
    color: #a8abb2;
    margin-top: 6px;
  }
}

.main-panel {
  border-radius: 12px;
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}

.filter-spacer {
  flex: 1;
}

.stem-cell {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.stem-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.stem-text {
  color: #303133;
  line-height: 1.5;
  font-size: 13.5px;
}

.stem-sub {
  font-size: 12px;
  color: #909399;
}

.link-chip-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.link-tag {
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.muted-text {
  font-size: 12px;
  color: #909399;
}

.acc-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  .acc-rate {
    font-weight: 600;
    color: #409eff;
  }
}

.source-name-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
  .source-title {
    font-weight: 600;
    color: #303133;
  }
  .source-desc {
    font-size: 12px;
    color: #909399;
  }
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

.options-editor {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.card-linker-box {
  background: #f8fafc;
  border: 1px dashed #dcdfe6;
  border-radius: 10px;
  padding: 12px;
}

.card-linker-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.empty-links-tip {
  font-size: 12.5px;
  color: #909399;
  text-align: center;
  padding: 12px 0;
}

.linked-card-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.linked-card-row {
  display: flex;
  align-items: center;
  gap: 8px;
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 6px 10px;
  .linked-card-title {
    flex: 1;
    font-size: 13px;
    color: #303133;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.q-live-preview {
  margin-top: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px dashed #cbd5e1;
  background: #f8fafc;
  font-size: 13.5px;
  line-height: 1.65;
  &.analysis {
    background: #f0fdf4;
    border-color: #bbf7d0;
  }
}

.clickable-stem {
  cursor: pointer;
  transition: color 0.15s;
  &:hover {
    color: var(--el-color-primary);
  }
}

.row-actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.health-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 14px;
  margin-bottom: 14px;
  border-radius: 10px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  .hb-title {
    font-size: 13px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }
}
</style>
