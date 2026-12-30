<template>
  <div class="ai-governance-page">
    <!-- 顶部全局总控栏 -->
    <el-card shadow="never" class="master-bar-card" v-loading="loadingGlobal">
      <div class="master-bar">
        <div class="master-left">
          <div class="title-row">
            <span class="page-title">多模型 AI 网关与协同治理中心</span>
            <el-tag :type="globalConfig.enabled ? 'success' : 'info'" effect="dark" size="small">
              {{ globalConfig.enabled ? 'AI 服务已开启' : 'AI 服务已关闭' }}
            </el-tag>
            <el-tag type="primary" effect="plain" size="small">
              已启用模型 {{ enabledProfileCount }} / {{ profiles.length }}
            </el-tag>
          </div>
          <p class="page-desc">
            支持多厂商 OpenAI 兼容模型池、7 大场景路由与主备自动故障转移、三层上下文记忆压缩，以及多 AI 自主协同圆桌治理。
          </p>
        </div>

        <div class="master-controls">
          <div class="ctrl-item">
            <span class="ctrl-label">AI 总开关</span>
            <el-switch v-model="globalConfig.enabled" />
          </div>
          <div class="ctrl-item">
            <span class="ctrl-label">每日用户配额</span>
            <el-input-number
              v-model="globalConfig.dailyUserQuota"
              :min="0"
              :max="2000"
              :step="5"
              size="small"
              style="width: 112px"
            />
            <span class="ctrl-unit">次 (0=不限)</span>
          </div>
          <el-button type="primary" :loading="savingGlobal" @click="handleSaveGlobal">
            保存总控
          </el-button>
          <el-button plain @click="goAiHub">体验学习端 AI 工作台</el-button>
        </div>
      </div>
    </el-card>

    <!-- 四大核心治理 Tab -->
    <el-card shadow="never" class="tabs-card">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <!-- Tab 1: 多模型档案池 -->
        <el-tab-pane label="多模型档案池" name="profiles">
          <div class="tab-toolbar">
            <div class="toolbar-tip">
              按优先级（数字越小越优先）自动兜底；设为「全局默认」后将自动同步兼容旧版单模型入口。
            </div>
            <div class="toolbar-actions">
              <el-button @click="loadProfiles" :loading="loadingProfiles">刷新列表</el-button>
              <el-button type="primary" @click="openProfileDialog()">新增模型档案</el-button>
            </div>
          </div>

          <el-alert
            v-if="profileTestResult"
            :type="profileTestResult.success ? 'success' : 'error'"
            closable
            class="mb-12"
            @close="profileTestResult = null"
          >
            <template #title>
              [{{ testingProfileName }}] {{ profileTestResult.success ? '连通成功' : '连通失败' }} ·
              耗时 {{ profileTestResult.latencyMs }} ms
              <span v-if="profileTestResult.model"> · 实际响应模型：{{ profileTestResult.model }}</span>
            </template>
            <div class="test-reply">{{ profileTestResult.success ? profileTestResult.reply : profileTestResult.message }}</div>
          </el-alert>

          <el-table :data="profiles" border stripe v-loading="loadingProfiles" empty-text="尚未配置任何模型档案，请点击右上角新增">
            <el-table-column label="模型档案名称" min-width="190">
              <template #default="{ row }">
                <div class="profile-name-cell">
                  <span class="name-text">{{ row.profileName }}</span>
                  <el-tag v-if="row.isDefault" type="warning" size="small" effect="dark">全局默认</el-tag>
                </div>
                <div class="sub-text">{{ row.providerCode }} · {{ row.modelName }}</div>
              </template>
            </el-table-column>

            <el-table-column label="接入端点 & 密钥" min-width="230">
              <template #default="{ row }">
                <div class="url-text" :title="row.baseUrl">{{ row.baseUrl }}</div>
                <div class="sub-text">
                  <el-tag :type="row.apiKeyConfigured ? 'success' : 'danger'" size="small" effect="plain">
                    {{ row.apiKeyConfigured ? `Key: ${row.apiKeyMasked}` : '未配置 API Key' }}
                  </el-tag>
                </div>
              </template>
            </el-table-column>

            <el-table-column label="参数与能力" width="180">
              <template #default="{ row }">
                <div class="sub-text">温度 {{ row.temperature }} · 上限 {{ row.maxTokens }}</div>
                <div class="sub-text">
                  窗口 {{ formatWindow(row.contextWindow) }} · 超时 {{ row.timeoutSeconds }}s
                </div>
                <div class="cap-tags">
                  <el-tag v-if="row.supportsStream" size="small" type="success" effect="plain">SSE</el-tag>
                  <el-tag v-if="row.allowLearnerSelect" size="small" type="primary" effect="plain">学习端可选</el-tag>
                </div>
              </template>
            </el-table-column>

            <el-table-column label="单价 (¥/1M)" width="135">
              <template #default="{ row }">
                <div v-if="row.inputPricePer1m != null || row.outputPricePer1m != null" class="sub-text">
                  入: {{ row.inputPricePer1m ?? '-' }}<br />
                  出: {{ row.outputPricePer1m ?? '-' }}
                </div>
                <span v-else class="sub-text">未配置</span>
              </template>
            </el-table-column>

            <el-table-column label="优先级" prop="priority" width="76" align="center" />

            <el-table-column label="状态" width="84" align="center">
              <template #default="{ row }">
                <el-tag :type="row.enabled ? 'success' : 'info'" size="small">
                  {{ row.enabled ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>

            <el-table-column label="操作" width="245" fixed="right">
              <template #default="{ row }">
                <el-button
                  link
                  type="primary"
                  size="small"
                  :loading="testingProfileId === row.profileId"
                  @click="handleTestProfile(row)"
                >
                  测试
                </el-button>
                <el-button
                  v-if="!row.isDefault"
                  link
                  type="warning"
                  size="small"
                  @click="handleSetDefault(row)"
                >
                  设默认
                </el-button>
                <el-button link type="primary" size="small" @click="openProfileDialog(row)">编辑</el-button>
                <el-button link type="danger" size="small" @click="handleDeleteProfile(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- Tab 2: 场景路由与主备降级 -->
        <el-tab-pane label="场景路由与主备降级" name="routing">
          <div class="tab-toolbar">
            <div class="toolbar-tip">
              为不同业务场景分配最匹配的模型（例如「摘要压缩」用低价快模型、「费曼/圆桌」用高推理模型）。主模型超时或 429/5xx 时自动无感切换至备用模型。
            </div>
            <div class="toolbar-actions">
              <el-button @click="handleResetPolicy" :loading="savingPolicy">恢复默认策略</el-button>
              <el-button type="primary" @click="handleSavePolicy" :loading="savingPolicy">保存路由策略</el-button>
            </div>
          </div>

          <el-table :data="policy.sceneRoutes" border stripe v-loading="loadingPolicy">
            <el-table-column label="业务场景" width="210">
              <template #default="{ row }">
                <div class="name-text">{{ row.sceneLabel }}</div>
                <div class="sub-text">{{ row.scene }}</div>
              </template>
            </el-table-column>

            <el-table-column label="主模型 (Primary)" min-width="210">
              <template #default="{ row }">
                <el-select v-model="row.primaryProfileId" clearable placeholder="跟随全局默认模型" style="width: 100%">
                  <el-option
                    v-for="p in profiles"
                    :key="p.profileId"
                    :label="`${p.profileName} (${p.modelName})`"
                    :value="p.profileId"
                    :disabled="!p.enabled"
                  />
                </el-select>
              </template>
            </el-table-column>

            <el-table-column label="备用降级模型 (Fallback)" min-width="210">
              <template #default="{ row }">
                <el-select v-model="row.fallbackProfileId" clearable placeholder="按优先级自动兜底" style="width: 100%">
                  <el-option
                    v-for="p in profiles"
                    :key="p.profileId"
                    :label="`${p.profileName} (${p.modelName})`"
                    :value="p.profileId"
                    :disabled="!p.enabled"
                  />
                </el-select>
              </template>
            </el-table-column>

            <el-table-column label="采样温度" width="150">
              <template #default="{ row }">
                <el-input-number v-model="row.temperature" :min="0" :max="2" :step="0.1" :precision="2" size="small" />
              </template>
            </el-table-column>

            <el-table-column label="最大输出 Token" width="165">
              <template #default="{ row }">
                <el-input-number v-model="row.maxTokens" :min="128" :max="16384" :step="256" size="small" />
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- Tab 3: 上下文记忆与多 AI 圆桌策略 -->
        <el-tab-pane label="上下文记忆与多 AI 圆桌" name="context">
          <div class="tab-toolbar">
            <div class="toolbar-tip">
              配置 L1 热上下文窗口、L2 自动滚动摘要压缩阈值、L3 学情/RAG 注入，以及多 AI 协同圆桌的剧本与 Token 熔断保护。
            </div>
            <div class="toolbar-actions">
              <el-button @click="handleResetPolicy" :loading="savingPolicy">恢复默认策略</el-button>
              <el-button type="primary" @click="handleSavePolicy" :loading="savingPolicy">保存全部策略</el-button>
            </div>
          </div>

          <el-row :gutter="18" v-loading="loadingPolicy">
            <el-col :xs="24" :lg="12">
              <el-card shadow="never" class="inner-panel">
                <template #header>
                  <span class="panel-title">三层上下文记忆引擎 (L1 / L2 / L3)</span>
                </template>
                <el-form label-width="175px" size="default">
                  <el-form-item label="L1 近期热窗口轮数">
                    <el-input-number v-model="policy.contextPolicy.windowTurns" :min="4" :max="20" />
                    <span class="inline-tip">轮（保留完整原文送入模型）</span>
                  </el-form-item>
                  <el-form-item label="启用 L2 自动滚动摘要">
                    <el-switch v-model="policy.contextPolicy.autoSummaryEnabled" />
                    <span class="inline-tip">超出阈值自动将早期对话压缩为结构化记忆</span>
                  </el-form-item>
                  <el-form-item label="L2 摘要触发轮数阈值">
                    <el-input-number
                      v-model="policy.contextPolicy.summaryTriggerTurns"
                      :min="4"
                      :max="20"
                      :disabled="!policy.contextPolicy.autoSummaryEnabled"
                    />
                    <span class="inline-tip">轮后自动触发增量压缩</span>
                  </el-form-item>
                  <el-form-item label="L3 关联卡片 RAG 召回">
                    <el-input-number v-model="policy.contextPolicy.ragTopK" :min="0" :max="8" />
                    <span class="inline-tip">条（0 表示关闭关联知识召回）</span>
                  </el-form-item>
                  <el-form-item label="注入学段与薄弱点画像">
                    <el-switch v-model="policy.contextPolicy.injectLearnerProfile" />
                  </el-form-item>
                  <el-form-item label="默认开启 SSE 流式输出">
                    <el-switch v-model="policy.contextPolicy.streamEnabled" />
                  </el-form-item>
                </el-form>
              </el-card>
            </el-col>

            <el-col :xs="24" :lg="12">
              <el-card shadow="never" class="inner-panel">
                <template #header>
                  <span class="panel-title">多 AI 自主圆桌与竞技场熔断治理</span>
                </template>
                <el-form label-width="175px" size="default">
                  <el-form-item label="启用多 AI 圆桌与竞技场">
                    <el-switch v-model="policy.discussionPolicy.enabled" />
                    <span class="inline-tip">关闭后学习端不可发起新圆桌或双模型对比</span>
                  </el-form-item>
                  <el-form-item label="单次圆桌最大轮数上限">
                    <el-input-number v-model="policy.discussionPolicy.maxRoundsLimit" :min="2" :max="8" />
                    <span class="inline-tip">轮（硬上限，防止 AI 无限互聊）</span>
                  </el-form-item>
                  <el-form-item label="新建圆桌默认轮数">
                    <el-input-number
                      v-model="policy.discussionPolicy.defaultRounds"
                      :min="1"
                      :max="policy.discussionPolicy.maxRoundsLimit"
                    />
                    <span class="inline-tip">轮</span>
                  </el-form-item>
                  <el-form-item label="单会话 Token 熔断阈值">
                    <el-input-number
                      v-model="policy.discussionPolicy.maxSessionTokens"
                      :min="2000"
                      :max="120000"
                      :step="2000"
                    />
                    <span class="inline-tip">Token（达标后自动收尾提示总结）</span>
                  </el-form-item>
                  <el-form-item label="单次 AI 发言配额折算">
                    <el-input-number v-model="policy.discussionPolicy.quotaCostPerTurn" :min="1" :max="5" />
                    <span class="inline-tip">次配额 / 每推进 1 位 AI 发言</span>
                  </el-form-item>
                </el-form>
              </el-card>
            </el-col>
          </el-row>

          <!-- 内置与自定义多 AI 协作剧本编辑 -->
          <el-card shadow="never" class="inner-panel mt-16">
            <template #header>
              <div class="panel-header-row">
                <span class="panel-title">多 AI 协作剧本模板管理</span>
                <el-button size="small" type="primary" plain @click="addScriptTemplate">新增协作剧本</el-button>
              </div>
            </template>

            <div class="scripts-grid">
              <div v-for="(script, sIdx) in policy.discussionPolicy.scripts" :key="sIdx" class="script-card">
                <div class="script-head">
                  <el-input v-model="script.name" placeholder="剧本名称" style="width: 190px" size="small" />
                  <el-input v-model="script.code" placeholder="编码 (英文大写)" style="width: 140px" size="small" />
                  <el-input v-model="script.description" placeholder="一句话说明适用学习场景" style="flex: 1" size="small" />
                  <el-button
                    v-if="policy.discussionPolicy.scripts.length > 1"
                    size="small"
                    type="danger"
                    link
                    @click="removeScriptTemplate(sIdx)"
                  >
                    删除剧本
                  </el-button>
                </div>

                <div class="roles-list">
                  <div v-for="(role, rIdx) in script.roles" :key="rIdx" class="role-row">
                    <el-input v-model="role.name" placeholder="席位名（如命题老师）" size="small" style="width: 130px" />
                    <el-input v-model="role.roleKey" placeholder="角色键" size="small" style="width: 110px" />
                    <el-select
                      v-model="role.defaultProfileId"
                      clearable
                      size="small"
                      placeholder="默认绑定模型(可选)"
                      style="width: 185px"
                    >
                      <el-option
                        v-for="p in profiles"
                        :key="p.profileId"
                        :label="`${p.profileName} (${p.modelName})`"
                        :value="p.profileId"
                      />
                    </el-select>
                    <el-input v-model="role.personaPrompt" placeholder="该角色的人设与职责指令" size="small" style="flex: 1" />
                    <el-button
                      v-if="script.roles.length > 2"
                      size="small"
                      type="danger"
                      link
                      @click="script.roles.splice(rIdx, 1)"
                    >
                      移除
                    </el-button>
                  </div>
                  <el-button
                    v-if="script.roles.length < 4"
                    size="small"
                    text
                    type="primary"
                    @click="addRoleToScript(script)"
                  >
                    + 添加 AI 席位 (最多 4 位)
                  </el-button>
                </div>
              </div>
            </div>
          </el-card>
        </el-tab-pane>

        <!-- Tab 4: 模型成本与性能看板 -->
        <el-tab-pane label="成本与性能看板" name="analytics">
          <div class="tab-toolbar">
            <div class="toolbar-tip">
              实时洞察各模型与各学习场景的调用量、成功率、平均耗时、故障转移次数与预估费用。
            </div>
            <div class="toolbar-actions">
              <el-radio-group v-model="analyticsDays" size="small" @change="loadAnalytics">
                <el-radio-button :value="7">近 7 天</el-radio-button>
                <el-radio-button :value="14">近 14 天</el-radio-button>
                <el-radio-button :value="30">近 30 天</el-radio-button>
              </el-radio-group>
              <el-button size="small" @click="loadAnalytics" :loading="loadingAnalytics">刷新看板</el-button>
            </div>
          </div>

          <el-row :gutter="14" v-loading="loadingAnalytics">
            <el-col :xs="12" :md="6">
              <div class="kpi-box">
                <div class="kpi-label">近 {{ analytics.days }} 日总调用</div>
                <div class="kpi-value">{{ analytics.totalRequests }}</div>
                <div class="kpi-sub">今日请求 {{ legacyStats.todayRequests }} · 缓存命中 {{ legacyStats.todayCacheHits }}</div>
              </div>
            </el-col>
            <el-col :xs="12" :md="6">
              <div class="kpi-box">
                <div class="kpi-label">近 {{ analytics.days }} 日消耗 Token</div>
                <div class="kpi-value">{{ formatNumber(analytics.totalTokens) }}</div>
                <div class="kpi-sub">今日消耗 {{ formatNumber(legacyStats.todayTokens) }}</div>
              </div>
            </el-col>
            <el-col :xs="12" :md="6">
              <div class="kpi-box">
                <div class="kpi-label">整体调用成功率</div>
                <div class="kpi-value success">{{ analytics.overallSuccessRate }}%</div>
                <div class="kpi-sub">触发主备自动故障转移 {{ analytics.fallbackCount }} 次</div>
              </div>
            </el-col>
            <el-col :xs="12" :md="6">
              <div class="kpi-box">
                <div class="kpi-label">预估模型成本</div>
                <div class="kpi-value cost">¥{{ Number(analytics.estimatedCost || 0).toFixed(4) }}</div>
                <div class="kpi-sub">按档案池配置的每百万 Token 单价估算</div>
              </div>
            </el-col>
          </el-row>

          <div ref="trendChartRef" class="trend-chart"></div>

          <el-row :gutter="16" class="mt-16">
            <el-col :xs="24" :lg="14">
              <div class="section-heading">分模型性能与成本明细</div>
              <el-table :data="analytics.byModel" border stripe size="small" empty-text="所选周期内暂无调用记录">
                <el-table-column prop="modelName" label="模型名" min-width="150" />
                <el-table-column prop="requests" label="请求数" width="76" align="center" />
                <el-table-column label="成功率" width="84" align="center">
                  <template #default="{ row }">{{ row.successRate }}%</template>
                </el-table-column>
                <el-table-column label="均耗时" width="88" align="center">
                  <template #default="{ row }">{{ row.avgLatencyMs }}ms</template>
                </el-table-column>
                <el-table-column prop="totalTokens" label="总 Token" width="96" align="right" />
                <el-table-column label="预估成本" width="94" align="right">
                  <template #default="{ row }">¥{{ Number(row.estimatedCost || 0).toFixed(4) }}</template>
                </el-table-column>
              </el-table>
            </el-col>
            <el-col :xs="24" :lg="10">
              <div class="section-heading">分场景调用分布</div>
              <el-table :data="analytics.byScene" border stripe size="small" empty-text="所选周期内暂无调用记录">
                <el-table-column prop="scene" label="业务场景" min-width="120" />
                <el-table-column prop="requests" label="调用次" width="74" align="center" />
                <el-table-column label="成功率" width="78" align="center">
                  <template #default="{ row }">{{ row.successRate }}%</template>
                </el-table-column>
                <el-table-column prop="totalTokens" label="Token" width="92" align="right" />
                <el-table-column label="均耗时" width="84" align="right">
                  <template #default="{ row }">{{ row.avgLatencyMs }}ms</template>
                </el-table-column>
              </el-table>
            </el-col>
          </el-row>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 新增/编辑模型档案弹窗 -->
    <el-dialog
      v-model="profileDialogVisible"
      :title="editingProfileId ? '编辑模型档案' : '新增模型档案'"
      width="640px"
      destroy-on-close
    >
      <div class="preset-bar">
        <span class="preset-label">快速填充厂商模板：</span>
        <el-button
          v-for="tpl in PROVIDER_TEMPLATES"
          :key="tpl.providerCode"
          size="small"
          plain
          @click="applyProviderTemplate(tpl)"
        >
          {{ tpl.label }}
        </el-button>
      </div>

      <el-form label-width="125px" :model="profileForm">
        <el-form-item label="档案展示名" required>
          <el-input v-model="profileForm.profileName" placeholder="例如：DeepSeek-V3 主力教研" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="厂商编码">
              <el-input v-model="profileForm.providerCode" placeholder="DEEPSEEK / QWEN / OPENAI" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="模型名称" required>
              <el-input v-model="profileForm.modelName" placeholder="deepseek-chat / qwen-plus" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="Base URL" required>
          <el-input v-model="profileForm.baseUrl" placeholder="https://api.deepseek.com/v1" />
        </el-form-item>
        <el-form-item label="API Key">
          <el-input
            v-model="profileForm.apiKey"
            type="password"
            show-password
            autocomplete="new-password"
            :placeholder="editingProfileId ? '留空表示保留服务端已加密存储的原 Key' : '请输入服务端 API Key（本地 Ollama 可填 ollama）'"
          />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="默认温度">
              <el-input-number v-model="profileForm.temperature" :min="0" :max="2" :step="0.1" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="最大输出">
              <el-input-number v-model="profileForm.maxTokens" :min="128" :max="32768" :step="256" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="超时(秒)">
              <el-input-number v-model="profileForm.timeoutSeconds" :min="5" :max="300" :step="5" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="上下文窗口">
              <el-input-number v-model="profileForm.contextWindow" :min="4096" :max="2000000" :step="4096" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="输入单价(¥/1M)">
              <el-input-number v-model="profileForm.inputPricePer1m" :min="0" :precision="2" :step="0.5" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="输出单价(¥/1M)">
              <el-input-number v-model="profileForm.outputPricePer1m" :min="0" :precision="2" :step="0.5" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="降级优先级">
              <el-input-number v-model="profileForm.priority" :min="1" :max="999" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="能力开关">
              <el-checkbox v-model="profileForm.enabled">启用</el-checkbox>
              <el-checkbox v-model="profileForm.allowLearnerSelect">学习端可选</el-checkbox>
              <el-checkbox v-model="profileForm.supportsStream">支持 SSE</el-checkbox>
              <el-checkbox v-model="profileForm.isDefault">全局默认</el-checkbox>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="profileForm.remark" placeholder="例如：高推理质量，适合费曼评分与多AI辩论" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="profileDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingProfile" @click="handleSubmitProfile">保存模型档案</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import { getAiConfig, getAiUsageStats, updateAiConfig } from '@/api/ai'
import type { AiConfigTestVO, AiConfigVO, AiUsageStatsVO } from '@/api/ai'
import {
  createAdminAiProfile,
  deleteAdminAiProfile,
  getAdminAiAnalytics,
  getAdminAiPolicy,
  listAdminAiProfiles,
  resetAdminAiPolicy,
  saveAdminAiPolicy,
  setDefaultAdminAiProfile,
  testAdminAiProfile,
  updateAdminAiProfile,
  type AiAdvancedPolicyDTO,
  type AiModelAnalyticsVO,
  type AiModelProfileDTO,
  type AiModelProfileVO,
  type DiscussionScriptItem
} from '@/api/aiGateway'

const router = useRouter()
const activeTab = ref('profiles')

// 全局配置
const loadingGlobal = ref(false)
const savingGlobal = ref(false)
const globalConfig = reactive<AiConfigVO>({
  enabled: false,
  baseUrl: '',
  apiKey: '',
  apiKeyConfigured: false,
  model: '',
  timeoutSeconds: 60,
  maxTokens: 2048,
  dailyUserQuota: 20
})

// 多模型档案池
const loadingProfiles = ref(false)
const savingProfile = ref(false)
const profiles = ref<AiModelProfileVO[]>([])
const profileDialogVisible = ref(false)
const editingProfileId = ref<number | null>(null)
const testingProfileId = ref<number | null>(null)
const testingProfileName = ref('')
const profileTestResult = ref<AiConfigTestVO | null>(null)

const enabledProfileCount = computed(() => profiles.value.filter((p) => p.enabled).length)

const PROVIDER_TEMPLATES = [
  {
    label: 'DeepSeek',
    providerCode: 'DEEPSEEK',
    profileName: 'DeepSeek-V3 主力教研',
    baseUrl: 'https://api.deepseek.com/v1',
    modelName: 'deepseek-chat',
    contextWindow: 65536,
    inputPricePer1m: 2.0,
    outputPricePer1m: 8.0
  },
  {
    label: '通义千问 Qwen',
    providerCode: 'QWEN',
    profileName: '通义千问 Qwen-Plus',
    baseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    modelName: 'qwen-plus',
    contextWindow: 131072,
    inputPricePer1m: 0.8,
    outputPricePer1m: 2.0
  },
  {
    label: 'Kimi Moonshot',
    providerCode: 'KIMI',
    profileName: 'Kimi 长文本精读',
    baseUrl: 'https://api.moonshot.cn/v1',
    modelName: 'moonshot-v1-32k',
    contextWindow: 32768,
    inputPricePer1m: 12.0,
    outputPricePer1m: 12.0
  },
  {
    label: '智谱 GLM',
    providerCode: 'ZHIPU',
    profileName: '智谱 GLM-4-Flash',
    baseUrl: 'https://open.bigmodel.cn/api/paas/v4',
    modelName: 'glm-4-flash',
    contextWindow: 128000,
    inputPricePer1m: 0.1,
    outputPricePer1m: 0.1
  },
  {
    label: 'OpenAI',
    providerCode: 'OPENAI',
    profileName: 'OpenAI GPT-4o-mini',
    baseUrl: 'https://api.openai.com/v1',
    modelName: 'gpt-4o-mini',
    contextWindow: 128000,
    inputPricePer1m: 1.1,
    outputPricePer1m: 4.4
  },
  {
    label: 'Gemini 兼容',
    providerCode: 'GEMINI',
    profileName: 'Gemini 2.5 Flash',
    baseUrl: 'https://generativelanguage.googleapis.com/v1beta/openai',
    modelName: 'gemini-2.5-flash',
    contextWindow: 1000000,
    inputPricePer1m: 1.0,
    outputPricePer1m: 4.0
  },
  {
    label: '本地 Ollama',
    providerCode: 'OLLAMA',
    profileName: '本地 Ollama (Qwen2.5)',
    baseUrl: 'http://127.0.0.1:11434/v1',
    modelName: 'qwen2.5:7b',
    contextWindow: 32768,
    inputPricePer1m: 0,
    outputPricePer1m: 0
  }
]

const createEmptyProfileForm = (): AiModelProfileDTO => ({
  profileName: '',
  providerCode: 'DEEPSEEK',
  protocol: 'OPENAI_COMPATIBLE',
  baseUrl: 'https://api.deepseek.com/v1',
  apiKey: '',
  modelName: 'deepseek-chat',
  temperature: 0.7,
  maxTokens: 2048,
  timeoutSeconds: 60,
  contextWindow: 65536,
  supportsStream: true,
  allowLearnerSelect: true,
  isDefault: false,
  priority: 10,
  enabled: true,
  inputPricePer1m: 0,
  outputPricePer1m: 0,
  remark: ''
})

const profileForm = reactive<AiModelProfileDTO>(createEmptyProfileForm())

// 高级策略（路由 + 三层上下文 + 多AI圆桌）
const loadingPolicy = ref(false)
const savingPolicy = ref(false)
const policy = reactive<AiAdvancedPolicyDTO>({
  sceneRoutes: [],
  contextPolicy: {
    windowTurns: 10,
    autoSummaryEnabled: true,
    summaryTriggerTurns: 8,
    ragTopK: 3,
    injectLearnerProfile: true,
    streamEnabled: true
  },
  discussionPolicy: {
    enabled: true,
    maxRoundsLimit: 6,
    defaultRounds: 3,
    maxSessionTokens: 24000,
    quotaCostPerTurn: 1,
    scripts: []
  }
})

// 分析看板
const analyticsDays = ref(7)
const loadingAnalytics = ref(false)
const trendChartRef = ref<HTMLElement | null>(null)
let trendChart: echarts.ECharts | null = null

const legacyStats = reactive<AiUsageStatsVO>({
  todayTokens: 0,
  todayRequests: 0,
  todayCacheHits: 0,
  last7DayTokens: 0,
  last7DayRequests: 0,
  last7DayCacheHits: 0,
  today: { requestCount: 0, cacheHits: 0, promptTokens: 0, completionTokens: 0, totalTokens: 0 },
  last7Days: { requestCount: 0, cacheHits: 0, promptTokens: 0, completionTokens: 0, totalTokens: 0 },
  daily: []
})

const analytics = reactive<AiModelAnalyticsVO>({
  days: 7,
  totalRequests: 0,
  totalTokens: 0,
  fallbackCount: 0,
  overallSuccessRate: 100,
  estimatedCost: 0,
  byModel: [],
  byScene: []
})

const formatWindow = (n: number) => {
  if (!n) return '-'
  if (n >= 1000000) return `${(n / 1000000).toFixed(1)}M`
  return `${Math.round(n / 1024)}K`
}

const formatNumber = (n: number) => {
  const num = Number(n || 0)
  return num.toLocaleString('zh-CN')
}

const loadGlobalConfig = async () => {
  loadingGlobal.value = true
  try {
    const res = await getAiConfig()
    Object.assign(globalConfig, res.data)
  } finally {
    loadingGlobal.value = false
  }
}

const handleSaveGlobal = async () => {
  savingGlobal.value = true
  try {
    const res = await updateAiConfig({
      enabled: globalConfig.enabled,
      dailyUserQuota: globalConfig.dailyUserQuota
    })
    Object.assign(globalConfig, res.data)
    ElMessage.success('全局 AI 开关与配额已保存')
  } finally {
    savingGlobal.value = false
  }
}

const loadProfiles = async () => {
  loadingProfiles.value = true
  try {
    const res = await listAdminAiProfiles()
    profiles.value = res.data || []
  } finally {
    loadingProfiles.value = false
  }
}

const openProfileDialog = (row?: AiModelProfileVO) => {
  if (row) {
    editingProfileId.value = row.profileId
    Object.assign(profileForm, {
      profileName: row.profileName,
      providerCode: row.providerCode,
      protocol: row.protocol || 'OPENAI_COMPATIBLE',
      baseUrl: row.baseUrl || '',
      apiKey: '',
      modelName: row.modelName,
      temperature: row.temperature ?? 0.7,
      maxTokens: row.maxTokens ?? 2048,
      timeoutSeconds: row.timeoutSeconds ?? 60,
      contextWindow: row.contextWindow ?? 32768,
      supportsStream: row.supportsStream ?? true,
      allowLearnerSelect: row.allowLearnerSelect ?? true,
      isDefault: row.isDefault ?? false,
      priority: row.priority ?? 10,
      enabled: row.enabled ?? true,
      inputPricePer1m: row.inputPricePer1m ?? 0,
      outputPricePer1m: row.outputPricePer1m ?? 0,
      remark: row.remark || ''
    })
  } else {
    editingProfileId.value = null
    Object.assign(profileForm, createEmptyProfileForm())
    if (profiles.value.length === 0) {
      profileForm.isDefault = true
      profileForm.priority = 1
    }
  }
  profileDialogVisible.value = true
}

const applyProviderTemplate = (tpl: (typeof PROVIDER_TEMPLATES)[number]) => {
  profileForm.providerCode = tpl.providerCode
  profileForm.profileName = tpl.profileName
  profileForm.baseUrl = tpl.baseUrl
  profileForm.modelName = tpl.modelName
  profileForm.contextWindow = tpl.contextWindow
  profileForm.inputPricePer1m = tpl.inputPricePer1m
  profileForm.outputPricePer1m = tpl.outputPricePer1m
}

const handleSubmitProfile = async () => {
  if (!profileForm.profileName.trim() || !profileForm.baseUrl.trim() || !profileForm.modelName.trim()) {
    ElMessage.warning('请填写完整的档案名称、Base URL 和模型名')
    return
  }
  savingProfile.value = true
  try {
    const payload: AiModelProfileDTO = {
      ...profileForm,
      apiKey: profileForm.apiKey && profileForm.apiKey.trim() ? profileForm.apiKey.trim() : undefined
    }
    if (editingProfileId.value) {
      await updateAdminAiProfile(editingProfileId.value, payload)
      ElMessage.success('模型档案已更新')
    } else {
      await createAdminAiProfile(payload)
      ElMessage.success('模型档案已创建')
    }
    profileDialogVisible.value = false
    await loadProfiles()
  } finally {
    savingProfile.value = false
  }
}

const handleTestProfile = async (row: AiModelProfileVO) => {
  testingProfileId.value = row.profileId
  testingProfileName.value = row.profileName
  profileTestResult.value = null
  try {
    const res = await testAdminAiProfile(row.profileId)
    profileTestResult.value = res.data
  } catch {
    profileTestResult.value = {
      success: false,
      latencyMs: 0,
      model: row.modelName,
      reply: '',
      message: '测试连通请求异常'
    }
  } finally {
    testingProfileId.value = null
  }
}

const handleSetDefault = async (row: AiModelProfileVO) => {
  await setDefaultAdminAiProfile(row.profileId)
  ElMessage.success(`已将「${row.profileName}」设为全局默认模型`)
  await loadProfiles()
}

const handleDeleteProfile = async (row: AiModelProfileVO) => {
  try {
    await ElMessageBox.confirm(`确定删除模型档案「${row.profileName}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await deleteAdminAiProfile(row.profileId)
  ElMessage.success('模型档案已删除')
  await loadProfiles()
}

const loadPolicy = async () => {
  loadingPolicy.value = true
  try {
    const res = await getAdminAiPolicy()
    if (res.data) {
      policy.sceneRoutes = res.data.sceneRoutes || []
      Object.assign(policy.contextPolicy, res.data.contextPolicy || {})
      Object.assign(policy.discussionPolicy, res.data.discussionPolicy || {})
      policy.discussionPolicy.scripts = res.data.discussionPolicy?.scripts || []
    }
  } finally {
    loadingPolicy.value = false
  }
}

const handleSavePolicy = async () => {
  savingPolicy.value = true
  try {
    const res = await saveAdminAiPolicy(JSON.parse(JSON.stringify(policy)))
    if (res.data) {
      policy.sceneRoutes = res.data.sceneRoutes || []
      Object.assign(policy.contextPolicy, res.data.contextPolicy || {})
      Object.assign(policy.discussionPolicy, res.data.discussionPolicy || {})
      policy.discussionPolicy.scripts = res.data.discussionPolicy?.scripts || []
    }
    ElMessage.success('场景路由、上下文与多 AI 圆桌策略已保存')
  } finally {
    savingPolicy.value = false
  }
}

const handleResetPolicy = async () => {
  try {
    await ElMessageBox.confirm('确定恢复所有场景路由、上下文与圆桌策略为系统默认值吗？', '确认重置', {
      type: 'warning'
    })
  } catch {
    return
  }
  savingPolicy.value = true
  try {
    const res = await resetAdminAiPolicy()
    if (res.data) {
      policy.sceneRoutes = res.data.sceneRoutes || []
      Object.assign(policy.contextPolicy, res.data.contextPolicy || {})
      Object.assign(policy.discussionPolicy, res.data.discussionPolicy || {})
      policy.discussionPolicy.scripts = res.data.discussionPolicy?.scripts || []
    }
    ElMessage.success('已恢复默认策略')
  } finally {
    savingPolicy.value = false
  }
}

const addScriptTemplate = () => {
  policy.discussionPolicy.scripts.push({
    code: `CUSTOM_${policy.discussionPolicy.scripts.length + 1}`,
    name: '自定义协作剧本',
    description: '适用于专项拆解与多角度复盘',
    roles: [
      { name: '主讲导师', roleKey: 'LEAD', personaPrompt: '系统拆解核心考点与底层逻辑', defaultProfileId: null },
      { name: '质询助教', roleKey: 'CRITIC', personaPrompt: '针对薄弱环节提出反例与高频陷阱', defaultProfileId: null }
    ]
  })
}

const removeScriptTemplate = (idx: number) => {
  policy.discussionPolicy.scripts.splice(idx, 1)
}

const addRoleToScript = (script: DiscussionScriptItem) => {
  script.roles.push({
    name: `AI 席位 ${script.roles.length + 1}`,
    roleKey: `AGENT_${script.roles.length + 1}`,
    personaPrompt: '补充独特视角或实战技巧',
    defaultProfileId: null
  })
}

const renderTrendChart = () => {
  if (!trendChartRef.value) return
  if (!trendChart) {
    trendChart = echarts.init(trendChartRef.value)
  }
  const daily = legacyStats.daily || []
  const dates = daily.map((d) => d.date)
  const tokens = daily.map((d) => d.totalTokens)
  const reqs = daily.map((d) => d.requestCount)

  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['每日 Token 消耗', '每日调用次数'], top: 4 },
    grid: { left: 48, right: 48, top: 40, bottom: 28 },
    xAxis: { type: 'category', data: dates.length ? dates : ['暂无数据'] },
    yAxis: [
      { type: 'value', name: 'Token' },
      { type: 'value', name: '次数' }
    ],
    series: [
      {
        name: '每日 Token 消耗',
        type: 'bar',
        barMaxWidth: 32,
        itemStyle: { color: '#6366f1', borderRadius: [4, 4, 0, 0] },
        data: tokens.length ? tokens : [0]
      },
      {
        name: '每日调用次数',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        itemStyle: { color: '#10b981' },
        data: reqs.length ? reqs : [0]
      }
    ]
  })
}

const loadAnalytics = async () => {
  loadingAnalytics.value = true
  try {
    const [anaRes, statsRes] = await Promise.all([getAdminAiAnalytics(analyticsDays.value), getAiUsageStats()])
    Object.assign(analytics, anaRes.data || {})
    Object.assign(legacyStats, statsRes.data || {})
    await nextTick()
    renderTrendChart()
  } finally {
    loadingAnalytics.value = false
  }
}

const handleTabChange = (name: string | number) => {
  if (name === 'analytics') {
    loadAnalytics()
  }
}

const goAiHub = () => {
  router.push('/learn/ai-hub')
}

const handleResize = () => {
  trendChart?.resize()
}

onMounted(async () => {
  await Promise.all([loadGlobalConfig(), loadProfiles(), loadPolicy()])
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  trendChart = null
})
</script>

<style scoped lang="scss">
.ai-governance-page {
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.master-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.page-title {
  font-size: 18px;
  font-weight: 700;
  color: #1e293b;
}

.page-desc {
  margin: 6px 0 0;
  font-size: 13px;
  color: #64748b;
}

.master-controls {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.ctrl-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #475569;
}

.ctrl-unit {
  font-size: 12px;
  color: #94a3b8;
}

.tab-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.toolbar-tip {
  font-size: 13px;
  color: #64748b;
  flex: 1;
  min-width: 240px;
}

.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.mb-12 {
  margin-bottom: 12px;
}

.mt-16 {
  margin-top: 16px;
}

.profile-name-cell {
  display: flex;
  align-items: center;
  gap: 6px;
}

.name-text {
  font-weight: 600;
  color: #1e293b;
}

.url-text {
  font-size: 12px;
  color: #334155;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 260px;
}

.sub-text {
  font-size: 12px;
  color: #64748b;
  line-height: 1.5;
}

.cap-tags {
  display: flex;
  gap: 4px;
  margin-top: 4px;
}

.test-reply {
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 13px;
}

.inner-panel {
  border-radius: 10px;
}

.panel-title {
  font-weight: 600;
  color: #1e293b;
}

.panel-header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.inline-tip {
  margin-left: 10px;
  font-size: 12px;
  color: #94a3b8;
}

.scripts-grid {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.script-card {
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 12px 14px;
  background: #f8fafc;
}

.script-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.roles-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.role-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.kpi-box {
  padding: 16px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;

  .kpi-label {
    font-size: 13px;
    color: #64748b;
  }

  .kpi-value {
    margin-top: 8px;
    font-size: 24px;
    font-weight: 700;
    color: #0f172a;

    &.success {
      color: #10b981;
    }

    &.cost {
      color: #6366f1;
    }
  }

  .kpi-sub {
    margin-top: 4px;
    font-size: 12px;
    color: #94a3b8;
  }
}

.trend-chart {
  width: 100%;
  height: 260px;
  margin-top: 16px;
}

.section-heading {
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
  margin-bottom: 10px;
}

.preset-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  padding: 10px 12px;
  background: #f8fafc;
  border-radius: 8px;
  margin-bottom: 16px;
}

.preset-label {
  font-size: 12px;
  color: #64748b;
}
</style>
