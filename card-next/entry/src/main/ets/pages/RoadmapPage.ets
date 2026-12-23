// v2.7 自适应备考路线图：今日任务 / 周里程碑 / 一键动态重排
import { router } from '@kit.ArkUI'
import { V2ApiService, V2RoadmapTodayVO, V2RoadmapDetailVO, V2MilestoneVO, V2TodayNewCardItem } from '../services/V2ApiService'
import { ThemeTokens } from '../common/ThemeTokens'

@Entry
@Component
struct RoadmapPage {
  @State today: V2RoadmapTodayVO | null = null
  @State active: V2RoadmapDetailVO | null = null
  @State isLoading: boolean = true
  @State isReplanning: boolean = false
  @State message: string = ''

  aboutToAppear(): void {
    this.loadAll()
  }

  async loadAll(): Promise<void> {
    this.isLoading = true
    try {
      this.today = await V2ApiService.roadmapToday()
      this.active = await V2ApiService.roadmapActive()
    } catch (e) {
      this.message = (e as Error).message || '加载失败'
    }
    this.isLoading = false
  }

  async replan(): Promise<void> {
    this.isReplanning = true
    try {
      this.active = await V2ApiService.roadmapReplan()
      this.today = await V2ApiService.roadmapToday()
      this.message = '已按剩余天数动态重排'
    } catch (e) {
      this.message = (e as Error).message || '重排失败'
    }
    this.isReplanning = false
  }

  @Builder
  metric(title: string, value: number) {
    Column() {
      Text(`${value}`).fontSize(20).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.PRIMARY)
      Text(title).fontSize(11).fontColor(ThemeTokens.TEXT_SECONDARY).margin({ top: 2 })
    }
    .layoutWeight(1)
    .padding({ top: 10, bottom: 10 })
    .backgroundColor(ThemeTokens.CANVAS_LIGHT)
    .borderRadius(8)
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor(ThemeTokens.TEXT_PRIMARY)
          .onClick(() => router.back())
        Text('备考路线图').fontSize(18).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
          .margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(ThemeTokens.SURFACE_LIGHT)

      Scroll() {
        Column({ space: 12 }) {
          if (this.message.length > 0) {
            Text(this.message).fontSize(13).fontColor(ThemeTokens.PRIMARY)
              .width('100%').padding(12).backgroundColor(ThemeTokens.PRIMARY_SOFT).borderRadius(8)
          }

          Column({ space: 10 }) {
            Row() {
              Text('今日备考清单').fontSize(17).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
              Blank()
              if (this.today && this.today.daysToExam > 0) {
                Text(`距考试 ${this.today.daysToExam} 天`).fontSize(12).fontColor(ThemeTokens.PRIMARY)
                  .padding({ left: 8, right: 8, top: 4, bottom: 4 })
                  .backgroundColor(ThemeTokens.PRIMARY_SOFT).borderRadius(999)
              }
            }
            .width('100%')

            Row({ space: 8 }) {
              this.metric('待新学', this.today ? this.today.dailyNewTarget : 0)
              this.metric('到期复习', this.today ? this.today.todayDueReviewCount : 0)
              this.metric('当前周', this.today ? this.today.currentWeekIndex : 0)
            }
            .width('100%')

            if (this.today && this.today.roadmapTitle.length > 0) {
              Text(this.today.roadmapTitle).fontSize(13).fontColor(ThemeTokens.TEXT_SECONDARY)
            }
            if (this.today && this.today.paceStatus.length > 0) {
              Text(`推进状态：${this.today.paceStatus}`).fontSize(12).fontColor(ThemeTokens.TEXT_SECONDARY)
            }

            Button(this.isReplanning ? '重排中...' : '一键动态重排')
              .width('100%').height(42).backgroundColor(ThemeTokens.PRIMARY)
              .enabled(!this.isReplanning)
              .onClick(() => this.replan())
          }
          .width('100%').padding(16).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(ThemeTokens.RADIUS_CARD)

          if (this.today && this.today.newCards.length > 0) {
            Text(`今日新学（${this.today.newCards.length} 张）`).fontSize(15)
              .fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
            ForEach(this.today.newCards, (item: V2TodayNewCardItem) => {
              Column({ space: 4 }) {
                Text(item.subjectName || '科目').fontSize(11).fontColor(ThemeTokens.PRIMARY)
                Text(item.frontContent || '').fontSize(14).fontColor(ThemeTokens.TEXT_PRIMARY).maxLines(2)
              }
              .width('100%').alignItems(HorizontalAlign.Start)
              .padding(12).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(10)
            }, (item: V2TodayNewCardItem) => `${item.cardId}`)
          }

          Text('周里程碑').fontSize(15).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
          if (this.active) {
            ForEach(this.active.milestones, (item: V2MilestoneVO) => {
              Column({ space: 6 }) {
                Row() {
                  Text(`第 ${item.weekIndex} 周 · ${item.chapterName || item.subjectName || '复习任务'}`)
                    .fontSize(14).fontWeight(FontWeight.Medium).fontColor(ThemeTokens.TEXT_PRIMARY)
                  Blank()
                  Text(item.status).fontSize(11).fontColor(ThemeTokens.TEXT_SECONDARY)
                }
                .width('100%')
                Progress({ value: item.targetCards > 0 ? Math.round(item.completedCards * 100 / item.targetCards) : 0,
                  total: 100, type: ProgressType.Linear })
                  .width('100%').height(6).color(ThemeTokens.PRIMARY).backgroundColor(ThemeTokens.PRIMARY_SOFT)
                Text(`已完成 ${item.completedCards} / ${item.targetCards} 张`)
                  .fontSize(11).fontColor(ThemeTokens.TEXT_SECONDARY)
              }
              .width('100%').alignItems(HorizontalAlign.Start)
              .padding(12).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(10)
            }, (item: V2MilestoneVO) => `${item.milestoneId}`)
          } else if (!this.isLoading) {
            Text('尚未生成备考路线图，点击上方一键动态重排')
              .fontSize(13).fontColor(ThemeTokens.TEXT_SECONDARY)
          }
        }
        .width('100%').padding(16)
      }
      .layoutWeight(1).width('100%').scrollBar(BarState.Off)
    }
    .width('100%').height('100%').backgroundColor(ThemeTokens.CANVAS_LIGHT)
  }
}
