import request from './request'

export interface ExamPaperVO {
  paperId: number
  subjectId: number
  title: string
  examYear?: number
  paperType: string
  durationMinutes: number
  totalScore: number
  questionCount: number
  status: string
  attemptCount?: number
  bestScore?: number
}

export interface ExamQuestionVO {
  questionId: number
  paperId: number
  subjectId: number
  chapterId?: number
  relatedCardId?: number
  questionNo: number
  questionType: 'SINGLE' | 'MULTIPLE' | 'ESSAY'
  stem: string
  optionsJson?: string
  score: number
  difficultyLevel: number
  userAnswer?: string
  answer?: string
  analysis?: string
  isCorrect?: number | null
  scoreAwarded?: number
  convertedCardId?: number
}

export interface ExamStartVO {
  attemptId: number
  paperId: number
  title: string
  durationMinutes: number
  totalScore: number
  startedAt: string
  remainingSeconds?: number
  questions: ExamQuestionVO[]
}

export interface ExamReportVO {
  attemptId: number
  paperId: number
  title: string
  obtainedScore: number
  totalScore: number
  correctCount: number
  wrongCount: number
  pendingEssayCount: number
  spentSeconds: number
  submittedAt: string
  typeAccuracies: { questionType: string; total: number; correct: number; accuracyPercent: number }[]
  subjectAccuracies: { subjectId: number; total: number; correct: number; accuracyPercent: number }[]
  questions: ExamQuestionVO[]
}

export interface ExamAttemptSummaryVO {
  attemptId: number
  paperId: number
  paperTitle: string
  status: string
  obtainedScore?: number
  totalScore: number
  correctCount: number
  wrongCount: number
  spentSeconds: number
  startedAt: string
  submittedAt?: string
}

export interface GraphNodeVO {
  cardId: number
  subjectId: number
  chapterId?: number
  title: string
  difficultyLevel?: number
  masteryStatus: number
  depth: number
}

export interface GraphEdgeVO {
  edgeId: number
  sourceCardId: number
  targetCardId: number
  edgeType: 'PREREQUISITE' | 'CONFUSABLE' | 'RELATED'
  weight: number
  reason?: string
  sourceType?: string
}

export interface KnowledgeGraphVO {
  centerCardId?: number
  subjectId?: number
  nodes: GraphNodeVO[]
  edges: GraphEdgeVO[]
}

export interface SimilarCardVO {
  cardId: number
  subjectId: number
  chapterId?: number
  frontContent: string
  similarity: number
  source: string
}

export const listExamPapers = (subjectId?: number) =>
  request.get<any, { data: ExamPaperVO[] }>('/learning/exam/papers', { params: subjectId ? { subjectId } : undefined })

export const startExamAttempt = (paperId: number) =>
  request.post<any, { data: ExamStartVO }>('/learning/exam/attempts/start', { paperId })

export const resumeExamAttempt = (attemptId: number) =>
  request.get<any, { data: ExamStartVO }>(`/learning/exam/attempts/${attemptId}`)

export const listInProgressAttempts = () =>
  request.get<any, { data: ExamAttemptSummaryVO[] }>('/learning/exam/attempts/in-progress')

export const discardExamAttempt = (attemptId: number) =>
  request.delete(`/learning/exam/attempts/${attemptId}`)

export const saveExamAnswer = (attemptId: number, data: { questionId: number; userAnswer: string; spentSeconds?: number }) =>
  request.post(`/learning/exam/attempts/${attemptId}/save`, data)

export const submitExamAttempt = (attemptId: number) =>
  request.post<any, { data: ExamReportVO }>(`/learning/exam/attempts/${attemptId}/submit`)

export const convertExamWrongToCards = (attemptId: number, data?: { questionIds?: number[]; syncToScheduler?: boolean }) =>
  request.post<any, { data: { draftsCreated: number; syncedToScheduler: number } }>(
    `/learning/exam/attempts/${attemptId}/to-cards`,
    data || {}
  )

export const createDeckFromExamAttempt = (attemptId: number) =>
  request.post<any, { data: { deckId: number; deckName: string; cardCount: number } }>(
    `/learning/deck/from-exam/${attemptId}`
  )

export const listExamHistory = () =>
  request.get<any, { data: ExamAttemptSummaryVO[] }>('/learning/exam/history')

export const getCardKnowledgeGraph = (cardId: number, depth = 2, maxNodes = 30) =>
  request.get<any, { data: KnowledgeGraphVO }>(`/content/graph/card/${cardId}`, { params: { depth, maxNodes } })

export const getSubjectKnowledgeGraph = (subjectId: number, params?: { chapterId?: number; edgeType?: string; maxNodes?: number }) =>
  request.get<any, { data: KnowledgeGraphVO }>(`/content/graph/subject/${subjectId}`, { params })

export const findSimilarCards = (cardId: number, topK = 5) =>
  request.get<any, { data: SimilarCardVO[] }>(`/content/graph/similar/${cardId}`, { params: { topK } })
