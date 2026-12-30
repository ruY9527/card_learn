import request from './request'

export interface NoteVO {
  commentId: number
  cardId: number
  cardFrontContent?: string
  subjectName?: string
  userId?: number
  userNickname?: string
  content: string
  rating?: number | null
  likeCount?: number
  replyCount?: number
  createTime?: string
  updateTime?: string
}

export interface NoteQueryParams {
  pageNum?: number
  pageSize?: number
  cardId?: number
  subjectId?: number
  keyword?: string
  startDate?: string
  endDate?: string
}

export interface NotePageResult {
  records: NoteVO[]
  total: number
  current?: number
  size?: number
}

export const getMyNotes = (params: NoteQueryParams = {}) =>
  request.get<any, { data: NotePageResult }>('/miniprogram/note/my', { params })

export const createCardNote = (cardId: number, content: string) =>
  request.post<any, { data: number }>('/miniprogram/comment/submit', {
    cardId,
    content: content.trim(),
    commentType: 'NEUTRAL',
    isNote: 1
  })

export const updateCardNote = (noteId: number, content: string) =>
  request.put<any, { data: void }>(`/miniprogram/note/${noteId}`, {
    content: content.trim()
  })

export const deleteCardNote = (noteId: number) =>
  request.delete<any, { data: void }>(`/miniprogram/note/${noteId}`)

export const exportMyNotes = (params: NoteQueryParams = {}) =>
  request.get<any, { data: string }>('/miniprogram/note/export', { params })
