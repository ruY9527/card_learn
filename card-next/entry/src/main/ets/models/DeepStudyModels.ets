// v1.6 深度备考契约：字段名与后端 VO/DTO 严格逐字一致
// （章节树 / 挖空卡 / 收藏 / 错题本 / 卡组 / 快测）

// ---------- Phase 1 章节目录树 ----------
export class ChapterTreeVO {
  chapterId: number = 0
  subjectId: number = 0
  parentId: number = 0
  chapterName: string = ''
  orderNum: number = 0
  description: string = ''
  totalCards: number = 0
  masteredCards: number = 0
  dueCards: number = 0
  masteryRate: number = 0
  children: ChapterTreeVO[] = []
}

// ---------- Phase 2 挖空卡摘要 ----------
export class ClozeCardVO {
  cardId: number = 0
  cardType: string = ''
  clozeCount: number = 0
  frontContent: string = ''
  backContent: string = ''
}

// ---------- Phase 3 收藏夹 ----------
export class FavoriteToggleVO {
  favorited: boolean = false
  totalCount: number = 0
}

export class FavoriteCheckVO {
  cardId: number = 0
  favorited: boolean = false
}

export class FavoriteCardVO {
  cardId: number = 0
  subjectId: number = 0
  subjectName: string = ''
  chapterId: number = 0
  cardType: string = ''
  clozeCount: number = 0
  frontContent: string = ''
  backContent: string = ''
  status: number = 0
  remark: string = ''
  favoriteTime: string = ''
}

// ---------- Phase 3 错题本 ----------
export class SubjectWrongCountVO {
  subjectId: number = 0
  subjectName: string = ''
  count: number = 0
}

export class WrongBookSummaryVO {
  totalCount: number = 0
  todayDismissed: number = 0
  subjectCounts: SubjectWrongCountVO[] = []
}

export class WrongCardVO {
  cardId: number = 0
  subjectId: number = 0
  subjectName: string = ''
  chapterId: number = 0
  frontContent: string = ''
  backContent: string = ''
  cardType: string = ''
  clozeCount: number = 0
  status: number = 0
  failStreak: number = 0
  lastQuality: number = 0
  lastStudyTime: string = ''
}

// ---------- Phase 3 自定义卡组 ----------
export class UserDeckVO {
  deckId: number = 0
  userId: number = 0
  deckName: string = ''
  description: string = ''
  coverTheme: string = ''
  isPublic: number = 0
  shareCode: string = ''
  cloneCount: number = 0
  cardCount: number = 0
  masteredCount: number = 0
  createTime: string = ''
}

export class DeckCardVO {
  cardId: number = 0
  subjectId: number = 0
  subjectName: string = ''
  frontContent: string = ''
  backContent: string = ''
  cardType: string = ''
  clozeCount: number = 0
  sortOrder: number = 0
  status: number = 0
}

export class DeckShareVO {
  deckId: number = 0
  deckName: string = ''
  description: string = ''
  coverTheme: string = ''
  cloneCount: number = 0
  cardCount: number = 0
  sampleCards: DeckCardVO[] = []
}

// ---------- Phase 4 冲刺快测 ----------
export class QuizItemVO {
  seqNo: number = 0
  cardId: number = 0
  subjectId: number = 0
  chapterId: number = 0
  cardType: string = ''
  frontContent: string = ''
  backContent: string = ''
}

export class QuizStartVO {
  sessionId: number = 0
  mode: string = ''
  totalCount: number = 0
  timeLimitSec: number = 0
  items: QuizItemVO[] = []
}

export class ChapterAccuracyVO {
  chapterId: number = 0
  chapterName: string = ''
  total: number = 0
  correct: number = 0
  accuracy: number = 0
}

export class SubjectAccuracyVO {
  subjectId: number = 0
  subjectName: string = ''
  total: number = 0
  correct: number = 0
  accuracy: number = 0
}

export class QuizSlowCardVO {
  cardId: number = 0
  frontContent: string = ''
  timeSpentSec: number = 0
  resultStatus: number = 0
}

export class QuizReportVO {
  sessionId: number = 0
  mode: string = ''
  totalCount: number = 0
  answeredCount: number = 0
  correctCount: number = 0
  fuzzyCount: number = 0
  wrongCount: number = 0
  score: number = 0
  timeLimitSec: number = 0
  timeSpentSec: number = 0
  startTime: string = ''
  finishTime: string = ''
  chapterAccuracy: ChapterAccuracyVO[] = []
  subjectAccuracy: SubjectAccuracyVO[] = []
  slowestCards: QuizSlowCardVO[] = []
  wrongCardIds: number[] = []
}

export class QuizHistoryVO {
  sessionId: number = 0
  mode: string = ''
  subjectId: number = 0
  chapterId: number = 0
  deckId: number = 0
  totalCount: number = 0
  answeredCount: number = 0
  correctCount: number = 0
  score: number = 0
  status: string = ''
  startTime: string = ''
  finishTime: string = ''
}


// ---------- v6.7 卡片扩展资料（文章/视频外链） ----------
export class CardResourceVO {
  resourceId: number = 0
  cardId: number = 0
  resourceType: string = 'ARTICLE'
  title: string = ''
  url: string = ''
  jumpUrl: string = ''
  embedUrl: string = ''
  platform: string = 'WEB'
  startSeconds: number = 0
  extractedSummary: string = ''
  scope: string = 'PUBLIC'
  linkStatus: string = 'UNKNOWN'
  editable: boolean = false
}
