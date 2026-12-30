<template>
  <div class="learn-subpage-shell focus-shell">
    <LearnSubpageHeader title="沉浸式专注番茄钟">
      <template #actions>
        <span class="status-pill" :class="{ active: running, rest: timerMode === 'BREAK' && running }">
          <span class="pill-dot" />
          {{ statusPillLabel }}
        </span>
        <el-button plain round :icon="Reading" @click="goStudyLink">
          边专注边刷卡
        </el-button>
        <el-button plain round :icon="Refresh" :loading="refreshing" @click="refreshAll">
          刷新数据
        </el-button>
      </template>
    </LearnSubpageHeader>

    <div class="focus-page">
      <!-- 顶部 4 列核心专注 KPI 概览条 -->
      <section class="kpi-strip">
        <div class="kpi-card primary">
          <div class="kpi-top">
            <span class="kpi-label">今日专注时长</span>
            <span class="kpi-badge">今日有效 {{ summary.todayAwardedCount }}/{{ summary.dailyAwardLimit }}</span>
          </div>
          <div class="kpi-value">{{ summary.todayMinutes }}<small> min</small></div>
          <div class="kpi-sub">今日已获专注经验 <strong>+{{ summary.awardedExpToday }} EXP</strong></div>
        </div>

        <div class="kpi-card accent">
          <div class="kpi-top">
            <span class="kpi-label">累计专注总量</span>
            <span class="kpi-badge">完成率 {{ completionRate }}%</span>
          </div>
          <div class="kpi-value">{{ formatMinutesHuman(summary.totalMinutes) }}</div>
          <div class="kpi-sub">累计 <strong>{{ summary.totalSessions }}</strong> 次会话 · 完成 <strong>{{ summary.completedSessions }}</strong> 次</div>
        </div>

        <div class="kpi-card success">
          <div class="kpi-top">
            <span class="kpi-label">连续专注打卡</span>
            <span class="kpi-badge">单次最长 {{ summary.longestSessionMinutes || 0 }}m</span>
          </div>
          <div class="kpi-value">{{ summary.currentStreakDays || 0 }}<small> 天</small></div>
          <div class="kpi-sub">单轮平均专注 <strong>{{ summary.avgMinutes }}</strong> 分钟</div>
        </div>

        <div class="kpi-card warning">
          <div class="kpi-top">
            <span class="kpi-label">专注产出与节奏</span>
            <span class="kpi-badge">专注力 {{ readiness ? `${readiness.focusScore}分` : '--' }}</span>
          </div>
          <div class="kpi-value">{{ summary.totalCompletedCards || 0 }}<small> 张卡</small></div>
          <div class="kpi-sub">高效时段 <strong>{{ milestone?.peakHour || '持续记录中' }}</strong></div>
        </div>
      </section>

      <!-- 主工作台双栏 -->
      <div class="focus-workbench">
        <!-- 左侧：番茄钟主控台 + 本轮专注目标清单 -->
        <div class="left-col">
          <section class="panel-card timer-card">
            <div class="timer-card-head">
              <div class="mode-tabs" role="tablist">
                <button
                  type="button"
                  class="mode-tab"
                  :class="{ active: timerMode === 'POMODORO' }"
                  :disabled="running"
                  @click="switchMode('POMODORO')"
                >
                  番茄专注
                </button>
                <button
                  type="button"
                  class="mode-tab"
                  :class="{ active: timerMode === 'CUSTOM' }"
                  :disabled="running"
                  @click="switchMode('CUSTOM')"
                >
                  自定义时长
                </button>
                <button
                  type="button"
                  class="mode-tab break-tab"
                  :class="{ active: timerMode === 'BREAK' }"
                  :disabled="running"
                  @click="switchMode('BREAK')"
                >
                  课间短休 5m
                </button>
              </div>
              <div class="active-context-chips">
                <span v-if="selectedSubjectName" class="ctx-chip">{{ selectedSubjectName }}</span>
                <span v-if="selectedGroupName" class="ctx-chip room">{{ selectedGroupName }}</span>
              </div>
            </div>

            <!-- SVG 环形倒计时表盘 -->
            <div class="ring-wrap" :class="{ running, breakMode: timerMode === 'BREAK' }">
              <svg class="ring-svg" viewBox="0 0 220 220">
                <defs>
                  <linearGradient id="focusRingGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                    <stop offset="0%" stop-color="#4f6ef7" />
                    <stop offset="100%" stop-color="#8b5cf6" />
                  </linearGradient>
                  <linearGradient id="breakRingGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                    <stop offset="0%" stop-color="#10b981" />
                    <stop offset="100%" stop-color="#06b6d4" />
                  </linearGradient>
                </defs>
                <circle class="ring-track" cx="110" cy="110" r="96" />
                <circle
                  class="ring-progress"
                  :class="{ running, breakMode: timerMode === 'BREAK' }"
                  cx="110"
                  cy="110"
                  r="96"
                  :stroke-dasharray="ringCircumference"
                  :stroke-dashoffset="ringDashOffset"
                />
              </svg>
              <div class="ring-inner">
                <div class="timer-display" :class="{ breakMode: timerMode === 'BREAK' }">{{ formattedTime }}</div>
                <div class="timer-sub">{{ timerSubtitle }}</div>
                <div class="timer-meta-row">
                  <span v-if="running" class="timer-progress-chip">已完成 {{ progressPercent }}%</span>
                  <span class="timer-eta-chip">预计 {{ estimatedEndClock }} 结束</span>
                </div>
              </div>
            </div>

            <!-- 时长预设胶囊 / 自定义滑块 -->
            <div v-if="timerMode === 'POMODORO'" class="preset-row">
              <button
                v-for="preset in durationPresets"
                :key="preset.minutes"
                type="button"
                class="preset-pill"
                :class="{ active: plannedMinutes === preset.minutes }"
                :disabled="running"
                @click="plannedMinutes = preset.minutes"
              >
                {{ preset.label }}
              </button>
            </div>

            <div v-else-if="timerMode === 'CUSTOM'" class="custom-duration-box">
              <div class="custom-duration-head">
                <span>自定义专注时长</span>
                <strong>{{ plannedMinutes }} 分钟</strong>
              </div>
              <el-slider
                v-model="plannedMinutes"
                :min="5"
                :max="120"
                :step="5"
                :disabled="running"
                :marks="{ 10: '10m', 25: '25m', 45: '45m', 60: '60m', 90: '90m', 120: '120m' }"
              />
            </div>

            <div v-else class="break-duration-row">
              <button
                v-for="m in [5, 10, 15]"
                :key="m"
                type="button"
                class="preset-pill"
                :class="{ active: plannedMinutes === m }"
                :disabled="running"
                @click="plannedMinutes = m"
              >
                {{ m }}m 放松休息
              </button>
            </div>

            <!-- 配置项 2x2 栅格 -->
            <div class="config-grid">
              <div class="config-item">
                <label class="config-label">绑定科目</label>
                <el-select v-model="subjectId" placeholder="全部科目" clearable :disabled="running" style="width: 100%">
                  <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
                </el-select>
              </div>
              <div class="config-item">
                <label class="config-label">研友自习室（联动在线伴学）</label>
                <el-select
                  v-model="groupId"
                  placeholder="不绑定自习室"
                  clearable
                  :disabled="running"
                  style="width: 100%"
                  @change="handleGroupChange"
                >
                  <el-option
                    v-for="g in groups"
                    :key="g.groupId"
                    :label="`${g.groupName}${g.joined ? ' (已加入)' : ''}`"
                    :value="g.groupId"
                  />
                </el-select>
              </div>
              <div class="config-item">
                <div class="config-label-row">
                  <label class="config-label">本轮完成卡数</label>
                  <div class="quick-card-btns">
                    <button type="button" class="mini-inc" :disabled="!running" @click="completedCards = Math.min(500, completedCards + 5)">+5</button>
                    <button type="button" class="mini-inc" :disabled="!running" @click="completedCards = Math.min(500, completedCards + 10)">+10</button>
                  </div>
                </div>
                <el-input-number v-model="completedCards" :min="0" :max="500" :disabled="!running" style="width: 100%" />
              </div>
              <div class="config-item">
                <div class="config-label-row">
                  <label class="config-label">沉浸环境白噪音 & 提示音</label>
                  <el-switch v-model="soundEnabled" size="small" active-text="提示音" />
                </div>
                <el-select v-model="ambientSound" style="width: 100%" @change="handleAmbientChange">
                  <el-option
                    v-for="opt in ambientOptions"
                    :key="opt.value"
                    :label="`${opt.label} · ${opt.hint}`"
                    :value="opt.value"
                  />
                </el-select>
              </div>
            </div>

            <!-- 主操作按钮 -->
            <div class="timer-actions">
              <el-button
                v-if="!running"
                type="primary"
                size="large"
                round
                class="start-btn"
                :class="{ breakMode: timerMode === 'BREAK' }"
                :loading="submitting"
                @click="handleStart"
              >
                {{ timerMode === 'BREAK' ? '开始课间短休' : '开始专注' }}
              </el-button>
              <template v-else>
                <el-button
                  v-if="timerMode !== 'BREAK'"
                  type="success"
                  size="large"
                  round
                  class="finish-btn"
                  :loading="submitting"
                  @click="handleFinish(false)"
                >
                  完成并结算
                </el-button>
                <el-button
                  v-else
                  type="success"
                  size="large"
                  round
                  class="finish-btn"
                  @click="finishLocalBreak(false)"
                >
                  结束休息，准备下一轮
                </el-button>
                <el-button
                  size="large"
                  round
                  plain
                  :loading="submitting"
                  @click="timerMode === 'BREAK' ? finishLocalBreak(true) : handleFinish(true)"
                >
                  {{ timerMode === 'BREAK' ? '跳过休息' : '放弃本轮' }}
                </el-button>
              </template>
            </div>

            <el-alert
              v-if="notice"
              :title="notice"
              type="info"
              show-icon
              :closable="true"
              class="focus-notice"
              @close="notice = ''"
            />
          </section>

          <!-- 本轮专注目标清单 & 快捷联动 -->
          <section class="panel-card checklist-card">
            <div class="card-head">
              <div class="card-head-left">
                <h3>本轮专注目标清单</h3>
                <el-tag size="small" type="info" effect="plain" round>
                  已完成 {{ doneTaskCount }} / {{ focusTasks.length }}
                </el-tag>
              </div>
              <el-button
                v-if="doneTaskCount > 0"
                link
                type="primary"
                size="small"
                @click="clearDoneTasks"
              >
                清理已完成
              </el-button>
            </div>

            <div class="task-input-row">
              <el-input
                v-model="newTaskText"
                placeholder="写下本轮要攻克的具体小目标（如：刷完 OS 进程调度 20 张卡），回车添加"
                clearable
                maxlength="60"
                @keyup.enter="addFocusTask"
              >
                <template #append>
                  <el-button :icon="Plus" @click="addFocusTask">添加</el-button>
                </template>
              </el-input>
            </div>

            <ul v-if="focusTasks.length > 0" class="task-list">
              <li v-for="task in focusTasks" :key="task.id" class="task-item" :class="{ done: task.done }">
                <el-checkbox v-model="task.done" @change="persistTasks">
                  <span class="task-text">{{ task.text }}</span>
                </el-checkbox>
                <el-button link type="danger" :icon="Delete" size="small" @click="removeFocusTask(task.id)" />
              </li>
            </ul>
            <div v-else class="task-empty-hint">
              把大任务拆成 1–3 个可在单轮番茄内完成的小目标，更容易进入心流状态。
            </div>

            <!-- 快捷备考联动入口 -->
            <div class="quick-links-bar">
              <span class="quick-links-label">专注联动工具</span>
              <div class="quick-links-chips">
                <button type="button" class="quick-chip" @click="goStudyLink">去刷知识卡片</button>
                <button type="button" class="quick-chip" @click="$router.push('/learn/sprint')">高危考点抢救</button>
                <button type="button" class="quick-chip" @click="$router.push('/learn/wrong-book')">错题本巩固</button>
                <button type="button" class="quick-chip" @click="$router.push('/learn/audio')">通勤语音听背</button>
                <button type="button" class="quick-chip" @click="$router.push('/learn/heatmap')">学习热力图</button>
              </div>
            </div>
          </section>
        </div>

        <!-- 右侧：激励进度 + 研友自习室伴学 + 7日趋势与学科分布 -->
        <aside class="right-col">
          <!-- 1. 每日经验奖励与专注力洞察 -->
          <section class="panel-card reward-card">
            <div class="card-head">
              <h3>每日经验奖励进度</h3>
              <span class="reward-count">
                <strong>{{ summary.todayAwardedCount }}</strong> / {{ summary.dailyAwardLimit }} 次
              </span>
            </div>

            <div class="tomato-slots">
              <div
                v-for="idx in (summary.dailyAwardLimit || 4)"
                :key="idx"
                class="tomato-slot"
                :class="{ earned: idx <= summary.todayAwardedCount }"
              >
                <span class="slot-badge">+{{ focusAwardExp }} EXP</span>
                <span class="slot-label">第 {{ idx }} 轮</span>
              </div>
            </div>

            <el-progress
              :percentage="rewardPercent"
              :show-text="false"
              :stroke-width="8"
              color="#4f6ef7"
            />
            <p class="award-note">
              单轮实际专注 <strong>≥ {{ focusMinAwardMinutes }} 分钟</strong> 且点击「完成并结算」即可获 <strong>+{{ focusAwardExp }} EXP</strong>，每日上限
              <strong>{{ summary.dailyAwardLimit }}</strong> 次（今日已得 <strong>+{{ summary.awardedExpToday }} EXP</strong>）。
            </p>

            <div v-if="readiness" class="readiness-insight">
              <div class="insight-head">
                <span class="insight-title">备考就绪度联动</span>
                <el-tag size="small" type="success" effect="light" round>
                  总分 {{ readiness.totalScore }} · 专注力 {{ readiness.focusScore }}
                </el-tag>
              </div>
              <p class="insight-text">{{ readiness.prioritySuggestion || '保持每日 2–4 轮有效番茄专注，可显著提升记忆稳定性。' }}</p>
            </div>
          </section>

          <!-- 2. 研友自习室实时在线伴学 -->
          <section class="panel-card room-card">
            <div class="card-head">
              <div class="card-head-left">
                <h3>研友自习室 · 实时伴学</h3>
                <span v-if="activeRoomId" class="online-badge">
                  <span class="online-dot" />
                  {{ presence.focusingCount }} 人专注中
                </span>
              </div>
              <div class="room-head-actions">
                <el-button
                  v-if="activeRoomId"
                  link
                  type="primary"
                  size="small"
                  :loading="presenceLoading"
                  @click="loadRoomPresence"
                >
                  刷新
                </el-button>
                <el-button link type="info" size="small" @click="$router.push('/learn/plaza')">
                  自习室广场
                </el-button>
              </div>
            </div>

            <!-- 已加入小组快捷切换 -->
            <div v-if="joinedGroups.length > 0" class="room-pills">
              <button
                v-for="g in joinedGroups"
                :key="g.groupId"
                type="button"
                class="room-pill"
                :class="{ active: activeRoomId === g.groupId }"
                @click="selectRoom(g.groupId)"
              >
                {{ g.groupName }}
              </button>
            </div>

            <div v-if="activeRoomId" v-loading="presenceLoading" class="presence-body">
              <div v-if="presence.members.length > 0" class="presence-list">
                <div v-for="m in presence.members" :key="m.userId" class="presence-item">
                  <div class="member-avatar">
                    <img v-if="m.avatar" :src="m.avatar" :alt="m.nickname" />
                    <span v-else>{{ (m.nickname || '研').slice(0, 1) }}</span>
                  </div>
                  <div class="member-info">
                    <div class="member-name-row">
                      <span class="member-name">{{ m.nickname || '研友' }}</span>
                      <span class="member-subject">{{ subjectNameById(m.subjectId) }}</span>
                    </div>
                    <div class="member-progress-row">
                      <span>剩余 {{ m.remainingMinutes }} / {{ m.plannedMinutes }} min</span>
                    </div>
                  </div>
                  <el-button
                    size="small"
                    round
                    plain
                    type="warning"
                    :loading="cheeringUserId === m.userId"
                    @click="handleCheer(m.userId)"
                  >
                    加油 {{ m.cheerCount > 0 ? m.cheerCount : '' }}
                  </el-button>
                </div>
              </div>
              <div v-else class="presence-empty">
                <p>当前自习室暂时无人正在计时，绑定该自习室并点击「开始专注」成为首位领学人吧！</p>
              </div>
            </div>

            <div v-else class="presence-empty">
              <p v-if="groups.length > 0">
                当前共有 <strong>{{ groups.length }}</strong> 个研友自习室，加入后可实时查看研友专注状态并互相加油。
              </p>
              <p v-else>前往自习室广场加入或创建研友小组，即可开启实时伴学与互助加油。</p>
              <el-button size="small" type="primary" plain round @click="$router.push('/learn/plaza')">
                前往加入自习室
              </el-button>
            </div>
          </section>

          <!-- 3. 近 7 日专注趋势 & 学科时长分布 -->
          <section class="panel-card trend-card">
            <div class="card-head">
              <h3>近 7 日专注趋势</h3>
              <span class="trend-total">7日共 {{ sevenDayTotalMinutes }} min</span>
            </div>

            <div class="bar-chart">
              <div
                v-for="(day, idx) in dailyTrend"
                :key="day.date"
                class="bar-col"
                :class="{ today: idx === dailyTrend.length - 1 }"
                :title="`${day.date}：专注 ${day.minutes} 分钟 · ${day.sessions} 次会话 · ${day.completedCards} 张卡`"
              >
                <span class="bar-val">{{ day.minutes > 0 ? day.minutes : '' }}</span>
                <div class="bar-track">
                  <div class="bar-fill" :style="{ height: `${barHeightPercent(day.minutes)}%` }" />
                </div>
                <span class="bar-label">{{ idx === dailyTrend.length - 1 ? '今天' : day.label }}</span>
              </div>
            </div>

            <div class="subject-dist">
              <div class="sub-dist-head">
                <span>各科目专注分布</span>
                <span class="sub-dist-hint">按累计时长排序</span>
              </div>
              <div v-if="subjectStats.length > 0" class="sub-dist-list">
                <div v-for="(item, idx) in subjectStats" :key="item.subjectId ?? `all-${idx}`" class="sub-dist-row">
                  <div class="sub-dist-meta">
                    <span class="sub-name">{{ subjectNameById(item.subjectId) }}</span>
                    <span class="sub-nums">{{ item.minutes }} min · {{ item.sessions }} 次</span>
                  </div>
                  <el-progress
                    :percentage="subjectSharePercent(item.minutes)"
                    :show-text="false"
                    :stroke-width="6"
                    :color="subjectBarColors[idx % subjectBarColors.length]"
                  />
                </div>
              </div>
              <div v-else class="sub-dist-empty">完成一次专注后，这里将展示各学科的时间投入占比。</div>
            </div>
          </section>
        </aside>
      </div>

      <!-- 底部全宽：近期专注记录明细 -->
      <section class="panel-card history-card">
        <div class="card-head">
          <div class="card-head-left">
            <h3>近期专注记录明细</h3>
            <el-tag size="small" type="info" effect="plain" round>最近 {{ filteredRecentSessions.length }} 条</el-tag>
          </div>
          <div class="history-filters">
            <button
              v-for="tab in historyFilterTabs"
              :key="tab.value"
              type="button"
              class="filter-pill"
              :class="{ active: historyFilter === tab.value }"
              @click="historyFilter = tab.value"
            >
              {{ tab.label }}
            </button>
          </div>
        </div>

        <el-table
          v-if="filteredRecentSessions.length > 0"
          :data="filteredRecentSessions"
          size="small"
          stripe
          class="history-table"
        >
          <el-table-column label="开始时间" width="140">
            <template #default="{ row }">{{ formatSessionTime(row.startedAt) }}</template>
          </el-table-column>
          <el-table-column label="专注模式" width="105" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.mode === 'CUSTOM' ? 'warning' : 'primary'" effect="plain" round>
                {{ row.mode === 'CUSTOM' ? '自定义' : '番茄钟' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="绑定科目" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ subjectNameById(row.subjectId) }}</template>
          </el-table-column>
          <el-table-column label="计划 / 实际时长" width="160" align="center">
            <template #default="{ row }">
              <span class="duration-cell">
                {{ row.plannedMinutes || 25 }}m /
                <strong :class="{ qualified: (row.actualMinutes || 0) >= 10 && row.status === 'COMPLETED' }">
                  {{ row.actualMinutes || 0 }}m
                </strong>
              </span>
            </template>
          </el-table-column>
          <el-table-column label="完成卡数" width="100" align="center">
            <template #default="{ row }">{{ row.completedCards || 0 }} 张</template>
          </el-table-column>
          <el-table-column label="经验判定" width="120" align="center">
            <template #default="{ row }">
              <span v-if="row.status === 'COMPLETED' && (row.actualMinutes || 0) >= 10" class="exp-badge ok">
                达标可奖
              </span>
              <span v-else-if="row.status === 'RUNNING'" class="exp-badge running">计时中</span>
              <span v-else class="exp-badge muted">未满 10m</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag
                size="small"
                round
                :type="row.status === 'COMPLETED' ? 'success' : row.status === 'RUNNING' ? 'primary' : 'info'"
              >
                {{ row.status === 'COMPLETED' ? '已完成' : row.status === 'RUNNING' ? '进行中' : '已放弃' }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>

        <el-empty
          v-else
          description="暂无匹配的专注记录，开启一轮番茄钟即可自动归档到这里"
          :image-size="76"
        />
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Refresh, Reading, Plus, Delete } from '@element-plus/icons-vue'
import LearnSubpageHeader from '../components/LearnSubpageHeader.vue'
import { getSubjectList } from '@/api/content'
import {
  listStudyGroups,
  getStudyGroupPresence,
  cheerStudyGroupMember
} from '@/api/communityPlaza'
import type { StudyGroupVO, GroupPresenceVO } from '@/api/communityPlaza'
import {
  startFocusSession,
  finishFocusSession,
  getFocusSummary,
  getReadiness,
  getMilestoneCard
} from '@/api/focus'
import type {
  FocusSummaryVO,
  FocusDailyPointVO,
  ReadinessResultVO,
  MilestoneCardVO
} from '@/api/focus'
import {
  FOCUS_DURATION_PRESETS,
  AMBIENT_SOUND_OPTIONS,
  createAmbientSoundController,
  formatCountdownSeconds,
  formatFocusDocumentTitle,
  formatEstimatedEndTime,
  formatMinutesHuman,
  formatSessionTime,
  playFocusDoneChime
} from '@/utils/focusTimer'
import type { AmbientSoundKind } from '@/utils/focusTimer'
import { useLearnPlatformConfig } from '@/composables/useLearnPlatformConfig'

