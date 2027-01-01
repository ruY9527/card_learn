<template>
  <div class="ai-hub-page">
    <LearnSubpageHeader title="多模型 AI 协同工作台">
      <template #actions>
        <div class="header-actions">
          <el-tag v-if="quotaInfo" :type="quotaInfo.enabled ? 'success' : 'warning'" effect="plain">
            <template v-if="!quotaInfo.enabled">AI 功能未开启</template>
            <template v-else-if="quotaInfo.remainingToday < 0">今日配额：不限次</template>
            <template v-else>今日剩余配额：{{ quotaInfo.remainingToday }} / {{ quotaInfo.dailyQuota }}</template>
          </el-tag>
          <el-segmented v-model="activeMode" :options="modeOptions" size="default" />
        </div>
      </template>
    </LearnSubpageHeader>

    <div class="hub-container">
      <!-- ==================== 模式 1：单 AI 深度私教（三级记忆 + 无损切模型 + SSE流式） ==================== -->
      <div v-if="activeMode === 'tutor'" class="tutor-workspace">
        <!-- 左侧会话列表 -->
        <aside class="side-panel">
          <div class="side-header">
            <span class="side-title">私教会话</span>
            <el-button size="small" type="primary" @click="handleCreateTutor">+ 新建</el-button>
          </div>
          <div class="create-quick-bar">
            <el-select v-model="newTutorMode" size="small" style="width: 100%">
              <el-option label="苏格拉底引导" value="SOCRATIC" />
              <el-option label="直接精准答疑" value="QA" />
              <el-option label="案例类比讲解" value="EXAMPLE" />
            </el-select>
          </div>
          <div class="session-list">
            <div
              v-for="s in tutorSessions"
              :key="s.sessionId"
              class="session-item"
              :class="{ active: s.sessionId === activeTutorId }"
              @click="selectTutorSession(s.sessionId)"
            >
              <div class="session-title">{{ s.title }}</div>
              <div class="session-meta">
                <span>{{ modeLabel(s.mode) }}</span>
                <span>{{ s.messageCount }} 条</span>
                <el-tag v-if="s.summaryText" size="small" type="success" effect="plain">L2</el-tag>
              </div>
              <el-button
                class="del-btn"
                size="small"
                type="danger"
                link
                @click.stop="handleDeleteTutor(s.sessionId)"
              >
                删除
              </el-button>
            </div>
            <el-empty v-if="tutorSessions.length === 0" description="暂无私教会话" :image-size="60" />
          </div>
        </aside>

        <!-- 中间主对话流 -->
        <main class="chat-main">
          <div v-if="activeTutorSession" class="chat-topbar">
            <div class="topbar-left">
              <span class="chat-title">{{ activeTutorSession.title }}</span>
              <el-tag size="small" effect="plain">{{ modeLabel(activeTutorSession.mode) }}</el-tag>
              <el-tag v-if="activeTutorSession.cardId" size="small" type="info">绑定卡片 #{{ activeTutorSession.cardId }}</el-tag>
            </div>
            <div class="topbar-controls">
              <el-select
                v-model="tutorModelId"
                size="small"
                clearable
                placeholder="默认路由模型"
                style="width: 195px"
                @change="handleSwitchTutorModel"
              >
                <el-option
                  v-for="m in availableModels"
                  :key="m.profileId"
                  :label="`${m.profileName} (${m.modelName})`"
                  :value="m.profileId"
                />
              </el-select>
              <el-select
                :model-value="activeTutorSession.mode"
                size="small"
                style="width: 112px"
                @change="handleSwitchTutorMode"
              >
                <el-option label="苏格拉底" value="SOCRATIC" />
                <el-option label="直接答疑" value="QA" />
                <el-option label="举例讲解" value="EXAMPLE" />
              </el-select>
              <el-checkbox v-model="tutorUseRag" size="small">RAG 召回</el-checkbox>
              <el-checkbox v-model="tutorUseStream" size="small">SSE 流式</el-checkbox>
            </div>
          </div>

          <div ref="tutorScrollRef" class="chat-messages">
            <el-empty
              v-if="!activeTutorSession"
              description="在左侧选择一个私教会话，或点击「+ 新建」开始深度对话"
              :image-size="88"
            />
            <template v-else>
              <div
                v-for="m in tutorMessages"
                :key="m.messageId"
                class="msg-row"
                :class="m.role === 'user' ? 'is-user' : 'is-ai'"
              >
                <div class="msg-head">
                  <span class="msg-author">{{ m.role === 'user' ? '我' : 'AI 私教' }}</span>
                  <el-tag v-if="m.role === 'assistant' && m.modelName" size="small" effect="plain" type="primary">
                    {{ m.modelName }}
                  </el-tag>
                  <span v-if="m.tokenUsed > 0" class="msg-stat">{{ m.tokenUsed }} tokens</span>
                </div>
                <div class="msg-bubble" v-html="renderSafeMarkdown(m.content)"></div>
                <div v-if="m.ragSources && m.ragSources.length > 0" class="rag-sources">
                  <span>参考卡片：</span>
                  <el-tag v-for="(src, idx) in m.ragSources" :key="idx" size="small" type="info" effect="plain">
                    #{{ src.cardId }} {{ src.frontTitle }}
                  </el-tag>
                </div>
              </div>

              <div v-if="tutorSending" class="msg-row is-ai">
                <div class="msg-head">
                  <span class="msg-author">AI 私教</span>
                  <el-tag size="small" type="success" effect="plain">流式输出中…</el-tag>
                </div>
                <div v-if="tutorStreamBuffer" class="msg-bubble" v-html="renderSafeMarkdown(tutorStreamBuffer)"></div>
                <div v-else class="msg-bubble placeholder">正在结合三级上下文记忆深度思考…</div>
              </div>
            </template>
          </div>

          <div v-if="activeTutorSession" class="chat-composer">
            <el-input
              v-model="tutorInput"
              type="textarea"
              :rows="3"
              maxlength="2000"
              show-word-limit
              placeholder="输入你的问题、解题思路或概念困惑…（Ctrl + Enter 发送；中途切换上方模型不丢失任何上下文）"
              :disabled="tutorSending"
              @keyup.enter.ctrl="handleSendTutor"
            />
            <div class="composer-ops">
              <span class="composer-tip">支持三层记忆（L1近期热窗 + L2滚动压缩摘要 + L3学情/RAG）</span>
              <div class="composer-btns">
                <el-button v-if="tutorSending && streamAbortController" size="small" type="danger" plain @click="stopTutorStream">
                  停止生成
                </el-button>
                <el-button type="primary" :loading="tutorSending" :disabled="!tutorInput.trim()" @click="handleSendTutor">
                  发送追问
                </el-button>
              </div>
            </div>
          </div>
        </main>

        <!-- 右侧 L2 记忆上下文面板 -->
        <aside class="memory-panel">
          <div class="memory-header">
            <span>三级上下文记忆面板</span>
          </div>
          <div v-if="activeTutorSession" class="memory-content">
            <div class="memory-card">
              <div class="memory-card-title">L1 近期热上下文</div>
              <div class="memory-metric">当前累计消息：<strong>{{ activeTutorSession.messageCount }}</strong> 条</div>
              <div class="memory-metric">
                绑定模型：<strong>{{ resolveModelLabel(activeTutorSession.profileId) }}</strong>
              </div>
            </div>

            <div class="memory-card">
              <div class="memory-card-head">
                <span class="memory-card-title">L2 滚动压缩摘要</span>
                <el-tag :type="activeTutorSession.summaryText ? 'success' : 'info'" size="small">
                  {{ activeTutorSession.summaryText ? '已激活' : '待触发' }}
                </el-tag>
              </div>
              <div v-if="activeTutorSession.summaryText" class="summary-text-box">
                {{ activeTutorSession.summaryText }}
              </div>
              <div v-else class="summary-empty-box">
                对话轮数达到阈值后，系统会自动压缩早期对话为结构化记忆，避免长对话失忆并大幅节省 Token。
              </div>
              <div class="memory-actions">
                <el-button size="small" type="primary" plain :loading="summarizingTutor" @click="handleManualSummarizeTutor">
                  立即压缩记忆
                </el-button>
                <el-button
                  v-if="activeTutorSession.summaryText"
                  size="small"
                  type="danger"
                  plain
                  @click="handleClearTutorSummary"
                >
                  清空摘要
                </el-button>
              </div>
            </div>

            <div class="memory-card">
              <div class="memory-card-title">L3 学情与知识图谱注入</div>
              <div class="memory-desc">
                已自动注入当前学段指令；绑定卡片时同步召回前置依赖、易混对比与延伸学习资料。
              </div>
            </div>
          </div>
          <el-empty v-else description="选择会话查看记忆状态" :image-size="56" />
        </aside>
      </div>

      <!-- ==================== 模式 2：多 AI 自主协同圆桌 ==================== -->
      <div v-else-if="activeMode === 'roundtable'" class="roundtable-workspace">
        <!-- 左侧历史圆桌列表 -->
        <aside class="side-panel">
          <div class="side-header">
            <span class="side-title">多 AI 圆桌</span>
            <el-button size="small" type="primary" @click="showNewRoundtableForm = true">+ 开新圆桌</el-button>
          </div>
          <div class="session-list">
            <div
              v-for="d in discussionSessions"
              :key="d.discussionId"
              class="session-item"
              :class="{ active: !showNewRoundtableForm && activeDiscussion?.discussionId === d.discussionId }"
              @click="selectDiscussion(d.discussionId)"
            >
              <div class="session-title">{{ d.title }}</div>
              <div class="session-meta">
                <span>第 {{ d.currentRound }}/{{ d.maxRounds }} 轮</span>
                <el-tag size="small" :type="statusTagType(d.status)" effect="plain">{{ statusLabel(d.status) }}</el-tag>
              </div>
              <el-button
                class="del-btn"
                size="small"
                type="danger"
                link
                @click.stop="handleDeleteDiscussion(d.discussionId)"
              >
                删除
              </el-button>
            </div>
            <el-empty v-if="discussionSessions.length === 0" description="点击上方开启第一场多 AI 圆桌" :image-size="60" />
          </div>
        </aside>

        <!-- 右侧圆桌配置或实时剧场 -->
        <main class="roundtable-main">
          <!-- 新建圆桌配置表单 -->
          <div v-if="showNewRoundtableForm || !activeDiscussion" class="setup-panel">
            <div class="setup-header">
              <h2>发起一场多 AI 自主协同圆桌讨论</h2>
              <p>选择协作剧本并为每个 AI 角色分别指定不同模型（如 DeepSeek 充当命题老师、Qwen 充当审题学霸），让多个 AI 自动接力辩论并随时插话引导。</p>
            </div>

            <el-form label-width="110px" class="setup-form">
              <el-form-item label="协作剧本">
                <div class="script-cards-row">
                  <div
                    v-for="sc in discussionScripts"
                    :key="sc.code"
                    class="script-pick-card"
                    :class="{ active: createDiscForm.scriptCode === sc.code }"
                    @click="selectScriptTemplate(sc)"
                  >
                    <div class="sc-name">{{ sc.name }}</div>
                    <div class="sc-desc">{{ sc.description }}</div>
                    <div class="sc-roles">
                      <el-tag v-for="(r, idx) in sc.roles" :key="idx" size="small" effect="plain">{{ r.name }}</el-tag>
                    </div>
                  </div>
                </div>
              </el-form-item>

              <el-form-item label="讨论议题 / 题目" required>
                <el-input
                  v-model="createDiscForm.topic"
                  type="textarea"
                  :rows="3"
                  maxlength="2000"
                  show-word-limit
                  placeholder="例如：请深入对比「操作系统死锁的银行家算法」与「数据库事务两阶段锁(2PL)」的底层机制、适用边界和考研高频陷阱。"
                />
              </el-form-item>

              <el-row :gutter="16">
                <el-col :xs="24" :md="12">
                  <el-form-item label="最大自主轮数">
                    <el-input-number v-model="createDiscForm.maxRounds" :min="1" :max="6" />
                    <span class="field-hint">每轮所有 AI 席位各发言 1 次</span>
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-form-item label="关联科目(可选)">
                    <el-select v-model="createDiscForm.subjectId" clearable placeholder="绑定后支持一键转复习闪卡" style="width: 100%">
                      <el-option
                        v-for="sub in subjectList"
                        :key="sub.subjectId"
                        :label="sub.subjectName"
                        :value="sub.subjectId"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>
              </el-row>

              <el-form-item label="AI 席位与模型">
                <div class="seat-editor-list">
                  <div v-for="(seat, idx) in createDiscForm.participants" :key="idx" class="seat-editor-row">
                    <el-tag type="primary" effect="dark" size="small">席位 {{ idx + 1 }}</el-tag>
                    <el-input v-model="seat.name" placeholder="角色名称" size="small" style="width: 130px" />
                    <el-select
                      v-model="seat.profileId"
                      clearable
                      size="small"
                      placeholder="跟随场景默认模型"
                      style="width: 210px"
                    >
                      <el-option
                        v-for="m in availableModels"
                        :key="m.profileId"
                        :label="`${m.profileName} (${m.modelName})`"
                        :value="m.profileId"
                      />
                    </el-select>
                    <el-input v-model="seat.personaPrompt" placeholder="人设与发言侧重点" size="small" style="flex: 1" />
                    <el-button
                      v-if="createDiscForm.participants.length > 2"
                      size="small"
                      type="danger"
                      link
                      @click="createDiscForm.participants.splice(idx, 1)"
                    >
                      移除
                    </el-button>
                  </div>
                  <el-button
                    v-if="createDiscForm.participants.length < 4"
                    size="small"
                    text
                    type="primary"
                    @click="addCustomSeat"
                  >
                    + 添加 AI 席位 (最多 4 席)
                  </el-button>
                </div>
              </el-form-item>

              <el-form-item>
                <el-button type="primary" size="large" :loading="creatingDisc" @click="handleCreateDiscussion(true)">
                  创建圆桌并自动推进第 1 轮
                </el-button>
                <el-button size="large" :loading="creatingDisc" @click="handleCreateDiscussion(false)">
                  仅创建圆桌（手动逐步推进）
                </el-button>
              </el-form-item>
            </el-form>
          </div>

          <!-- 圆桌实时剧场 -->
          <div v-else class="theatre-panel">
            <div class="theatre-header">
              <div class="theatre-title-wrap">
                <h3>{{ activeDiscussion.title }}</h3>
                <div class="theatre-badges">
                  <el-tag size="small" :type="statusTagType(activeDiscussion.status)">{{ statusLabel(activeDiscussion.status) }}</el-tag>
                  <el-tag size="small" effect="plain">轮次 {{ activeDiscussion.currentRound }} / {{ activeDiscussion.maxRounds }}</el-tag>
                  <el-tag size="small" type="info" effect="plain">累计 {{ activeDiscussion.totalTokens }} Tokens</el-tag>
                </div>
              </div>
              <div class="theatre-seats">
                <span
                  v-for="(p, idx) in activeDiscussion.participants"
                  :key="idx"
                  class="seat-pill"
                  :class="{
                    speaking: activeDiscussion.status !== 'COMPLETED' && idx === activeDiscussion.nextSpeakerIndex
                  }"
                >
                  {{ p.name }}
                  <small v-if="p.profileId">· {{ resolveModelLabel(p.profileId) }}</small>
                </span>
              </div>
              <div class="theatre-topic"><strong>议题：</strong>{{ activeDiscussion.topic }}</div>
            </div>

            <div ref="discScrollRef" class="theatre-stream">
              <el-empty
                v-if="discussionMessages.length === 0"
                description="圆桌已就绪！点击下方「下一位 AI 发言」或「自动推进本轮」观看多个 AI 自主接力讨论。"
                :image-size="76"
              />
              <div
                v-for="msg in discussionMessages"
                :key="msg.messageId"
                class="disc-card"
                :class="discCardClass(msg)"
              >
                <div class="disc-card-head">
                  <div class="speaker-info">
                    <el-tag size="small" :type="speakerTagType(msg)" effect="dark">{{ msg.speakerName }}</el-tag>
                    <el-tag v-if="msg.modelName" size="small" effect="plain">{{ msg.modelName }}</el-tag>
                    <span class="round-tag">第 {{ msg.roundNo }} 轮</span>
                  </div>
                  <div v-if="msg.tokenUsed > 0" class="speaker-telemetry">
                    {{ msg.tokenUsed }} tokens · {{ msg.latencyMs }} ms
                  </div>
                </div>
                <div class="disc-card-body" v-html="renderSafeMarkdown(msg.content)"></div>
              </div>

              <div v-if="advancingTurn" class="disc-card is-loading">
                <div class="disc-card-head">
                  <el-tag size="small" type="primary">
                    正在轮到「{{ nextSpeakerName }}」发言…
                  </el-tag>
                </div>
                <div class="disc-card-body placeholder">正在结合前方各位 AI 与学习者的观点组织回应…</div>
              </div>
            </div>

            <!-- 底部操作台 -->
            <div class="theatre-dock">
              <div class="dock-interject">
                <el-input
                  v-model="interjectInput"
                  placeholder="随时暂停并向各位 AI 插话引导（例如：请用具体数字举例说明边界情况！）"
                  size="default"
                  @keyup.enter="handleInterject"
                >
                  <template #append>
                    <el-button :loading="interjecting" :disabled="!interjectInput.trim()" @click="handleInterject">
                      插话引导
                    </el-button>
                  </template>
                </el-input>
              </div>
              <div class="dock-actions">
                <div class="dock-left-btns">
                  <el-button
                    type="primary"
                    :loading="advancingTurn && !autoRunning"
                    :disabled="autoRunning || activeDiscussion.status === 'COMPLETED'"
                    @click="handleStepNextTurn"
                  >
                    下一位 AI 发言 ({{ nextSpeakerName }})
                  </el-button>
                  <el-button
                    v-if="!autoRunning"
                    type="success"
                    plain
                    :disabled="advancingTurn || activeDiscussion.status === 'COMPLETED'"
                    @click="handleAutoRunRound"
                  >
                    自动推进本轮
                  </el-button>
                  <el-button v-else type="warning" @click="stopAutoRun">
                    停止自动推进
                  </el-button>
                </div>
                <div class="dock-right-btns">
                  <el-button
                    plain
                    :loading="summarizingDisc"
                    :disabled="discussionMessages.length === 0 || autoRunning"
                    @click="handleSummarizeDiscussion"
                  >
                    生成精讲总结
                  </el-button>
                  <el-button
                    type="primary"
                    plain
                    :loading="extractingCards"
                    :disabled="discussionMessages.length === 0 || autoRunning"
                    @click="openToCardsDialog"
                  >
                    一键提炼闪卡
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </main>
      </div>

      <!-- ==================== 模式 3：双模型同题竞技场 (Arena) ==================== -->
      <div v-else class="arena-workspace">
        <el-card shadow="never" class="arena-setup-card">
          <div class="arena-controls">
            <div class="arena-side-select">
              <span class="arena-badge left">选手 A</span>
              <el-select v-model="arenaForm.leftProfileId" clearable placeholder="自动选择主模型" style="width: 240px">
                <el-option
                  v-for="m in availableModels"
                  :key="m.profileId"
                  :label="`${m.profileName} (${m.modelName})`"
                  :value="m.profileId"
                />
              </el-select>
            </div>
            <span class="vs-label">VS</span>
            <div class="arena-side-select">
              <span class="arena-badge right">选手 B</span>
              <el-select v-model="arenaForm.rightProfileId" clearable placeholder="自动选择备模型" style="width: 240px">
                <el-option
                  v-for="m in availableModels"
                  :key="m.profileId"
                  :label="`${m.profileName} (${m.modelName})`"
                  :value="m.profileId"
                />
              </el-select>
            </div>
          </div>

          <div class="arena-prompt-box">
            <el-input
              v-model="arenaForm.prompt"
              type="textarea"
              :rows="3"
              maxlength="2000"
              show-word-limit
              placeholder="输入同一道难题、概念对比或代码题，让两款模型同台并发作答并横向对比解答质量、速度与 Token 消耗…"
            />
            <div class="arena-submit-row">
              <span class="arena-tip">并发调用两款模型（单次对决消耗 2 次配额，失败侧自动退还配额）</span>
              <el-button type="primary" size="large" :loading="arenaLoading" :disabled="!arenaForm.prompt.trim()" @click="handleRunArena">
                开始双模型并行对决
              </el-button>
            </div>
          </div>
        </el-card>

        <el-row v-if="arenaResult" :gutter="18" class="arena-results">
          <el-col :xs="24" :lg="12">
            <el-card shadow="never" class="arena-result-card left-card">
              <template #header>
                <div class="arena-card-head">
                  <div>
                    <el-tag type="primary" effect="dark" size="small">选手 A</el-tag>
                    <strong class="ml-8">{{ arenaResult.left.profileName || arenaResult.left.modelName || '模型 A' }}</strong>
                    <el-tag v-if="arenaResult.left.fallbackUsed" type="warning" size="small" class="ml-8">已降级</el-tag>
                  </div>
                  <div class="arena-metrics">
                    <span>{{ arenaResult.left.latencyMs }} ms</span>
                    <span>{{ arenaResult.left.totalTokens }} tokens</span>
                  </div>
                </div>
              </template>
              <el-alert v-if="!arenaResult.left.success" type="error" :closable="false" :title="arenaResult.left.errorMsg" />
              <div v-else class="arena-markdown" v-html="renderSafeMarkdown(arenaResult.left.content || '')"></div>
            </el-card>
          </el-col>

          <el-col :xs="24" :lg="12">
            <el-card shadow="never" class="arena-result-card right-card">
              <template #header>
                <div class="arena-card-head">
                  <div>
                    <el-tag type="success" effect="dark" size="small">选手 B</el-tag>
                    <strong class="ml-8">{{ arenaResult.right.profileName || arenaResult.right.modelName || '模型 B' }}</strong>
                    <el-tag v-if="arenaResult.right.fallbackUsed" type="warning" size="small" class="ml-8">已降级</el-tag>
                  </div>
                  <div class="arena-metrics">
                    <span>{{ arenaResult.right.latencyMs }} ms</span>
                    <span>{{ arenaResult.right.totalTokens }} tokens</span>
                  </div>
                </div>
              </template>
              <el-alert v-if="!arenaResult.right.success" type="error" :closable="false" :title="arenaResult.right.errorMsg" />
              <div v-else class="arena-markdown" v-html="renderSafeMarkdown(arenaResult.right.content || '')"></div>
            </el-card>
          </el-col>
        </el-row>
      </div>
    </div>

    <!-- 圆桌提炼复习闪卡弹窗 -->
    <el-dialog v-model="toCardsDialogVisible" title="从多 AI 圆桌一键提炼复习闪卡" width="680px" destroy-on-close>
      <el-form label-width="115px" inline>
        <el-form-item label="目标科目">
          <el-select v-model="toCardsForm.subjectId" clearable placeholder="选科目可直接入草稿箱" style="width: 200px">
            <el-option v-for="sub in subjectList" :key="sub.subjectId" :label="sub.subjectName" :value="sub.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="提炼张数">
          <el-input-number v-model="toCardsForm.maxCards" :min="1" :max="8" />
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="toCardsForm.saveAsDraft">同时写入待审核草稿箱</el-checkbox>
        </el-form-item>
      </el-form>

      <div class="extract-action-row">
        <el-button type="primary" :loading="extractingCards" @click="handleExtractCards">
          开始提炼闪卡
        </el-button>
      </div>

      <div v-if="extractedResult" class="extracted-cards-list">
        <el-alert
          :type="extractedResult.savedToDraft ? 'success' : 'info'"
          :closable="false"
          :title="extractedResult.savedToDraft
            ? `已提炼 ${extractedResult.cardCount} 张闪卡，并自动提交至科目待审核草稿箱`
            : `已提炼 ${extractedResult.cardCount} 张闪卡预览（未选择目标科目或未勾选入库）`"
          class="mb-12"
        />
        <div v-for="(c, i) in extractedResult.cards" :key="i" class="preview-card-item">
          <div class="preview-front"><strong>Q{{ i + 1 }}：</strong>{{ c.frontContent }}</div>
          <div class="preview-back"><strong>A：</strong>{{ c.backContent }}</div>
          <div class="preview-tags">
            <el-tag size="small" type="warning" effect="plain">难度 {{ c.difficultyLevel }}</el-tag>
            <el-tag v-for="(t, ti) in c.tags" :key="ti" size="small" effect="plain">{{ t }}</el-tag>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import LearnSubpageHeader from '@/views/learn/components/LearnSubpageHeader.vue'
