// v2.7 真题模考：试卷列表 / 答题 / 诊断报告 / 错题一键转闪卡
import { router } from '@kit.ArkUI'
import {
  V2ApiService, V2ExamPaperVO, V2ExamStartVO, V2ExamReportVO, V2ExamQuestionVO, V2TypeAccuracyItem
} from '../services/V2ApiService'
import { ThemeTokens } from '../common/ThemeTokens'
import { DeckQuickToolsCard } from '../components/DeckQuickToolsCard'

@Entry
@Component
struct ExamPage {
  @State papers: V2ExamPaperVO[] = []
  @State session: V2ExamStartVO | null = null
  @State report: V2ExamReportVO | null = null
  @State answers: Record<number, string> = {}
  @State isLoading: boolean = true
  @State message: string = ''

  aboutToAppear(): void {
    this.loadPapers()
  }

  async loadPapers(): Promise<void> {
    this.isLoading = true
    try {
      this.papers = await V2ApiService.examPapers()
    } catch (e) {
      this.message = (e as Error).message || '加载失败'
    }
    this.isLoading = false
  }

  async startExam(paperId: number): Promise<void> {
    this.isLoading = true
    try {
      this.session = await V2ApiService.examStart(paperId)
      this.answers = {}
      this.report = null
    } catch (e) {
      this.message = (e as Error).message || '开考失败'
    }
    this.isLoading = false
  }

  async saveAnswer(attemptId: number, questionId: number, value: string): Promise<void> {
    this.answers[questionId] = value
    try {
      await V2ApiService.examSaveAnswer(attemptId, { 'questionId': questionId, 'userAnswer': value })
    } catch (_) {}
  }

  async submitExam(attemptId: number): Promise<void> {
    this.isLoading = true
    try {
      this.report = await V2ApiService.examSubmit(attemptId)
      this.session = null
    } catch (e) {
      this.message = (e as Error).message || '交卷失败'
    }
    this.isLoading = false
  }

  async convertWrongToCards(attemptId: number): Promise<void> {
    try {
      await V2ApiService.examConvertWrongToCards(attemptId, { 'syncToScheduler': true })
      this.message = '错题已转存并回流复习调度'
    } catch (e) {
      this.message = (e as Error).message || '转卡失败'
    }
  }

  async packWrongToDeck(attemptId: number): Promise<void> {
    try {
      await V2ApiService.createDeckFromExamAttempt(attemptId)
      this.message = '已打包为专项卡组，可在卡组列表中开刷'
    } catch (e) {
      this.message = (e as Error).message || '打包失败'
    }
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor(ThemeTokens.TEXT_PRIMARY)
          .onClick(() => {
            if (this.session || this.report) {
              this.session = null
              this.report = null
              this.answers = {}
            } else {
              router.back()
            }
          })
        Text(this.report ? '诊断报告' : (this.session ? '真题答题' : '真题模考'))
          .fontSize(18).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY).margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(ThemeTokens.SURFACE_LIGHT)

      Scroll() {
        Column({ space: 12 }) {
          if (this.message.length > 0) {
            Text(this.message).fontSize(13).fontColor(ThemeTokens.PRIMARY)
              .width('100%').padding(12).backgroundColor(ThemeTokens.PRIMARY_SOFT).borderRadius(8)
          }

          if (this.report) {
            Column({ space: 8 }) {
              Text('诊断报告').fontSize(16).fontWeight(FontWeight.Bold).fontColor(Color.White)
              Text(`得分 ${this.report.obtainedScore} / ${this.report.totalScore}`)
                .fontSize(24).fontWeight(FontWeight.Bold).fontColor(Color.White)
              Text(`答对 ${this.report.correctCount} 题 · 答错 ${this.report.wrongCount} 题 · 待评简答 ${this.report.pendingEssayCount} 题`)
                .fontSize(12).fontColor(Color.White)
            }
            .width('100%').alignItems(HorizontalAlign.Start)
            .padding(20).backgroundColor(ThemeTokens.PRIMARY).borderRadius(ThemeTokens.RADIUS_CARD)

            ForEach(this.report.typeAccuracies, (item: V2TypeAccuracyItem) => {
              Row() {
                Text(item.questionType).fontSize(13).fontColor(ThemeTokens.TEXT_PRIMARY)
                Blank()
                Text(`${item.correct}/${item.total} · ${item.accuracyPercent.toFixed(1)}%`)
                  .fontSize(12).fontColor(ThemeTokens.TEXT_SECONDARY)
              }
              .width('100%').padding(12).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(10)
            }, (item: V2TypeAccuracyItem) => item.questionType)

            Button('错题一键转闪卡回流').width('100%').height(44)
              .backgroundColor(ThemeTokens.SUCCESS)
              .onClick(() => this.convertWrongToCards(this.report!.attemptId))
            Button('错题打包为专项卡组').width('100%').height(44)
              .fontColor(ThemeTokens.PRIMARY)
              .backgroundColor(ThemeTokens.PRIMARY_SOFT)
              .onClick(() => this.packWrongToDeck(this.report!.attemptId))
          } else if (this.session) {
            ForEach(this.session.questions, (q: V2ExamQuestionVO) => {
              Column({ space: 8 }) {
                Text(`${q.questionNo}. [${q.questionType}] ${q.stem}`)
                  .fontSize(14).fontColor(ThemeTokens.TEXT_PRIMARY)
                TextInput({ placeholder: '输入答案（如 A 或 AC）', text: this.answers[q.questionId] || '' })
                  .width('100%').backgroundColor(ThemeTokens.CANVAS_LIGHT)
                  .onChange((value: string) => this.saveAnswer(this.session!.attemptId, q.questionId, value))
              }
              .width('100%').alignItems(HorizontalAlign.Start)
              .padding(12).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(10)
            }, (q: V2ExamQuestionVO) => `${q.questionId}`)

            Button('交卷判分').width('100%').height(44).backgroundColor(ThemeTokens.PRIMARY)
              .onClick(() => this.submitExam(this.session!.attemptId))
          } else {
            Text('已发布试卷').fontSize(17).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
            if (this.papers.length === 0 && !this.isLoading) {
              Text('暂无已发布真题试卷').fontSize(14).fontColor(ThemeTokens.TEXT_SECONDARY)
            }
            ForEach(this.papers, (paper: V2ExamPaperVO) => {
              Column({ space: 8 }) {
                Text(paper.title).fontSize(15).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
                Text(`时长 ${paper.durationMinutes} 分钟 · 共 ${paper.questionCount} 题 · 满分 ${paper.totalScore}`)
                  .fontSize(12).fontColor(ThemeTokens.TEXT_SECONDARY)
                Button('开始模考').width('100%').height(36).backgroundColor(ThemeTokens.PRIMARY)
                  .onClick(() => this.startExam(paper.paperId))
              }
              .width('100%').alignItems(HorizontalAlign.Start)
              .padding(16).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(12)
            }, (paper: V2ExamPaperVO) => `${paper.paperId}`)

            DeckQuickToolsCard()
          }
        }
        .width('100%').padding(16)
      }
      .layoutWeight(1).width('100%').scrollBar(BarState.Off)
    }
    .width('100%').height('100%').backgroundColor(ThemeTokens.CANVAS_LIGHT)
  }
}