interface FocusTaskItem {
  id: string
  text: string
  done: boolean
}

const TASKS_STORAGE_KEY = 'card_learn_focus_tasks_v1'
const { platformConfig, loadPlatformConfig } = useLearnPlatformConfig()
const durationPresets = computed(() =>
  platformConfig.value.focus?.presets?.length ? platformConfig.value.focus.presets : FOCUS_DURATION_PRESETS
)
const focusMinAwardMinutes = computed(() => platformConfig.value.focus?.minAwardMinutes ?? 10)
const focusAwardExp = computed(() => platformConfig.value.focus?.awardExp ?? 20)
const ambientOptions = AMBIENT_SOUND_OPTIONS
const subjectBarColors = ['#4f6ef7', '#8b5cf6', '#10b981', '#f59e0b', '#06b6d4', '#ec4899']
const historyFilterTabs = [
  { value: 'ALL', label: '全部' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'ABORTED', label: '已放弃' }
] as const

const route = useRoute()
const router = useRouter()
const originalTitle = typeof document !== 'undefined' ? document.title : 'Card Learn — 全学段智能闪卡学习平台'
const ambientController = createAmbientSoundController()

const subjects = ref<any[]>([])
const groups = ref<StudyGroupVO[]>([])
const summary = ref<FocusSummaryVO>({
  totalSessions: 0,
  completedSessions: 0,
  abortedSessions: 0,
  totalMinutes: 0,
  todayMinutes: 0,
  todayAwardedCount: 0,
  awardedExpToday: 0,
  dailyAwardLimit: 4,
  avgMinutes: 0,
  totalCompletedCards: 0,
  longestSessionMinutes: 0,
  currentStreakDays: 0,
  completionRatePercent: 0,
  dailyTrend: [],
  subjectStats: [],
  recentSessions: []
})
const readiness = ref<ReadinessResultVO | null>(null)
const milestone = ref<MilestoneCardVO | null>(null)