import { getAiQuota, type AiQuotaVO } from '@/api/ai'
import { getSubjectList } from '@/api/learn'
import {
  createTutorSession,
  deleteTutorSession,
  listTutorMessages,
  listTutorSessions,
  sendTutorMessage,
  type TutorMessageVO,
  type TutorSessionVO
} from '@/api/tutor'
import {
  advanceDiscussionTurn,
  clearTutorSessionSummary,
  compareArenaModels,
  createDiscussionSession,
  deleteDiscussionSession,
  extractDiscussionCards,
  getDiscussionDetail,
  interjectDiscussion,
  listAvailableAiModels,
  listDiscussionScripts,
  listDiscussionSessions,
  streamTutorMessage,
  summarizeDiscussion,
  summarizeTutorSession,
  updateTutorSessionSettings,
  type AiModelProfileVO,
  type ArenaCompareVO,
  type DiscussionMessageVO,
  type DiscussionParticipantDTO,
  type DiscussionScriptItem,
  type DiscussionSessionVO,
  type DiscussionToCardsVO
} from '@/api/aiGateway'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import { readStoredStageCode } from '@/utils/stageWorkspace'

const route = useRoute()

const activeMode = ref<'tutor' | 'roundtable' | 'arena'>('roundtable')
const modeOptions = [
  { label: '单 AI 深度私教', value: 'tutor' },
  { label: '多 AI 自主圆桌', value: 'roundtable' },
  { label: '双模型竞技场', value: 'arena' }
]

