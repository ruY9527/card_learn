import { ref } from 'vue'
import { getLearnerPlatformConfig } from '@/api/adminGovernance'
import type { LearnPlatformConfig } from '@/api/adminGovernance'

export const DEFAULT_LEARN_PLATFORM_CONFIG: LearnPlatformConfig = {
  shortcuts: [
    { key: 'study', path: '/learn/study', icon: '🎯', title: '开始刷卡片', desc: '选择科目，开始高效学习', enabled: true, primary: true, sortOrder: 1 },
    { key: 'chapters', path: '/learn/chapters', icon: '🌳', title: '按章节学习', desc: '沿教材目录推进，查看章节掌握率', enabled: true, primary: false, sortOrder: 2 },
    { key: 'wrong-book', path: '/learn/wrong-book', icon: '📕', title: '错题本与卡组', desc: '错题清零、收藏与自建卡组', enabled: true, primary: false, sortOrder: 3 },
    { key: 'quiz', path: '/learn/quiz', icon: '⏱️', title: '考前冲刺快测', desc: '限时组卷，生成薄弱诊断报告', enabled: true, primary: false, sortOrder: 4 },
    { key: 'roadmap', path: '/learn/roadmap', icon: '🧭', title: '自适应路线图', desc: '按考期拆解周里程碑与今日任务', enabled: true, primary: false, sortOrder: 5 },
    { key: 'exam', path: '/learn/exam', icon: '📝', title: '真题模考中心', desc: '限时答题、自动判分与错题回流', enabled: true, primary: false, sortOrder: 6 },
    { key: 'question-bank', path: '/learn/question-bank', icon: '🧩', title: '题库与真题专练', desc: '按题源/年份刷题，双向溯源知识卡', enabled: true, primary: false, sortOrder: 7 },
    { key: 'sprint', path: '/learn/sprint', icon: '⚠️', title: '考前风险预测', desc: '定位高危遗忘考点并导出速查表', enabled: true, primary: false, sortOrder: 8 },
    { key: 'graph', path: '/learn/graph', icon: '🕸️', title: '知识关联图谱', desc: '前置依赖、易混对比与相似推荐', enabled: true, primary: false, sortOrder: 9 },
    { key: 'audio', path: '/learn/audio', icon: '🎧', title: '通勤语音听背', desc: 'TTS 顺序朗读，碎片时间磨耳朵', enabled: true, primary: false, sortOrder: 10 },
    { key: 'plaza', path: '/learn/plaza', icon: '👥', title: '卡组广场与自习室', desc: '订阅公开卡组、组队打卡周榜', enabled: true, primary: false, sortOrder: 11 },
    { key: 'focus', path: '/learn/focus', icon: '🍅', title: '专注番茄钟', desc: '沉浸计时自习，有效时长奖励经验', enabled: true, primary: false, sortOrder: 12 },
    { key: 'ai-hub', path: '/learn/ai-hub', icon: '🤖', title: '多模型 AI 工作台', desc: '私教深聊、多 AI 圆桌协同与双模型竞技场', enabled: true, primary: false, sortOrder: 13 }
  ],
  focus: {
    minAwardMinutes: 10,
    dailyAwardLimit: 4,
    awardExp: 20,
    dailyGoalMinutes: 60,
    presets: [
      { minutes: 20, label: '20m 通用' },
      { minutes: 25, label: '25m 初中' },
      { minutes: 30, label: '30m 大学/考证' },
      { minutes: 40, label: '40m 高中' },
      { minutes: 50, label: '50m 考研' }
    ]
  },
  quiz: {
    defaultCount: 10,
    defaultTimeLimitMinutes: 15,
    defaultSyncToSm2: true
  },
  sprintRisk: {
    defaultTopK: 20,
    cheatSheetTopK: 30,
    highRiskThreshold: 70,
    mediumRiskThreshold: 40
  },
  audio: {
    defaultLimit: 20,
    defaultRate: 1.0,
    defaultPauseSeconds: 4,
    sortStrategy: 'DIFFICULTY_DESC'
  },
  roadmap: {
    defaultDailyNewCards: 20,
    defaultSprintReserveDays: 14,
    templates: [
      { id: 'kaoyan-408', title: '2027 考研 408 全程备考', targetExamDate: '2026-12-19', dailyNewCards: 25, sprintReserveDays: 21, description: '适合计算机 408 四科系统推进，考前预留 3 周冲刺复盘' },
      { id: 'cert-sprint', title: '职业考证 60 天突击', targetExamDate: '2027-03-15', dailyNewCards: 30, sprintReserveDays: 10, description: '高频考点高强度记忆，考前留 10 天刷真题与高危抢救' },
      { id: 'steady-daily', title: '日常稳健夯实计划', targetExamDate: '2027-06-07', dailyNewCards: 15, sprintReserveDays: 14, description: '适合高中/大学期中期末长期稳步积累，降低复习堆积' }
    ]
  },
  community: {
    allowPublicDeck: true,
    allowCreateGroup: true,
    maxCardsPerDeck: 500,
    defaultGroupMaxMembers: 50
  }
}

const configState = ref<LearnPlatformConfig>(JSON.parse(JSON.stringify(DEFAULT_LEARN_PLATFORM_CONFIG)))
let loadedOnce = false
let inflight: Promise<LearnPlatformConfig> | null = null

export function useLearnPlatformConfig() {
  const loadPlatformConfig = async (force = false): Promise<LearnPlatformConfig> => {
    if (loadedOnce && !force) {
      return configState.value
    }
    if (inflight && !force) {
      return inflight
    }
    inflight = getLearnerPlatformConfig()
      .then((res) => {
        if (res && res.data) {
          const mergedShortcuts = [...(res.data.shortcuts || [])]
          for (const defItem of DEFAULT_LEARN_PLATFORM_CONFIG.shortcuts) {
            if (!mergedShortcuts.some((s) => s.key === defItem.key || s.path === defItem.path)) {
              mergedShortcuts.push({ ...defItem })
            }
          }
          configState.value = {
            ...DEFAULT_LEARN_PLATFORM_CONFIG,
            ...res.data,
            shortcuts: mergedShortcuts
          }
          loadedOnce = true
        }
        return configState.value
      })
      .catch(() => configState.value)
      .finally(() => {
        inflight = null
      })
    return inflight
  }

  return {
    platformConfig: configState,
    loadPlatformConfig
  }
}