const timerMode = ref<'POMODORO' | 'CUSTOM' | 'BREAK'>('POMODORO')
const plannedMinutes = ref(25)
const subjectId = ref<number | undefined>(undefined)
const groupId = ref<number | undefined>(undefined)
const completedCards = ref(0)
const soundEnabled = ref(true)
const ambientSound = ref<AmbientSoundKind>('off')

const sessionId = ref<number | null>(null)
const startedAt = ref<number>(0)
const elapsedSeconds = ref(0)
const nowTick = ref(Date.now())
const running = ref(false)
const submitting = ref(false)
const refreshing = ref(false)
const notice = ref('')
let timer: ReturnType<typeof setInterval> | null = null
let clockTimer: ReturnType<typeof setInterval> | null = null

// 本轮目标清单
const focusTasks = ref<FocusTaskItem[]>([])
const newTaskText = ref('')

// 研友自习室实时伴学
const activeRoomId = ref<number | undefined>(undefined)
const presenceLoading = ref(false)
const cheeringUserId = ref<number | null>(null)
const presence = ref<GroupPresenceVO>({ groupId: 0, focusingCount: 0, members: [] })

// 历史记录筛选
const historyFilter = ref<'ALL' | 'COMPLETED' | 'ABORTED'>('ALL')

const ringRadius = 96
const ringCircumference = 2 * Math.PI * ringRadius