const quotaInfo = ref<AiQuotaVO | null>(null)
const availableModels = ref<AiModelProfileVO[]>([])
const discussionScripts = ref<DiscussionScriptItem[]>([])
const subjectList = ref<Array<{ subjectId: number; subjectName: string }>>([])

const resolveModelLabel = (profileId?: number | null) => {
  if (!profileId) return '默认路由模型'
  const found = availableModels.value.find((m) => m.profileId === profileId)
  return found ? `${found.profileName} (${found.modelName})` : `模型 #${profileId}`
}

// ==================== 模式 1：单 AI 私教状态 ====================
const tutorSessions = ref<TutorSessionVO[]>([])
const activeTutorId = ref<number | null>(null)
const tutorMessages = ref<TutorMessageVO[]>([])
const newTutorMode = ref('SOCRATIC')
const tutorModelId = ref<number | null>(null)
const tutorUseRag = ref(true)
const tutorUseStream = ref(true)
const tutorInput = ref('')
const tutorSending = ref(false)
const tutorStreamBuffer = ref('')
const summarizingTutor = ref(false)
const tutorScrollRef = ref<HTMLElement | null>(null)
let streamAbortController: AbortController | null = null

const activeTutorSession = computed(() => tutorSessions.value.find((s) => s.sessionId === activeTutorId.value) || null)

