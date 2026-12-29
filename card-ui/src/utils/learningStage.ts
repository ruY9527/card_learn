/**
 * 全学段学习分类工具（v6.0，无副作用纯函数）。
 * 编码与后端 LearningStage 枚举严格一致。
 */

export type LearningStageCode =
  | 'MIDDLE'
  | 'HIGH'
  | 'COLLEGE'
  | 'POSTGRAD'
  | 'CERT'
  | 'GENERAL'

export interface LearningStageMeta {
  stageCode: LearningStageCode
  stageName: string
  subtitle: string
  sortOrder: number
}

export const LEARNING_STAGES: LearningStageMeta[] = [
  { stageCode: 'MIDDLE', stageName: '初中学习', subtitle: '中考核心公式、概念与基础突破', sortOrder: 10 },
  { stageCode: 'HIGH', stageName: '高中学习', subtitle: '高考高频考点、模型与解题套路', sortOrder: 20 },
  { stageCode: 'COLLEGE', stageName: '大学学习', subtitle: '期末突击、四六级、高数与专业课', sortOrder: 30 },
  { stageCode: 'POSTGRAD', stageName: '考研备考', subtitle: '408 / 308 及多学科深度冲刺', sortOrder: 40 },
  { stageCode: 'CERT', stageName: '职业考证', subtitle: '考纲标准、法规要点与实务判断', sortOrder: 50 },
  { stageCode: 'GENERAL', stageName: '通用学习', subtitle: '通识技能、语言阅读与长期记忆', sortOrder: 60 }
]

export function getStageMeta(code?: string | null): LearningStageMeta {
  const normalized = (code || '').trim().toUpperCase()
  const matched = LEARNING_STAGES.find((s) => s.stageCode === normalized)
  return matched || LEARNING_STAGES[3] // 默认 POSTGRAD，向后兼容存量数据
}

export function getStageTagType(code?: string | null): 'success' | 'warning' | 'info' | 'danger' | '' {
  switch ((code || '').trim().toUpperCase()) {
    case 'MIDDLE':
      return 'success'
    case 'HIGH':
      return 'warning'
    case 'COLLEGE':
      return ''
    case 'POSTGRAD':
      return 'danger'
    default:
      return 'info'
  }
}

export function getStageHeroSubtitle(code?: string | null): string {
  if (!code || !code.trim()) {
    return '覆盖初中、高中、大学、考研、考证与通用学习的智能闪卡平台'
  }
  const meta = getStageMeta(code)
  return `${meta.stageName} · ${meta.subtitle}`
}
