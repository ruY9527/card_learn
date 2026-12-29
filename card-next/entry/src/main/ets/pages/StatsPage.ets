import { router } from '@kit.ArkUI'
import { CardApiService } from '../services/ApiService'
import { V2ApiService, V3WeakTagVO } from '../services/V2ApiService'
import { appState } from '../common/AppState'

@Entry
@Component
struct StatsPage {
  @State currentStreak: number = 0
  @State longestStreak: number = 0
  @State todayLearned: number = 0
  @State masteryRate: number = 0
  @State weakTags: V3WeakTagVO[] = []
  @State stageNames: string[] = []

  aboutToAppear(): void {
    this.loadStats()
  }

  async loadStats(): Promise<void> {
    const userId = appState.userInfo ? appState.userInfo.userId : undefined
    const stats = await CardApiService.getStudyStats(userId)
    if (stats) {
      this.currentStreak = stats.currentStreak
      this.longestStreak = stats.longestStreak
      this.todayLearned = stats.todayLearned
      this.masteryRate = stats.masteryRate
    }
    try {
      this.weakTags = await V2ApiService.weakTags({ limit: 8 })
    } catch (_) {
      this.weakTags = []
    }
    try {
      const stages = await V2ApiService.learningStages()
      this.stageNames = stages.map((s) => String(s['stageName'] || '')).filter((n) => n.length > 0)
    } catch (_) {
      this.stageNames = []
    }
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text('学习统计').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

      Scroll() {
        Column() {
          Row() {
            Column() {
              Text(String(this.currentStreak)).fontSize(36).fontWeight(FontWeight.Bold).fontColor('#667eea')
              Text('当前连续天数').fontSize(12).fontColor('#909399')
            }.layoutWeight(1).alignItems(HorizontalAlign.Center)
            Divider().vertical(true).height(40).color('#E0E0E0')
            Column() {
              Text(String(this.longestStreak)).fontSize(36).fontWeight(FontWeight.Bold).fontColor('#E6A23C')
              Text('最长连续天数').fontSize(12).fontColor('#909399')
            }.layoutWeight(1).alignItems(HorizontalAlign.Center)
          }
          .width('100%').padding(20).backgroundColor(Color.White).borderRadius(12).margin({ left: 16, right: 16, top: 16 })

          Row() {
            Text('今日学习').fontSize(14).fontColor('#606266')
            Blank()
            Text(`${this.todayLearned} 张卡片`).fontSize(14).fontWeight(FontWeight.Medium).fontColor('#303133')
          }
          .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12).margin({ left: 16, right: 16, top: 12 })

          Row() {
            Text('掌握率').fontSize(14).fontColor('#606266')
            Blank()
            Text(`${(this.masteryRate * 100).toFixed(1)}%`).fontSize(14).fontWeight(FontWeight.Medium).fontColor('#67C23A')
          }
          .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12).margin({ left: 16, right: 16, top: 8 })

          if (this.stageNames.length > 0) {
            Text(`支持学段：${this.stageNames.join(' · ')}`)
              .fontSize(12).fontColor('#909399')
              .width('100%').padding({ left: 16, right: 16, top: 12 })
          }

          if (this.weakTags.length > 0) {
            Column({ space: 8 }) {
              Text('薄弱标签榜').fontSize(16).fontWeight(FontWeight.Bold).fontColor('#303133')
                .width('100%').margin({ left: 16, top: 16 })
              ForEach(this.weakTags, (tag: V3WeakTagVO) => {
                Row() {
                  Text(tag.tagName || '未命名标签').fontSize(14).fontColor('#303133')
                  Blank()
                  Text(`薄弱 ${tag.weakCards}/${tag.totalCards} · ${tag.masteryRatePercent.toFixed(0)}%`)
                    .fontSize(12).fontColor('#909399')
                }
                .width('100%').padding(12).backgroundColor(Color.White).borderRadius(10).margin({ left: 16, right: 16 })
              }, (tag: V3WeakTagVO) => String(tag.tagId))
            }
          }
        }
        .width('100%').padding({ bottom: 20 })
      }
      .layoutWeight(1).width('100%')
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
