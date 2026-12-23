import request from './request'

export interface PlazaDeckVO {
  deckId: number
  ownerId: number
  subjectId?: number
  deckName: string
  description?: string
  coverTheme?: string
  shareCode?: string
  cloneCount: number
  subscriberCount: number
  ratingAvg: number
  ratingCount: number
  contentVersion: number
  hotScore: number
  subscribed: boolean
  syncedVersion?: number
  myRating?: number
  hasUpdate: boolean
  updateTime?: string
}

export interface StudyGroupVO {
  groupId: number
  groupName: string
  description?: string
  subjectId?: number
  inviteCode: string
  ownerId: number
  maxMembers: number
  memberCount: number
  dailyTargetCards: number
  isPublic: number
  joined: boolean
  createTime?: string
}

export interface GroupRankingVO {
  groupId: number
  totalMembers: number
  todayCheckinCount: number
  todayCheckinRatePercent: number
  rankings: {
    rank: number
    userId: number
    checkinDays: number
    totalCards: number
    checkedInToday: boolean
  }[]
}

export const listPlazaDecks = (params?: { subjectId?: number; keyword?: string; sortBy?: string }) =>
  request.get<any, { data: PlazaDeckVO[] }>('/learning/plaza/decks', { params })

export const toggleDeckSubscribe = (deckId: number) =>
  request.post<any, { data: { subscribed: boolean; subscriberCount: number } }>(`/learning/plaza/decks/${deckId}/subscribe`)

export const ratePlazaDeck = (deckId: number, rating: number) =>
  request.post<any, { data: PlazaDeckVO }>(`/learning/plaza/decks/${deckId}/rate`, { rating })

export const syncDeckSubscription = (deckId: number) =>
  request.post<any, { data: { updated: boolean; syncedVersion: number } }>(`/learning/plaza/decks/${deckId}/sync`)

export const listMySubscriptions = () =>
  request.get<any, { data: PlazaDeckVO[] }>('/learning/plaza/subscriptions')

export const listStudyGroups = (params?: { subjectId?: number; mineOnly?: boolean }) =>
  request.get<any, { data: StudyGroupVO[] }>('/community/groups', { params })

export const createStudyGroup = (data: { groupName: string; description?: string; dailyTargetCards?: number; maxMembers?: number }) =>
  request.post<any, { data: StudyGroupVO }>('/community/groups', data)

export const joinStudyGroup = (data: { groupId?: number; inviteCode?: string }) =>
  request.post<any, { data: StudyGroupVO }>('/community/groups/join', data)

export const leaveStudyGroup = (groupId: number) =>
  request.post(`/community/groups/${groupId}/leave`)

export const checkinStudyGroup = (groupId: number, data: { studiedCards: number; note?: string }) =>
  request.post(`/community/groups/${groupId}/checkin`, data)

export const getStudyGroupRanking = (groupId: number) =>
  request.get<any, { data: GroupRankingVO }>(`/community/groups/${groupId}/ranking`)

export const listMyContributions = () =>
  request.get<any, { data: { totalExpAwarded: number; count: number; records: any[] } }>('/community/contributions/my')

export interface GroupPresenceVO {
  groupId: number
  focusingCount: number
  members: {
    userId: number
    nickname: string
    avatar: string | null
    subjectId: number | null
    status: string
    remainingMinutes: number
    plannedMinutes: number
    cheerCount: number
  }[]
}

export interface GroupCheerVO {
  groupId: number
  targetUserId: number
  counted: boolean
  cheerCount: number
  message: string
}

export const getStudyGroupPresence = (groupId: number) =>
  request.get<any, { data: GroupPresenceVO }>(`/community/groups/${groupId}/presence`)

export const cheerStudyGroupMember = (groupId: number, targetUserId: number) =>
  request.post<any, { data: GroupCheerVO }>(`/community/groups/${groupId}/cheer`, { targetUserId })