const remainingSeconds = computed(() =>
  running.value ? Math.max(0, plannedMinutes.value * 60 - elapsedSeconds.value) : plannedMinutes.value * 60
)

const progressPercent = computed(() => {
  const totalSec = Math.max(1, plannedMinutes.value * 60)
  if (!running.value) return 0
  return Math.min(100, Math.round((elapsedSeconds.value / totalSec) * 100))
})

const ringDashOffset = computed(() => {
  const ratio = running.value ? Math.min(1, elapsedSeconds.value / Math.max(1, plannedMinutes.value * 60)) : 0
  return ringCircumference * (1 - ratio)
})

const rewardPercent = computed(() => {
  const limit = summary.value.dailyAwardLimit || 4
  return Math.min(100, Math.round(((summary.value.todayAwardedCount || 0) / limit) * 100))
})

const completionRate = computed(() => {
  if (typeof summary.value.completionRatePercent === 'number') return summary.value.completionRatePercent
  if (!summary.value.totalSessions) return 0
  return Math.round((summary.value.completedSessions * 100) / summary.value.totalSessions)
})

const formattedTime = computed(() => formatCountdownSeconds(remainingSeconds.value))
const estimatedEndClock = computed(() => formatEstimatedEndTime(remainingSeconds.value, nowTick.value))

const statusPillLabel = computed(() => {
  if (!running.value) return timerMode.value === 'BREAK' ? '准备短休' : '准备就绪'
  return timerMode.value === 'BREAK' ? '课间短休中' : '专注进行中'
})

