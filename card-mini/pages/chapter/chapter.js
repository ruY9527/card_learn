// pages/chapter/chapter.js — v1.6 按章节学习视图
const { getChapterTree, getSubjectList, getChapterQuestionSummaries } = require('../../utils/request')

Page({
  data: {
    loading: true,
    subjects: [],
    subjectIndex: -1,
    subjectId: null,
    subjectName: '',
    tree: [],
    expanded: {},
    hasChapters: false
  },

  onLoad(options) {
    this.loadSubjects()
    if (options.subjectId) {
      const subjectId = parseInt(options.subjectId)
      if (options.subjectName) {
        try {
          this.setData({ subjectName: decodeURIComponent(options.subjectName) })
        } catch (e) {
          this.setData({ subjectName: options.subjectName })
        }
      }
      this.setData({ subjectId }, () => this.loadTree(subjectId))
    }
  },

  loadSubjects() {
    getSubjectList().then(res => {
      const list = (res.data && res.data.records) ? res.data.records : (Array.isArray(res.data) ? res.data : [])
      this.setData({ subjects: list })
    }).catch(() => {})
  },

  onSubjectChange(e) {
    const idx = Number(e.detail.value)
    if (idx < 0) return
    const subject = this.data.subjects[idx]
    this.setData({
      subjectIndex: idx,
      subjectId: subject.subjectId,
      subjectName: subject.subjectName,
      expanded: {},
      tree: []
    }, () => this.loadTree(subject.subjectId))
  },

  loadTree(subjectId) {
    this.setData({ loading: true })
    Promise.all([
      getChapterTree(subjectId).catch(() => ({ data: [] })),
      getChapterQuestionSummaries(subjectId).catch(() => ({ data: [] }))
    ]).then(([res, qRes]) => {
      const qMap = {}
      ;((qRes && qRes.data) || []).forEach((item) => {
        qMap[item.chapterId] = item
      })
      const attach = (nodes) => (nodes || []).map((n) => {
        const qInfo = qMap[n.chapterId] || null
        return Object.assign({}, n, {
          questionCount: qInfo ? qInfo.totalCount : 0,
          questionAccuracy: qInfo ? qInfo.accuracyRate : 0,
          children: attach(n.children || [])
        })
      })
      const tree = attach(res.data || [])
      // 默认展开顶级章
      const expanded = {}
      for (let i = 0; i < tree.length; i++) {
        expanded[tree[i].chapterId] = true
      }
      this.setData({ tree, expanded, hasChapters: tree.length > 0, loading: false })
    }).catch(() => this.setData({ tree: [], hasChapters: false, loading: false }))
  },

  practiceChapterQuestions(e) {
    const ch = e.currentTarget.dataset.chapter
    if (!ch) return
    wx.navigateTo({
      url: `/pages/question-bank/question-bank?subjectId=${ch.subjectId || this.data.subjectId}&chapterId=${ch.chapterId}`
    })
  },

  toggleExpand(e) {
    const chapterId = e.currentTarget.dataset.chapterid
    const expanded = Object.assign({}, this.data.expanded)
    expanded[chapterId] = !expanded[chapterId]
    this.setData({ expanded })
  },

  startChapter(e) {
    const chapter = e.currentTarget.dataset.chapter
    if (!chapter || !chapter.chapterId) return
    if (!chapter.totalCards) {
      wx.showToast({ title: '本章暂无卡片', icon: 'none' })
      return
    }
    wx.navigateTo({
      url: `/pages/quiz/quiz?mode=CHAPTER&subjectId=${chapter.subjectId}&chapterId=${chapter.chapterId}&count=10`
    })
  },

  studyChapter(e) {
    const chapter = e.currentTarget.dataset.chapter
    if (!chapter) return
    wx.navigateTo({
      url: `/pages/study/study?subjectId=${chapter.subjectId}&subjectName=${encodeURIComponent(this.data.subjectName)}&chapterId=${chapter.chapterId}`
    })
  }
})