const modeLabel = (mode: string) => {
  if (mode === 'QA') return '直接答疑'
  if (mode === 'EXAMPLE') return '举例讲解'
  return '苏格拉底'
}

const scrollTutorBottom = async () => {
  await nextTick()
  if (tutorScrollRef.value) {
    tutorScrollRef.value.scrollTop = tutorScrollRef.value.scrollHeight
  }
}

const loadTutorSessions = async () => {
  try {
    const res = await listTutorSessions()
    tutorSessions.value = res.data || []
    if (tutorSessions.value.length > 0 && !activeTutorId.value) {
      await selectTutorSession(tutorSessions.value[0].sessionId)
    }
  } catch {
    tutorSessions.value = []
  }
}

const selectTutorSession = async (sessionId: number) => {
  activeTutorId.value = sessionId
  const s = tutorSessions.value.find((item) => item.sessionId === sessionId)
  tutorModelId.value = s?.profileId ?? null
  try {
    const res = await listTutorMessages(sessionId)
    tutorMessages.value = res.data || []
    await scrollTutorBottom()
  } catch {
    tutorMessages.value = []
  }
}

const handleCreateTutor = async () => {
  const cardIdParam = route.query.cardId ? Number(route.query.cardId) : null
  const res = await createTutorSession({
    cardId: Number.isFinite(cardIdParam) && cardIdParam ? cardIdParam : null,
    mode: newTutorMode.value,
    profileId: tutorModelId.value
  })
  tutorSessions.value.unshift(res.data)
  await selectTutorSession(res.data.sessionId)
  ElMessage.success('已创建新的私教会话')
}