const timerSubtitle = computed(() => {
  if (timerMode.value === 'BREAK') {
    return running.value ? '放松双眼，喝口水伸展一下' : '劳逸结合，为下一轮蓄力'
  }
  return running.value ? '专注中，保持心流节奏' : '准备开始一段沉浸自习'
})

const subjectMap = computed(() => {
  const map = new Map<number, string>()
  for (const s of subjects.value) {
    if (s && s.subjectId != null) {
      map.set(Number(s.subjectId), s.subjectName || `科目 #${s.subjectId}`)
    }
  }
  return map
})

const subjectNameById = (id?: number | null) => {
  if (id == null) return '全部科目'
  return subjectMap.value.get(Number(id)) || `科目 #${id}`
}

const selectedSubjectName = computed(() => (subjectId.value != null ? subjectNameById(subjectId.value) : ''))
const selectedGroupName = computed(() => {
  if (groupId.value == null) return ''
  const hit = groups.value.find((g) => g.groupId === groupId.value)
  return hit ? hit.groupName : ''
})

const joinedGroups = computed(() => groups.value.filter((g) => g.joined))

const doneTaskCount = computed(() => focusTasks.value.filter((t) => t.done).length)

const dailyTrend = computed<FocusDailyPointVO[]>(() => {
  if (summary.value.dailyTrend && summary.value.dailyTrend.length > 0) {
    return summary.value.dailyTrend
  }
  const fallback: FocusDailyPointVO[] = []
  const now = new Date()
  for (let i = 6; i >= 0; i--) {
    const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i)
    const mm = String(d.getMonth() + 1).padStart(2, '0')
    const dd = String(d.getDate()).padStart(2, '0')
    fallback.push({
      date: `${d.getFullYear()}-${mm}-${dd}`,
      label: `${mm}-${dd}`,
      minutes: 0,
      sessions: 0,
      completedCards: 0
    })
  }
  return fallback
})

const sevenDayTotalMinutes = computed(() =>
  dailyTrend.value.reduce((acc, item) => acc + (item.minutes || 0), 0)
)

const maxTrendMinutes = computed(() =>
  Math.max(25, ...dailyTrend.value.map((d) => d.minutes || 0))
)

const barHeightPercent = (minutes: number) => {
  if (!minutes || minutes <= 0) return 6
  return Math.max(12, Math.min(100, Math.round((minutes / maxTrendMinutes.value) * 100)))
}

const subjectStats = computed(() => summary.value.subjectStats || [])
const totalSubjectMinutes = computed(() =>
  Math.max(1, subjectStats.value.reduce((acc, s) => acc + (s.minutes || 0), 0))
)
const subjectSharePercent = (minutes: number) =>
  Math.min(100, Math.round(((minutes || 0) / totalSubjectMinutes.value) * 100))

const filteredRecentSessions = computed(() => {
  const list = summary.value.recentSessions || []
  if (historyFilter.value === 'ALL') return list
  return list.filter((s) => s.status === historyFilter.value)
})

watch([remainingSeconds, running], ([rem, isRun]) => {
  if (typeof document !== 'undefined') {
    document.title = formatFocusDocumentTitle(rem, isRun, originalTitle)
  }
})

const stopTick = () => {
  if (timer) { clearInterval(timer); timer = null }
}

const switchMode = (mode: 'POMODORO' | 'CUSTOM' | 'BREAK') => {
  if (running.value) return
  timerMode.value = mode
  if (mode === 'BREAK') {
    plannedMinutes.value = 5
  } else if (mode === 'POMODORO' && !durationPresets.value.some((p) => p.minutes === plannedMinutes.value)) {
    plannedMinutes.value = durationPresets.value[0]?.minutes || 25
  }
}

const handleAmbientChange = (val: AmbientSoundKind) => {
  if (val === 'off') {
    ambientController.stop()
  } else if (running.value) {
    ambientController.start(val)
  } else {
    ambientController.start(val)
    ElMessage.info(`已开启「${ambientOptions.find((o) => o.value === val)?.label || '环境音'}」试听`)
  }
}

const loadTasks = () => {
  try {
    const raw = localStorage.getItem(TASKS_STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw)
      if (Array.isArray(parsed)) {
        focusTasks.value = parsed.slice(0, 20)
      }
    }
  } catch {
    // 忽略本地缓存异常
  }
}

const persistTasks = () => {
  try {
    localStorage.setItem(TASKS_STORAGE_KEY, JSON.stringify(focusTasks.value))
  } catch {
    // 忽略写入失败
  }
}

