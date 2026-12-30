// v1.6 深度备考 API Service 契约
// 身份由后端 SecurityUtils 从 token 解析；HttpService 自动附加本地 token。
import { HttpService } from './HttpService'
import { PageResponse } from '../models/Models'
import {
  ChapterTreeVO, FavoriteToggleVO, FavoriteCheckVO, FavoriteCardVO,
  WrongBookSummaryVO, WrongCardVO, UserDeckVO, DeckCardVO, DeckShareVO,
  QuizStartVO, QuizReportVO, QuizHistoryVO, CardResourceVO
} from '../models/DeepStudyModels'

// ---------- Phase 1 章节 ----------
export class DeepStudyApiService {
  // 后端 GET /chapter/tree?subjectId=
  static async chapterTree(subjectId: number): Promise<ChapterTreeVO[]> {
    const res = await HttpService.get<ChapterTreeVO[]>('/chapter/tree', { subjectId })
    return res.data || []
  }

  // ---------- Phase 3 收藏 ----------
  // 后端 POST /learning/favorite/toggle {cardId, remark?}
  static async favoriteToggle(cardId: number, remark?: string): Promise<FavoriteToggleVO | null> {
    const body: Record<string, string | number> = { cardId }
    if (remark !== undefined) { body['remark'] = remark }
    const res = await HttpService.post<FavoriteToggleVO>('/learning/favorite/toggle', body)
    return res.data
  }

  // 后端 GET /learning/favorite/check?cardIds=1,2,3
  static async favoriteCheck(cardIds: string): Promise<FavoriteCheckVO[]> {
    const res = await HttpService.get<FavoriteCheckVO[]>('/learning/favorite/check', { cardIds })
    return res.data || []
  }

  // 后端 GET /learning/favorite/list?pageNum=&pageSize=
  static async favoriteList(pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<FavoriteCardVO>> {
    const res = await HttpService.get<PageResponse<FavoriteCardVO>>('/learning/favorite/list', { pageNum, pageSize })
    return res.data || new PageResponse<FavoriteCardVO>()
  }

  // ---------- Phase 3 错题本 ----------
  static async wrongBookSummary(): Promise<WrongBookSummaryVO | null> {
    const res = await HttpService.get<WrongBookSummaryVO>('/learning/wrong-book/summary')
    return res.data
  }

  static async wrongBookList(
    subjectId?: number, sortBy?: string, pageNum: number = 1, pageSize: number = 20
  ): Promise<PageResponse<WrongCardVO>> {
    const params: Record<string, string | number> = { pageNum, pageSize }
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    if (sortBy !== undefined) { params['sortBy'] = sortBy }
    const res = await HttpService.get<PageResponse<WrongCardVO>>('/learning/wrong-book/list', params)
    return res.data || new PageResponse<WrongCardVO>()
  }

  static async wrongBookDismiss(cardId: number): Promise<void> {
    await HttpService.post<void>(`/learning/wrong-book/dismiss/${cardId}`)
  }

  // ---------- Phase 3 卡组 ----------
  static async deckList(): Promise<UserDeckVO[]> {
    const res = await HttpService.get<UserDeckVO[]>('/learning/deck/list')
    return res.data || []
  }

  static async deckCreate(dto: Record<string, string | number>): Promise<UserDeckVO | null> {
    const res = await HttpService.post<UserDeckVO>('/learning/deck', dto)
    return res.data
  }

  static async deckUpdate(deckId: number, dto: Record<string, string | number>): Promise<void> {
    await HttpService.put<void>(`/learning/deck/${deckId}`, dto)
  }

  static async deckDelete(deckId: number): Promise<void> {
    await HttpService.delete<void>(`/learning/deck/${deckId}`)
  }

  static async deckCards(deckId: number): Promise<DeckCardVO[]> {
    const res = await HttpService.get<DeckCardVO[]>(`/learning/deck/${deckId}/cards`)
    return res.data || []
  }

  static async deckAddCards(deckId: number, cardIds: number[]): Promise<number> {
    const res = await HttpService.post<number>(`/learning/deck/${deckId}/cards`, cardIds as object)
    return res.data || 0
  }

  static async deckRemoveCards(deckId: number, cardIds: number[]): Promise<number> {
    // 后端签名为 @RequestBody List<Long> cardIds。当前 HttpService.delete 仅支持 query，
    // 契约层以 cardIds 逗号串传递；若后端改造为 @RequestParam，可直接对接。
    // 字段名/语义保持不变：cardIds = 待移出卡片ID列表。
    const res = await HttpService.delete<number>(`/learning/deck/${deckId}/cards`, {
      cardIds: cardIds.join(',')
    })
    return res.data || 0
  }

  static async deckSharePreview(shareCode: string): Promise<DeckShareVO | null> {
    const res = await HttpService.get<DeckShareVO>(`/learning/deck/share/${shareCode}`)
    return res.data
  }

  static async deckClone(shareCode: string): Promise<UserDeckVO | null> {
    const res = await HttpService.post<UserDeckVO>(`/learning/deck/clone/${shareCode}`)
    return res.data
  }

  // ---------- Phase 4 快测 ----------
  static async quizStart(dto: Record<string, string | number>): Promise<QuizStartVO | null> {
    const res = await HttpService.post<QuizStartVO>('/learning/quiz/start', dto)
    return res.data
  }

  static async quizAnswer(sessionId: number, dto: Record<string, number>): Promise<void> {
    await HttpService.post<void>(`/learning/quiz/${sessionId}/answer`, dto)
  }

  static async quizFinish(sessionId: number, syncToSm2: boolean = false): Promise<QuizReportVO | null> {
    const res = await HttpService.post<QuizReportVO>(
      `/learning/quiz/${sessionId}/finish`, {}, { syncToSm2: syncToSm2 ? 'true' : 'false' }
    )
    return res.data
  }

  static async quizHistory(pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<QuizHistoryVO>> {
    const res = await HttpService.get<PageResponse<QuizHistoryVO>>('/learning/quiz/history', { pageNum, pageSize })
    return res.data || new PageResponse<QuizHistoryVO>()
  }

  static async quizReport(sessionId: number): Promise<QuizReportVO | null> {
    const res = await HttpService.get<QuizReportVO>(`/learning/quiz/${sessionId}/report`)
    return res.data
  }

  // ---------- v6.7 卡片扩展资料（文章/视频外链） ----------
  static async cardResources(cardId: number): Promise<CardResourceVO[]> {
    const res = await HttpService.get<CardResourceVO[]>(`/miniprogram/cards/${cardId}/resources`)
    return res.data || []
  }

  static async addCardResource(cardId: number, dto: Record<string, string | number | boolean>): Promise<CardResourceVO | null> {
    const res = await HttpService.post<CardResourceVO>(`/card/${cardId}/resources`, dto)
    return res.data
  }

  static async deleteCardResource(resourceId: number): Promise<void> {
    await HttpService.delete<void>(`/card/resources/${resourceId}`)
  }
}