const handleDeleteTutor = async (sessionId: number) => {
  try {
    await ElMessageBox.confirm('确定删除该私教会话及全部聊天记录？', '提示', { type: 'warning' })
  } catch {
    return
  }
  await deleteTutorSession(sessionId)
  tutorSessions.value = tutorSessions.value.filter((s) => s.sessionId !== sessionId)
  if (activeTutorId.value === sessionId) {
    activeTutorId.value = tutorSessions.value.length > 0 ? tutorSessions.value[0].sessionId : null
    if (activeTutorId.value) {
      await selectTutorSession(activeTutorId.value)
    } else {
      tutorMessages.value = []
    }
  }
  ElMessage.success('会话已删除')
}

const handleSwitchTutorModel = async (profileId: number | null) => {
  if (!activeTutorId.value) return
  const res = await updateTutorSessionSettings(activeTutorId.value, { profileId: profileId || 0 })
  const idx = tutorSessions.value.findIndex((s) => s.sessionId === activeTutorId.value)
  if (idx >= 0) tutorSessions.value[idx] = res.data
  ElMessage.success('模型已切换，历史对话与 L2 记忆无缝保留')
}

const handleSwitchTutorMode = async (mode: string) => {
  if (!activeTutorId.value) return
  const res = await updateTutorSessionSettings(activeTutorId.value, { mode })
  const idx = tutorSessions.value.findIndex((s) => s.sessionId === activeTutorId.value)
  if (idx >= 0) tutorSessions.value[idx] = res.data
  ElMessage.success(`已切换为「${modeLabel(mode)}」模式`)
}

const handleManualSummarizeTutor = async () => {
  if (!activeTutorId.value) return
  summarizingTutor.value = true
  try {
    const res = await summarizeTutorSession(activeTutorId.value)
    const idx = tutorSessions.value.findIndex((s) => s.sessionId === activeTutorId.value)
    if (idx >= 0) tutorSessions.value[idx] = res.data
    ElMessage.success('已生成最新 L2 滚动压缩摘要')
  } finally {
    summarizingTutor.value = false
  }
}

const handleClearTutorSummary = async () => {
  if (!activeTutorId.value) return
  const res = await clearTutorSessionSummary(activeTutorId.value)
  const idx = tutorSessions.value.findIndex((s) => s.sessionId === activeTutorId.value)
  if (idx >= 0) tutorSessions.value[idx] = res.data
  ElMessage.success('L2 摘要记忆已清空')
}

const stopTutorStream = () => {
  streamAbortController?.abort()
  streamAbortController = null
  tutorSending.value = false
}

const handleSendTutor = async () => {
  const content = tutorInput.value.trim()
  if (!content || !activeTutorId.value || tutorSending.value) return
  const sessionId = activeTutorId.value
  const stageCode = readStoredStageCode() || undefined
  tutorInput.value = ''
  tutorSending.value = true
  tutorStreamBuffer.value = ''

  try {
    if (tutorUseStream.value) {
      streamAbortController = new AbortController()
      let gotDone = false
      await streamTutorMessage(
        sessionId,
        { content, stageCode, profileId: tutorModelId.value, useRag: tutorUseRag.value },
        {
          onDelta: (chunk) => {
            tutorStreamBuffer.value += chunk
            scrollTutorBottom()
          },
          onDone: (reply) => {
            gotDone = true
            tutorMessages.value.push(reply.userMessage, reply.assistantMessage)
            if (activeTutorSession.value) {
              activeTutorSession.value.messageCount = reply.messageCount
              if (reply.summaryText) activeTutorSession.value.summaryText = reply.summaryText
            }
            if (quotaInfo.value && typeof reply.remainingToday === 'number') {
              quotaInfo.value.remainingToday = reply.remainingToday
            }
            if (reply.fallbackUsed) {
              ElMessage.info(`主模型暂不可用，已自动故障转移至 ${reply.modelName}`)
            }
            scrollTutorBottom()
          },
          onError: (msg) => {
            ElMessage.warning(msg)
          }
        },
        streamAbortController.signal
      )
      if (!gotDone) {
        await selectTutorSession(sessionId)
      }
    } else {
      const res = await sendTutorMessage(sessionId, content, stageCode, tutorModelId.value, tutorUseRag.value)
      tutorMessages.value.push(res.data.userMessage, res.data.assistantMessage)
      if (activeTutorSession.value) {
        activeTutorSession.value.messageCount = res.data.messageCount
        if (res.data.summaryText) activeTutorSession.value.summaryText = res.data.summaryText
      }
      if (quotaInfo.value && typeof res.data.remainingToday === 'number') {
        quotaInfo.value.remainingToday = res.data.remainingToday
      }
      await scrollTutorBottom()
    }
  } catch (err: any) {
    if (err?.name !== 'AbortError') {
      ElMessage.error('发送追问失败，请检查模型配置或稍后重试')
    }
  } finally {
    tutorSending.value = false
    tutorStreamBuffer.value = ''
    streamAbortController = null
  }
}

// ==================== 模式 2：多 AI 自主协同圆桌状态 ====================
const discussionSessions = ref<DiscussionSessionVO[]>([])
const activeDiscussion = ref<DiscussionSessionVO | null>(null)
const discussionMessages = ref<DiscussionMessageVO[]>([])
const showNewRoundtableForm = ref(true)
const creatingDisc = ref(false)
const advancingTurn = ref(false)
const autoRunning = ref(false)
let autoStopRequested = false
const interjectInput = ref('')
const interjecting = ref(false)
const summarizingDisc = ref(false)
const discScrollRef = ref<HTMLElement | null>(null)

const createDiscForm = reactive<{
  scriptCode: string
  topic: string
  maxRounds: number
  subjectId: number | null
  participants: DiscussionParticipantDTO[]
}>({
  scriptCode: 'EXAM_TRIO',
  topic: '',
  maxRounds: 3,
  subjectId: null,
  participants: []
})