const addFocusTask = () => {
  const text = newTaskText.value.trim()
  if (!text) return
  focusTasks.value.unshift({
    id: `${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
    text,
    done: false
  })
  newTaskText.value = ''
  persistTasks()
}

const removeFocusTask = (id: string) => {
  focusTasks.value = focusTasks.value.filter((t) => t.id !== id)
  persistTasks()
}

const clearDoneTasks = () => {
  focusTasks.value = focusTasks.value.filter((t) => !t.done)
  persistTasks()
}

const goStudyLink = () => {
  if (subjectId.value != null) {
    router.push(`/learn/study/${subjectId.value}`)
  } else {
    router.push('/learn/study')
  }
}

const loadSummary = async () => {
  try {
    const res = await getFocusSummary()
    if (res.data) {
      summary.value = { ...summary.value, ...res.data }
    }
  } catch {
    /* 静默 */
  }
}

const loadRoomPresence = async () => {
  if (!activeRoomId.value) return
  presenceLoading.value = true
  try {
    const res = await getStudyGroupPresence(activeRoomId.value)
    presence.value = res.data || { groupId: activeRoomId.value, focusingCount: 0, members: [] }
  } catch {
    presence.value = { groupId: activeRoomId.value, focusingCount: 0, members: [] }
  } finally {
    presenceLoading.value = false
  }
}

const selectRoom = (gid: number) => {
  activeRoomId.value = gid
  if (!running.value) {
    groupId.value = gid
  }
  loadRoomPresence()
}

const handleGroupChange = (val?: number) => {
  if (val != null) {
    const g = groups.value.find((item) => item.groupId === val)
    if (g && g.joined) {
      activeRoomId.value = val
      loadRoomPresence()
    }
  }
}

const handleCheer = async (targetUserId: number) => {
  if (!activeRoomId.value) return
  cheeringUserId.value = targetUserId
  try {
    const res = await cheerStudyGroupMember(activeRoomId.value, targetUserId)
    const msg = res.data?.message || '已送出加油鼓励'
    ElMessage.success(msg)
    await loadRoomPresence()
  } catch (e: any) {
    ElMessage.warning(e?.message || '暂无法为该研友加油')
  } finally {
    cheeringUserId.value = null
  }
}

const refreshAll = async () => {
  refreshing.value = true
  try {
    await Promise.all([
      loadSummary(),
      activeRoomId.value ? loadRoomPresence() : Promise.resolve(),
      getReadiness().then((res) => { readiness.value = res.data || null }).catch(() => {}),
      getMilestoneCard('30d').then((res) => { milestone.value = res.data || null }).catch(() => {})
    ])
  } finally {
    refreshing.value = false
  }
}

const startTickLoop = (isBreak: boolean) => {
  stopTick()
  timer = setInterval(() => {
    elapsedSeconds.value = Math.floor((Date.now() - startedAt.value) / 1000)
    nowTick.value = Date.now()
    if (isBreak && elapsedSeconds.value >= plannedMinutes.value * 60) {
      finishLocalBreak(false)
    }
  }, 1000)
}

const handleStart = async () => {
  if (timerMode.value === 'BREAK') {
    startedAt.value = Date.now()
    elapsedSeconds.value = 0
    running.value = true
    notice.value = ''
    if (ambientSound.value !== 'off') {
      ambientController.start(ambientSound.value)
    }
    startTickLoop(true)
    ElMessage.success(`已进入 ${plannedMinutes.value} 分钟课间休息，放松一下吧`)
    return
  }

  submitting.value = true
  notice.value = ''
  try {
    const res = await startFocusSession({
      subjectId: subjectId.value,
      groupId: groupId.value,
      mode: timerMode.value === 'CUSTOM' ? 'CUSTOM' : 'POMODORO',
      plannedMinutes: plannedMinutes.value
    })
    sessionId.value = res.data.sessionId
    startedAt.value = Date.now()
    elapsedSeconds.value = 0
    running.value = true
    if (ambientSound.value !== 'off') {
      ambientController.start(ambientSound.value)
    }
    startTickLoop(false)
    ElMessage.success('专注已开始，加油！')
    if (groupId.value && activeRoomId.value === groupId.value) {
      void loadRoomPresence()
    }
  } finally {
    submitting.value = false
  }
}

const finishLocalBreak = (skipped: boolean) => {
  stopTick()
  ambientController.stop()
  running.value = false
  elapsedSeconds.value = 0
  if (!skipped && soundEnabled.value) {
    playFocusDoneChime()
  }
  timerMode.value = 'POMODORO'
  plannedMinutes.value = 25
  notice.value = skipped ? '已跳过课间休息，随时可以开启下一轮专注。' : '课间休息结束，能量满格，准备开启下一轮番茄钟！'
  ElMessage.success(skipped ? '已跳过休息' : '休息结束，继续加油！')
}

const handleFinish = async (aborted: boolean) => {
  if (!sessionId.value) return
  stopTick()
  ambientController.stop()
  submitting.value = true
  try {
    const actualMinutes = Math.max(1, Math.round((Date.now() - startedAt.value) / 60000))
    const res = await finishFocusSession(sessionId.value, {
      actualMinutes,
      completedCards: completedCards.value,
      aborted
    })
    running.value = false
    sessionId.value = null
    const limit = summary.value.dailyAwardLimit || 4
    notice.value = res.data.expAwarded > 0
      ? `本次专注 ${actualMinutes} 分钟，获得 +${res.data.expAwarded} EXP（今日已奖 ${res.data.todayAwardedCount}/${limit} 次）`
      : `本次专注 ${actualMinutes} 分钟已记录（需完成结算、实际 ≥10 分钟且每日 ≤${limit} 次方可获经验）`
    if (!aborted && soundEnabled.value) {
      playFocusDoneChime()
    }
    ElMessage.success(aborted ? '已放弃本轮专注' : '专注完成并已结算')
    completedCards.value = 0
    await Promise.all([
      loadSummary(),
      activeRoomId.value ? loadRoomPresence() : Promise.resolve()
    ])
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  loadTasks()
  await loadPlatformConfig()
  const qMin = Number(route.query.minutes)
  if (!Number.isNaN(qMin) && qMin >= 1 && qMin <= 180) {
    plannedMinutes.value = Math.round(qMin)
    if (!durationPresets.value.some((p) => p.minutes === plannedMinutes.value)) {
      timerMode.value = 'CUSTOM'
    }
  }
  if (route.query.mode === 'sprint') {
    notice.value = `已进入「考前 ${plannedMinutes.value} 分钟高危突击」模式，点击开始专注即可计时。`
  }

  clockTimer = setInterval(() => {
    nowTick.value = Date.now()
  }, 15000)

  await Promise.all([
    getSubjectList().then((res) => { subjects.value = res.data || [] }).catch(() => {}),
    listStudyGroups().then((res) => {
      groups.value = res.data || []
      const firstJoined = groups.value.find((g) => g.joined)
      if (firstJoined) {
        activeRoomId.value = firstJoined.groupId
        if (!groupId.value) {
          groupId.value = firstJoined.groupId
        }
      }
    }).catch(() => {}),
    loadSummary(),
    getReadiness().then((res) => { readiness.value = res.data || null }).catch(() => {}),
    getMilestoneCard('30d').then((res) => { milestone.value = res.data || null }).catch(() => {})
  ])

  if (activeRoomId.value) {
    await loadRoomPresence()
  }
})

onUnmounted(() => {
  stopTick()
  if (clockTimer) { clearInterval(clockTimer); clockTimer = null }
  ambientController.stop()
  if (typeof document !== 'undefined') {
    document.title = originalTitle
  }
})
</script>

<style scoped lang="scss">
.focus-shell {
  min-height: 100vh;
}

.focus-page {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 20px 28px 48px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--el-fill-color-lighter, #eef2f6);
  color: var(--el-text-color-secondary, #64748b);

  .pill-dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: #94a3b8;
  }

  &.active {
    background: rgba(79, 110, 247, 0.14);
    color: #4f6ef7;

    .pill-dot {
      background: #4f6ef7;
      box-shadow: 0 0 0 3px rgba(79, 110, 247, 0.25);
    }
  }

  &.rest {
    background: rgba(16, 185, 129, 0.14);
    color: #059669;

    .pill-dot {
      background: #10b981;
      box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.25);
    }
  }
}

/* 顶部 4 列 KPI 条 */
.kpi-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.kpi-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 16px;
  padding: 18px 20px;
  box-shadow: 0 4px 16px rgba(15, 23, 42, 0.04);
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: transform 0.18s ease, box-shadow 0.18s ease;

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 8px 24px rgba(15, 23, 42, 0.07);
  }

  .kpi-top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
  }

  .kpi-label {
    font-size: 12.5px;
    font-weight: 600;
    color: var(--el-text-color-secondary, #64748b);
  }

  .kpi-badge {
    font-size: 11px;
    font-weight: 600;
    padding: 2px 8px;
    border-radius: 999px;
    background: var(--el-fill-color-lighter, #f1f5f9);
    color: var(--el-text-color-secondary, #64748b);
    white-space: nowrap;
  }

  .kpi-value {
    font-size: 28px;
    font-weight: 800;
    line-height: 1.15;
    color: var(--el-text-color-primary, #1a1a2e);
    font-variant-numeric: tabular-nums;

    small {
      font-size: 13px;
      font-weight: 500;
      color: var(--el-text-color-secondary, #8c93a3);
    }
  }

  .kpi-sub {
    font-size: 12px;
    color: var(--el-text-color-secondary, #64748b);

    strong {
      color: var(--el-text-color-primary, #1f2937);
      font-weight: 600;
    }
  }

  &.primary .kpi-value { color: #4f6ef7; }
  &.accent .kpi-value { color: #7c3aed; }
  &.success .kpi-value { color: #10b981; }
  &.warning .kpi-value { color: #f59e0b; }
}

/* 主双栏工作台 */
.focus-workbench {
  display: grid;
  grid-template-columns: minmax(0, 1.32fr) minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}

.left-col,
.right-col {
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-width: 0;
}

.panel-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 20px;
  padding: 24px;
  box-shadow: 0 6px 24px rgba(15, 23, 42, 0.045);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 16px;
  flex-wrap: wrap;

  h3 {
    margin: 0;
    font-size: 15.5px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
  }
}

.card-head-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 番茄钟主卡 */
.timer-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}

.mode-tabs {
  display: inline-flex;
  padding: 4px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f1f4fa);
  gap: 4px;
}

.mode-tab {
  border: none;
  background: transparent;
  color: var(--el-text-color-regular, #4b5563);
  font-size: 13px;
  font-weight: 600;
  padding: 6px 14px;
  border-radius: 9px;
  cursor: pointer;
  transition: all 0.18s ease;

  &.active {
    background: var(--el-bg-color, #fff);
    color: #4f6ef7;
    box-shadow: 0 2px 8px rgba(15, 23, 42, 0.08);
  }

  &.break-tab.active {
    color: #059669;
  }

  &:disabled {
    opacity: 0.55;
    cursor: not-allowed;
  }
}

.active-context-chips {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.ctx-chip {
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(79, 110, 247, 0.1);
  color: #4f6ef7;

  &.room {
    background: rgba(16, 185, 129, 0.12);
    color: #059669;
  }
}

.ring-wrap {
  position: relative;
  width: 244px;
  height: 244px;
  margin: 4px auto 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  transition: box-shadow 0.3s ease;

  &.running {
    box-shadow: 0 0 36px rgba(79, 110, 247, 0.16);
  }

  &.running.breakMode {
    box-shadow: 0 0 36px rgba(16, 185, 129, 0.18);
  }
}

.ring-svg {
  width: 100%;
  height: 100%;
  transform: rotate(-90deg);
}

.ring-track {
  fill: none;
  stroke: var(--el-fill-color, #eef1f7);
  stroke-width: 12;
}

.ring-progress {
  fill: none;
  stroke: url(#focusRingGrad);
  stroke-width: 12;
  stroke-linecap: round;
  transition: stroke-dashoffset 0.6s ease;

  &.breakMode {
    stroke: url(#breakRingGrad);
  }
}

.ring-inner {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 0 18px;
}

.timer-display {
  font-size: 52px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: 1px;
  font-variant-numeric: tabular-nums;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;

  &.breakMode {
    background: linear-gradient(135deg, #10b981 0%, #06b6d4 100%);
    -webkit-background-clip: text;
    background-clip: text;
  }
}

.timer-sub {
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #6b7280);
  margin-top: 8px;
}

.timer-meta-row {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 10px;
  flex-wrap: wrap;
}

.timer-progress-chip {
  font-size: 11px;
  font-weight: 700;
  color: #4f63f0;
  background: rgba(79, 110, 247, 0.12);
  padding: 2px 9px;
  border-radius: 999px;
}

.timer-eta-chip {
  font-size: 11px;
  font-weight: 500;
  color: var(--el-text-color-secondary, #64748b);
  background: var(--el-fill-color-lighter, #f1f5f9);
  padding: 2px 9px;
  border-radius: 999px;
}

.preset-row,
.break-duration-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin-bottom: 20px;
}

.preset-pill {
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--el-border-color, #e5e7eb);
  background: var(--el-fill-color-blank, #fff);
  color: var(--el-text-color-regular, #4b5563);
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.18s ease;

  &:hover:not(:disabled) {
    border-color: #667eea;
    color: #4f63f0;
  }

  &.active {
    background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
    border-color: transparent;
    color: #fff;
    box-shadow: 0 4px 12px rgba(79, 110, 247, 0.25);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

.custom-duration-box {
  padding: 12px 18px 20px;
  margin-bottom: 18px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);

  .custom-duration-head {
    display: flex;
    justify-content: space-between;
    font-size: 12.5px;
    color: var(--el-text-color-secondary, #64748b);
    margin-bottom: 4px;

    strong {
      color: #4f6ef7;
      font-size: 14px;
    }
  }
}

.config-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 20px;
}

.config-item {
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.config-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.config-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary, #6b7280);
}

.quick-card-btns {
  display: inline-flex;
  gap: 4px;
}

.mini-inc {
  border: 1px solid var(--el-border-color, #d8dee9);
  background: var(--el-bg-color, #fff);
  color: var(--el-text-color-regular, #4b5563);
  font-size: 11px;
  font-weight: 600;
  padding: 1px 7px;
  border-radius: 6px;
  cursor: pointer;

  &:hover:not(:disabled) {
    border-color: #4f6ef7;
    color: #4f6ef7;
  }

  &:disabled {
    opacity: 0.45;
    cursor: not-allowed;
  }
}

.timer-actions {
  display: flex;
  justify-content: center;
  gap: 12px;
  flex-wrap: wrap;
}

.start-btn {
  min-width: 190px;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  border: none;
  box-shadow: 0 6px 18px rgba(79, 110, 247, 0.3);

  &.breakMode {
    background: linear-gradient(135deg, #10b981 0%, #06b6d4 100%);
    box-shadow: 0 6px 18px rgba(16, 185, 129, 0.28);
  }

  &:hover {
    opacity: 0.92;
  }
}

.finish-btn {
  min-width: 164px;
  height: 44px;
  font-weight: 600;
}

.focus-notice {
  margin-top: 16px;
  border-radius: 10px;
}

/* 本轮目标清单卡 */
.task-input-row {
  margin-bottom: 12px;
}

.task-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 220px;
  overflow-y: auto;
}

.task-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 12px;
  border-radius: 10px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);

  &.done .task-text {
    text-decoration: line-through;
    color: var(--el-text-color-placeholder, #94a3b8);
  }

  .task-text {
    font-size: 13.5px;
    color: var(--el-text-color-primary, #1f2937);
    white-space: normal;
    word-break: break-word;
  }
}

.task-empty-hint {
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #64748b);
  padding: 12px 14px;
  border-radius: 10px;
  background: var(--el-fill-color-lighter, #f8fafc);
  border: 1px dashed var(--el-border-color, #dce2ee);
}

.quick-links-bar {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--el-border-color-extra-light, #eef1f7);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.quick-links-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary, #64748b);
}

.quick-links-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.quick-chip {
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid var(--el-border-color-lighter, #e2e8f0);
  background: var(--el-fill-color-lighter, #f8fafc);
  color: var(--el-text-color-regular, #475569);
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    border-color: #4f6ef7;
    color: #4f6ef7;
    background: rgba(79, 110, 247, 0.08);
  }
}

/* 右侧：激励进度卡 */
.reward-count {
  font-size: 13px;
  color: var(--el-text-color-secondary, #64748b);
  font-variant-numeric: tabular-nums;

  strong { color: #4f6ef7; }
}

.tomato-slots {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
  margin-bottom: 14px;
}

.tomato-slot {
  padding: 10px 6px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  text-align: center;
  transition: all 0.2s ease;

  .slot-badge {
    font-size: 12px;
    font-weight: 700;
    color: var(--el-text-color-placeholder, #94a3b8);
  }

  .slot-label {
    font-size: 11px;
    color: var(--el-text-color-secondary, #64748b);
  }

  &.earned {
    background: linear-gradient(135deg, rgba(79, 110, 247, 0.14) 0%, rgba(139, 92, 246, 0.12) 100%);
    border-color: rgba(79, 110, 247, 0.35);

    .slot-badge {
      color: #4f6ef7;
    }

    .slot-label {
      color: var(--el-text-color-primary, #1f2937);
      font-weight: 600;
    }
  }
}

.award-note {
  margin: 12px 0 0;
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #64748b);
  line-height: 1.65;

  strong {
    color: var(--el-text-color-primary, #1f2937);
  }
}

.readiness-insight {
  margin-top: 14px;
  padding: 12px 14px;
  border-radius: 12px;
  background: linear-gradient(135deg, rgba(16, 185, 129, 0.08) 0%, rgba(79, 110, 247, 0.06) 100%);
  border: 1px solid rgba(16, 185, 129, 0.2);

  .insight-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    margin-bottom: 6px;
  }

  .insight-title {
    font-size: 12.5px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1f2937);
  }

  .insight-text {
    margin: 0;
    font-size: 12px;
    line-height: 1.6;
    color: var(--el-text-color-secondary, #475569);
  }
}

/* 右侧：研友自习室伴学 */
.online-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 9px;
  border-radius: 999px;
  background: rgba(16, 185, 129, 0.12);
  color: #059669;

  .online-dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: #10b981;
  }
}

.room-head-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.room-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 12px;
}

.room-pill {
  padding: 4px 11px;
  border-radius: 999px;
  border: 1px solid var(--el-border-color, #e2e8f0);
  background: var(--el-fill-color-blank, #fff);
  color: var(--el-text-color-regular, #475569);
  font-size: 12px;
  cursor: pointer;

  &.active {
    background: #4f6ef7;
    border-color: #4f6ef7;
    color: #fff;
  }
}

.presence-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 220px;
  overflow-y: auto;
}

.presence-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
}

.member-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: linear-gradient(135deg, #4f6ef7 0%, #8b5cf6 100%);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;

  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}

.member-info {
  flex: 1;
  min-width: 0;
}

.member-name-row {
  display: flex;
  align-items: center;
  gap: 6px;

  .member-name {
    font-size: 13px;
    font-weight: 600;
    color: var(--el-text-color-primary, #1f2937);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .member-subject {
    font-size: 11px;
    padding: 1px 7px;
    border-radius: 999px;
    background: rgba(79, 110, 247, 0.1);
    color: #4f6ef7;
    white-space: nowrap;
  }
}

.member-progress-row {
  font-size: 11.5px;
  color: var(--el-text-color-secondary, #64748b);
  margin-top: 2px;
}

.presence-empty {
  padding: 14px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f8fafc);
  border: 1px dashed var(--el-border-color, #dce2ee);
  text-align: center;

  p {
    margin: 0 0 10px;
    font-size: 12.5px;
    line-height: 1.6;
    color: var(--el-text-color-secondary, #64748b);

    &:last-child {
      margin-bottom: 0;
    }
  }
}

/* 右侧：7 日趋势柱状图 & 科目分布 */
.trend-total {
  font-size: 12.5px;
  font-weight: 600;
  color: #4f6ef7;
}

.bar-chart {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 8px;
  align-items: end;
  padding: 6px 4px 2px;
}

.bar-col {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;

  .bar-val {
    font-size: 11px;
    font-weight: 600;
    color: var(--el-text-color-secondary, #64748b);
    height: 15px;
    font-variant-numeric: tabular-nums;
  }

  .bar-track {
    width: 100%;
    max-width: 28px;
    height: 92px;
    border-radius: 8px;
    background: var(--el-fill-color-lighter, #f1f5f9);
    display: flex;
    align-items: flex-end;
    overflow: hidden;
  }

  .bar-fill {
    width: 100%;
    border-radius: 8px;
    background: linear-gradient(180deg, #6382ff 0%, #4f6ef7 100%);
    transition: height 0.35s ease;
  }

  .bar-label {
    font-size: 11px;
    color: var(--el-text-color-secondary, #64748b);
  }

  &.today {
    .bar-val,
    .bar-label {
      color: #4f6ef7;
      font-weight: 700;
    }

    .bar-fill {
      background: linear-gradient(180deg, #8b5cf6 0%, #4f6ef7 100%);
    }
  }
}

.subject-dist {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--el-border-color-extra-light, #eef1f7);
}

.sub-dist-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary, #1f2937);
  margin-bottom: 12px;

  .sub-dist-hint {
    font-size: 11.5px;
    font-weight: 400;
    color: var(--el-text-color-secondary, #94a3b8);
  }
}

.sub-dist-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.sub-dist-row {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.sub-dist-meta {
  display: flex;
  justify-content: space-between;
  font-size: 12.5px;

  .sub-name {
    color: var(--el-text-color-primary, #334155);
    font-weight: 500;
  }

  .sub-nums {
    color: var(--el-text-color-secondary, #64748b);
    font-variant-numeric: tabular-nums;
  }
}

.sub-dist-empty {
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #94a3b8);
}

/* 底部全宽：近期专注记录明细 */
.history-filters {
  display: inline-flex;
  gap: 6px;
}

.filter-pill {
  padding: 4px 12px;
  border-radius: 999px;
  border: 1px solid var(--el-border-color, #e2e8f0);
  background: var(--el-fill-color-blank, #fff);
  color: var(--el-text-color-regular, #475569);
  font-size: 12px;
  cursor: pointer;

  &.active {
    background: #4f6ef7;
    border-color: #4f6ef7;
    color: #fff;
  }
}

.history-table {
  width: 100%;
  border-radius: 10px;
  overflow: hidden;
}

.duration-cell {
  font-variant-numeric: tabular-nums;

  strong.qualified {
    color: #10b981;
  }
}

.exp-badge {
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;

  &.ok {
    background: rgba(16, 185, 129, 0.12);
    color: #059669;
  }

  &.running {
    background: rgba(79, 110, 247, 0.12);
    color: #4f6ef7;
  }

  &.muted {
    background: var(--el-fill-color-lighter, #f1f5f9);
    color: var(--el-text-color-secondary, #94a3b8);
  }
}

@media (max-width: 1120px) {
  .kpi-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .focus-workbench {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .focus-page {
    padding: 14px 14px 36px;
  }

  .kpi-strip {
    grid-template-columns: 1fr;
  }

  .panel-card {
    padding: 18px;
  }

  .config-grid {
    grid-template-columns: 1fr;
  }

  .timer-display {
    font-size: 44px;
  }
}
</style>