// 提炼闪卡弹窗
const toCardsDialogVisible = ref(false)
const extractingCards = ref(false)
const extractedResult = ref<DiscussionToCardsVO | null>(null)
const toCardsForm = reactive<{ subjectId: number | null; maxCards: number; saveAsDraft: boolean }>({
  subjectId: null,
  maxCards: 3,
  saveAsDraft: true
})

const nextSpeakerName = computed(() => {
  const d = activeDiscussion.value
  if (!d || !d.participants || d.participants.length === 0) return 'AI'
  const idx = (d.nextSpeakerIndex || 0) % d.participants.length
  return d.participants[idx]?.name || 'AI'
})

const statusLabel = (st: string) => {
  if (st === 'RUNNING') return '讨论中'
  if (st === 'COMPLETED') return '已收尾'
  if (st === 'PAUSED') return '已暂停'
  return '待开始'
}

const statusTagType = (st: string): 'primary' | 'success' | 'warning' | 'info' => {
  if (st === 'RUNNING') return 'primary'
  if (st === 'COMPLETED') return 'success'
  if (st === 'PAUSED') return 'warning'
  return 'info'
}

const discCardClass = (msg: DiscussionMessageVO) => {
  if (msg.speakerType === 'USER') return 'is-learner'
  if (msg.speakerType === 'SUMMARY') return 'is-summary'
  return 'is-agent'
}

const speakerTagType = (msg: DiscussionMessageVO): 'primary' | 'success' | 'warning' | 'danger' | 'info' => {
  if (msg.speakerType === 'USER') return 'success'
  if (msg.speakerType === 'SUMMARY') return 'warning'
  return 'primary'
}

const scrollDiscBottom = async () => {
  await nextTick()
  if (discScrollRef.value) {
    discScrollRef.value.scrollTop = discScrollRef.value.scrollHeight
  }
}

const selectScriptTemplate = (script: DiscussionScriptItem) => {
  createDiscForm.scriptCode = script.code
  createDiscForm.participants = (script.roles || []).map((r, idx) => ({
    name: r.name,
    roleKey: r.roleKey,
    personaPrompt: r.personaPrompt,
    profileId: r.defaultProfileId ?? availableModels.value[idx % Math.max(1, availableModels.value.length)]?.profileId ?? null
  }))
}

const addCustomSeat = () => {
  createDiscForm.participants.push({
    name: `AI 观察员 ${createDiscForm.participants.length + 1}`,
    roleKey: `AGENT_${createDiscForm.participants.length + 1}`,
    personaPrompt: '结合实战考题补充易忽略的细节与速记技巧',
    profileId: null
  })
}

const loadDiscussionSessions = async () => {
  try {
    const res = await listDiscussionSessions()
    discussionSessions.value = res.data || []
  } catch {
    discussionSessions.value = []
  }
}

const selectDiscussion = async (discussionId: number) => {
  autoStopRequested = true
  autoRunning.value = false
  showNewRoundtableForm.value = false
  const res = await getDiscussionDetail(discussionId)
  activeDiscussion.value = res.data.session
  discussionMessages.value = res.data.messages || []
  await scrollDiscBottom()
}

const handleCreateDiscussion = async (autoRunFirstRound: boolean) => {
  if (!createDiscForm.topic.trim()) {
    ElMessage.warning('请先输入要讨论的议题或题目')
    return
  }
  creatingDisc.value = true
  try {
    const cardIdParam = route.query.cardId ? Number(route.query.cardId) : null
    const res = await createDiscussionSession({
      topic: createDiscForm.topic.trim(),
      scriptCode: createDiscForm.scriptCode,
      cardId: Number.isFinite(cardIdParam) && cardIdParam ? cardIdParam : null,
      subjectId: createDiscForm.subjectId,
      maxRounds: createDiscForm.maxRounds,
      participants: createDiscForm.participants
    })
    activeDiscussion.value = res.data.session
    discussionMessages.value = res.data.messages || []
    discussionSessions.value.unshift(res.data.session)
    showNewRoundtableForm.value = false
    createDiscForm.topic = ''
    ElMessage.success('多 AI 协同圆桌已创建')
    if (autoRunFirstRound) {
      await handleAutoRunRound()
    }
  } finally {
    creatingDisc.value = false
  }
}

const syncDiscussionInList = (session: DiscussionSessionVO) => {
  const idx = discussionSessions.value.findIndex((d) => d.discussionId === session.discussionId)
  if (idx >= 0) {
    discussionSessions.value[idx] = session
  }
}

const handleStepNextTurn = async (): Promise<boolean> => {
  if (!activeDiscussion.value) return false
  advancingTurn.value = true
  try {
    const res = await advanceDiscussionTurn(activeDiscussion.value.discussionId)
    activeDiscussion.value = res.data.session
    syncDiscussionInList(res.data.session)
    if (res.data.message) {
      discussionMessages.value.push(res.data.message)
      await scrollDiscBottom()
    }
    if (quotaInfo.value && typeof res.data.remainingToday === 'number') {
      quotaInfo.value.remainingToday = res.data.remainingToday
    }
    if (res.data.finished && res.data.finishReason) {
      ElMessage.info(res.data.finishReason)
      return false
    }
    return true
  } catch {
    return false
  } finally {
    advancingTurn.value = false
  }
}

const handleAutoRunRound = async () => {
  if (!activeDiscussion.value || autoRunning.value) return
  const seatCount = Math.max(2, activeDiscussion.value.participants?.length || 2)
  const startIdx = activeDiscussion.value.nextSpeakerIndex || 0
  const stepsToRun = seatCount - startIdx
  autoRunning.value = true
  autoStopRequested = false
  try {
    for (let i = 0; i < stepsToRun; i++) {
      if (autoStopRequested || !activeDiscussion.value || activeDiscussion.value.status === 'COMPLETED') {
        break
      }
      const ok = await handleStepNextTurn()
      if (!ok) break
    }
  } finally {
    autoRunning.value = false
  }
}

const stopAutoRun = () => {
  autoStopRequested = true
  ElMessage.info('将在当前这位 AI 发言结束后暂停自动推进')
}

const handleInterject = async () => {
  const content = interjectInput.value.trim()
  if (!content || !activeDiscussion.value) return
  interjecting.value = true
  try {
    const res = await interjectDiscussion(activeDiscussion.value.discussionId, content, 1)
    activeDiscussion.value = res.data.session
    discussionMessages.value = res.data.messages || []
    syncDiscussionInList(res.data.session)
    interjectInput.value = ''
    await scrollDiscBottom()
    ElMessage.success('插话已注入公共上下文，下一位 AI 将直接回应你的引导')
  } finally {
    interjecting.value = false
  }
}

const handleSummarizeDiscussion = async () => {
  if (!activeDiscussion.value) return
  summarizingDisc.value = true
  try {
    const res = await summarizeDiscussion(activeDiscussion.value.discussionId)
    activeDiscussion.value = res.data
    syncDiscussionInList(res.data)
    await selectDiscussion(res.data.discussionId)
    ElMessage.success('圆桌精讲总结已生成')
  } finally {
    summarizingDisc.value = false
  }
}

const openToCardsDialog = () => {
  toCardsForm.subjectId = activeDiscussion.value?.subjectId ?? null
  extractedResult.value = null
  toCardsDialogVisible.value = true
}

const handleExtractCards = async () => {
  if (!activeDiscussion.value) return
  extractingCards.value = true
  try {
    const res = await extractDiscussionCards(activeDiscussion.value.discussionId, {
      subjectId: toCardsForm.subjectId,
      maxCards: toCardsForm.maxCards,
      saveAsDraft: toCardsForm.saveAsDraft
    })
    extractedResult.value = res.data
    ElMessage.success(`成功提炼 ${res.data.cardCount} 张复习闪卡`)
  } finally {
    extractingCards.value = false
  }
}

const handleDeleteDiscussion = async (discussionId: number) => {
  try {
    await ElMessageBox.confirm('确定删除该多 AI 圆桌会话及全部发言记录？', '提示', { type: 'warning' })
  } catch {
    return
  }
  await deleteDiscussionSession(discussionId)
  discussionSessions.value = discussionSessions.value.filter((d) => d.discussionId !== discussionId)
  if (activeDiscussion.value?.discussionId === discussionId) {
    activeDiscussion.value = null
    discussionMessages.value = []
    showNewRoundtableForm.value = true
  }
  ElMessage.success('圆桌会话已删除')
}

// ==================== 模式 3：双模型同题竞技场 ====================
const arenaLoading = ref(false)
const arenaResult = ref<ArenaCompareVO | null>(null)
const arenaForm = reactive<{
  prompt: string
  leftProfileId: number | null
  rightProfileId: number | null
}>({
  prompt: '',
  leftProfileId: null,
  rightProfileId: null
})

const handleRunArena = async () => {
  if (!arenaForm.prompt.trim()) return
  arenaLoading.value = true
  arenaResult.value = null
  try {
    const cardIdParam = route.query.cardId ? Number(route.query.cardId) : null
    const res = await compareArenaModels({
      prompt: arenaForm.prompt.trim(),
      cardId: Number.isFinite(cardIdParam) && cardIdParam ? cardIdParam : null,
      leftProfileId: arenaForm.leftProfileId,
      rightProfileId: arenaForm.rightProfileId,
      stageCode: readStoredStageCode() || undefined
    })
    arenaResult.value = res.data
    if (quotaInfo.value && typeof res.data.remainingToday === 'number') {
      quotaInfo.value.remainingToday = res.data.remainingToday
    }
  } finally {
    arenaLoading.value = false
  }
}

onMounted(async () => {
  if (route.query.mode === 'tutor' || route.query.mode === 'roundtable' || route.query.mode === 'arena') {
    activeMode.value = route.query.mode
  }
  const incomingTopic = typeof route.query.topic === 'string' ? route.query.topic.trim() : ''
  if (incomingTopic) {
    tutorInput.value = incomingTopic
    createDiscForm.topic = incomingTopic
    arenaForm.prompt = incomingTopic
  }
  const incomingSubjectId = Number(route.query.subjectId)
  if (Number.isFinite(incomingSubjectId) && incomingSubjectId > 0) {
    createDiscForm.subjectId = incomingSubjectId
  }
  try {
    const [quotaRes, modelRes, scriptRes, subRes] = await Promise.allSettled([
      getAiQuota(),
      listAvailableAiModels(),
      listDiscussionScripts(),
      getSubjectList()
    ])
    if (quotaRes.status === 'fulfilled') quotaInfo.value = quotaRes.value.data
    if (modelRes.status === 'fulfilled') {
      availableModels.value = modelRes.value.data || []
      if (availableModels.value.length >= 1) arenaForm.leftProfileId = availableModels.value[0].profileId
      if (availableModels.value.length >= 2) arenaForm.rightProfileId = availableModels.value[1].profileId
    }
    if (scriptRes.status === 'fulfilled') {
      discussionScripts.value = scriptRes.value.data || []
      if (discussionScripts.value.length > 0) {
        selectScriptTemplate(discussionScripts.value[0])
      }
    }
    if (subRes.status === 'fulfilled') {
      subjectList.value = subRes.value.data || []
    }
  } catch {
    // 静默兜底
  }
  await Promise.all([loadTutorSessions(), loadDiscussionSessions()])
})

onBeforeUnmount(() => {
  autoStopRequested = true
  streamAbortController?.abort()
})
</script>

<style scoped lang="scss">
.ai-hub-page {
  min-height: 100vh;
  background: #f4f6fb;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.hub-container {
  max-width: min(1680px, 95vw);
  margin: 18px auto 28px;
  padding: 0 20px;
}

/* ==================== 通用侧栏 + 主面板 ==================== */
.tutor-workspace {
  display: grid;
  grid-template-columns: 250px 1fr 290px;
  gap: 16px;
  height: calc(100vh - 110px);
  min-height: 620px;
}

.roundtable-workspace {
  display: grid;
  grid-template-columns: 260px 1fr;
  gap: 16px;
  height: calc(100vh - 110px);
  min-height: 640px;
}

.side-panel,
.chat-main,
.memory-panel,
.roundtable-main {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #e6ebf5;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.side-header {
  padding: 14px 16px;
  border-bottom: 1px solid #eef1f7;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.side-title {
  font-weight: 700;
  color: #1e293b;
}

.create-quick-bar {
  padding: 10px 12px 0;
}

.session-list {
  flex: 1;
  overflow-y: auto;
  padding: 10px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.session-item {
  position: relative;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid #eef1f7;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    background: #f8faff;
    border-color: #c7d2fe;
  }

  &.active {
    background: #eef2ff;
    border-color: #6366f1;
  }

  .session-title {
    font-size: 13px;
    font-weight: 600;
    color: #1e293b;
    margin-bottom: 6px;
    padding-right: 34px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .session-meta {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 12px;
    color: #64748b;
  }

  .del-btn {
    position: absolute;
    right: 6px;
    top: 8px;
    opacity: 0;
  }

  &:hover .del-btn {
    opacity: 1;
  }
}

/* ==================== 单 AI 私教 ==================== */
.chat-topbar {
  padding: 12px 16px;
  border-bottom: 1px solid #eef1f7;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.chat-title {
  font-weight: 700;
  color: #1e293b;
}

.topbar-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 18px 20px;
}

.msg-row {
  margin-bottom: 18px;

  &.is-user {
    display: flex;
    flex-direction: column;
    align-items: flex-end;

    .msg-bubble {
      background: #eef2ff;
      border-color: #c7d2fe;
    }
  }

  &.is-ai {
    display: flex;
    flex-direction: column;
    align-items: flex-start;

    .msg-bubble {
      background: #f8fafc;
      border-color: #e2e8f0;
    }
  }
}

.msg-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 12px;
  color: #64748b;
}

.msg-author {
  font-weight: 600;
}

.msg-stat {
  font-size: 11px;
  color: #94a3b8;
}

.msg-bubble {
  max-width: 86%;
  padding: 12px 16px;
  border-radius: 12px;
  border: 1px solid transparent;
  font-size: 14px;
  line-height: 1.75;
  color: #1e293b;
  word-break: break-word;

  &.placeholder {
    color: #94a3b8;
    font-style: italic;
  }
}

.rag-sources {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  font-size: 12px;
  color: #64748b;
}

.chat-composer {
  padding: 12px 16px;
  border-top: 1px solid #eef1f7;
  background: #fafbfe;
}

.composer-ops {
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.composer-tip {
  font-size: 12px;
  color: #94a3b8;
}

.composer-btns {
  display: flex;
  gap: 8px;
}

/* ==================== L2 记忆面板 ==================== */
.memory-header {
  padding: 14px 16px;
  border-bottom: 1px solid #eef1f7;
  font-weight: 700;
  color: #1e293b;
}

.memory-content {
  flex: 1;
  overflow-y: auto;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.memory-card {
  padding: 12px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}

.memory-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.memory-card-title {
  font-size: 13px;
  font-weight: 700;
  color: #334155;
  margin-bottom: 6px;
}

.memory-metric {
  font-size: 12px;
  color: #475569;
  line-height: 1.7;
}

.summary-text-box {
  font-size: 12px;
  line-height: 1.7;
  color: #1e293b;
  white-space: pre-wrap;
  background: #fff;
  padding: 10px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  max-height: 240px;
  overflow-y: auto;
}

.summary-empty-box,
.memory-desc {
  font-size: 12px;
  line-height: 1.6;
  color: #64748b;
}

.memory-actions {
  margin-top: 10px;
  display: flex;
  gap: 8px;
}

/* ==================== 多 AI 圆桌配置与剧场 ==================== */
.setup-panel {
  padding: 22px 26px;
  overflow-y: auto;
}

.setup-header {
  margin-bottom: 18px;

  h2 {
    margin: 0 0 6px;
    font-size: 20px;
    color: #0f172a;
  }

  p {
    margin: 0;
    font-size: 13px;
    color: #64748b;
  }
}

.script-cards-row {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 12px;
  width: 100%;
}

.script-pick-card {
  padding: 12px 14px;
  border-radius: 10px;
  border: 1.5px solid #e2e8f0;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    border-color: #818cf8;
  }

  &.active {
    border-color: #4f46e5;
    background: #eef2ff;
  }

  .sc-name {
    font-weight: 700;
    color: #1e293b;
    margin-bottom: 4px;
  }

  .sc-desc {
    font-size: 12px;
    color: #64748b;
    line-height: 1.5;
    margin-bottom: 8px;
  }

  .sc-roles {
    display: flex;
    gap: 6px;
    flex-wrap: wrap;
  }
}

.field-hint {
  margin-left: 10px;
  font-size: 12px;
  color: #94a3b8;
}

.seat-editor-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.seat-editor-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 8px 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
}

.theatre-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.theatre-header {
  padding: 14px 18px;
  border-bottom: 1px solid #eef1f7;
  background: #fafbfe;
}

.theatre-title-wrap {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;

  h3 {
    margin: 0;
    font-size: 17px;
    color: #0f172a;
  }
}

.theatre-badges {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.theatre-seats {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 10px;
}

.seat-pill {
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 12px;
  background: #f1f5f9;
  color: #475569;
  border: 1px solid #e2e8f0;

  &.speaking {
    background: #eef2ff;
    color: #4338ca;
    border-color: #6366f1;
    font-weight: 600;
  }
}

.theatre-topic {
  margin-top: 8px;
  font-size: 13px;
  color: #334155;
  line-height: 1.5;
}

.theatre-stream {
  flex: 1;
  overflow-y: auto;
  padding: 16px 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.disc-card {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  background: #fff;

  &.is-agent {
    border-left: 4px solid #6366f1;
  }

  &.is-learner {
    background: #f0fdf4;
    border-left: 4px solid #10b981;
  }

  &.is-summary {
    background: #fffbeb;
    border-left: 4px solid #f59e0b;
  }
}

.disc-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  gap: 8px;
  flex-wrap: wrap;
}

.speaker-info {
  display: flex;
  align-items: center;
  gap: 8px;
}

.round-tag,
.speaker-telemetry {
  font-size: 12px;
  color: #94a3b8;
}

.disc-card-body {
  font-size: 14px;
  line-height: 1.75;
  color: #1e293b;
  word-break: break-word;

  &.placeholder {
    color: #94a3b8;
    font-style: italic;
  }
}

.theatre-dock {
  padding: 12px 18px;
  border-top: 1px solid #eef1f7;
  background: #fafbfe;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.dock-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.dock-left-btns,
.dock-right-btns {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

/* ==================== 双模型竞技场 ==================== */
.arena-workspace {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.arena-setup-card {
  border-radius: 14px;
}

.arena-controls {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 18px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.arena-side-select {
  display: flex;
  align-items: center;
  gap: 10px;
}

.arena-badge {
  padding: 4px 10px;
  border-radius: 8px;
  font-size: 12px;
  font-weight: 700;
  color: #fff;

  &.left {
    background: #4f46e5;
  }

  &.right {
    background: #10b981;
  }
}

.vs-label {
  font-size: 18px;
  font-weight: 800;
  color: #f59e0b;
}

.arena-submit-row {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.arena-tip {
  font-size: 12px;
  color: #64748b;
}

.arena-result-card {
  border-radius: 14px;
  min-height: 360px;

  &.left-card {
    border-top: 3px solid #4f46e5;
  }

  &.right-card {
    border-top: 3px solid #10b981;
  }
}

.arena-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.ml-8 {
  margin-left: 8px;
}

.arena-metrics {
  display: flex;
  gap: 12px;
  font-size: 12px;
  color: #64748b;
}

.arena-markdown {
  font-size: 14px;
  line-height: 1.8;
  color: #1e293b;
  word-break: break-word;
}

/* ==================== 闪卡提炼预览 ==================== */
.extract-action-row {
  margin-bottom: 14px;
}

.mb-12 {
  margin-bottom: 12px;
}

.preview-card-item {
  padding: 12px;
  border-radius: 8px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  margin-bottom: 10px;

  .preview-front {
    font-size: 14px;
    color: #0f172a;
    margin-bottom: 6px;
  }

  .preview-back {
    font-size: 13px;
    color: #334155;
    line-height: 1.6;
    margin-bottom: 8px;
  }

  .preview-tags {
    display: flex;
    gap: 6px;
    flex-wrap: wrap;
  }
}

@media (max-width: 1120px) {
  .tutor-workspace {
    grid-template-columns: 220px 1fr;
    height: auto;
  }
  .memory-panel {
    grid-column: 1 / -1;
  }
}

@media (max-width: 820px) {
  .tutor-workspace,
  .roundtable-workspace {
    grid-template-columns: 1fr;
    height: auto;
  }
}
</style>
