import { router } from '@kit.ArkUI'
import { Achievement, UserLevel, ExpLog } from '../models/Models'
import { AchievementApiService, LevelApiService } from '../services/ApiService'
import { appState } from '../common/AppState'

@Entry
@Component
struct IncentivePage {
  @State achievements: Achievement[] = []
  @State userLevel: UserLevel | null = null
  @State expLogs: ExpLog[] = []
  @State isLoading: boolean = false
  @State tabIndex: number = 0

  aboutToAppear(): void {
    this.loadData()
  }

  async loadData(): Promise<void> {
    this.isLoading = true
    const userId = appState.userInfo ? appState.userInfo.userId : 0
    this.achievements = await AchievementApiService.getAchievements(userId)
    this.userLevel = await LevelApiService.getUserLevel(userId)
    const expLogPage = await LevelApiService.getExpLog(userId)
    this.expLogs = expLogPage.records
    this.isLoading = false
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text('激励中心').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

      if (this.userLevel) {
        Column() {
          Row() {
            Text(`Lv.${this.userLevel!.level}`).fontSize(20).fontWeight(FontWeight.Bold).fontColor('#667eea')
            Text(this.userLevel!.levelName).fontSize(16).fontColor('#303133').margin({ left: 8 })
          }
          Progress({ value: this.userLevel!.progressPercent, total: 100, type: ProgressType.Linear })
            .width('100%').height(8).margin({ top: 8 }).color('#667eea').backgroundColor('#E8E8E8')
          Text(`${this.userLevel!.currentExp}/${this.userLevel!.nextLevelExp} EXP`)
            .fontSize(12).fontColor('#909399').margin({ top: 4 })
        }
        .width('100%').padding(16).backgroundColor(Color.White).margin({ top: 12 })
      }

      Row() {
        Button('成就').fontSize(14)
          .fontColor(this.tabIndex === 0 ? Color.White : '#606266')
          .backgroundColor(this.tabIndex === 0 ? '#667eea' : '#F0F0F0')
          .borderRadius(16).height(32)
          .onClick(() => { this.tabIndex = 0 })
        Button('等级').fontSize(14)
          .fontColor(this.tabIndex === 1 ? Color.White : '#606266')
          .backgroundColor(this.tabIndex === 1 ? '#667eea' : '#F0F0F0')
          .borderRadius(16).height(32).margin({ left: 8 })
          .onClick(() => { this.tabIndex = 1 })
      }
      .padding({ left: 16, right: 16, top: 12, bottom: 12 })

      if (this.tabIndex === 0) {
        // 成就 Tab：显示成就列表
        List({ space: 8 }) {
          ForEach(this.achievements, (achievement: Achievement) => {
            ListItem() {
              Row() {
                Circle({ width: 48, height: 48 })
                  .fill(achievement.unlocked ? '#FFD700' : '#E0E0E0')
                  .overlay(Text(achievement.unlocked ? '✓' : '?').fontSize(20).fontColor(Color.White))
                Column() {
                  Text(achievement.name).fontSize(14).fontWeight(FontWeight.Medium).fontColor('#303133')
                  Text(achievement.description).fontSize(12).fontColor('#909399').margin({ top: 2 })
                    .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
                  Progress({ value: achievement.unlocked ? achievement.conditionValue : 0, total: achievement.conditionValue || 100, type: ProgressType.Linear })
                    .width('100%').height(4).margin({ top: 6 })
                    .color(achievement.unlocked ? '#67C23A' : '#667eea').backgroundColor('#E8E8E8')
                }
                .layoutWeight(1).margin({ left: 12 })
              }
              .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12)
            }
          })

          if (this.achievements.length === 0 && !this.isLoading) {
            ListItem() {
              Text('暂无成就').fontSize(14).fontColor('#909399').width('100%').textAlign(TextAlign.Center).padding(40)
            }
          }
        }
        .width('100%').layoutWeight(1).padding({ left: 16, right: 16 }).scrollBar(BarState.Off)
      } else {
        // 等级 Tab：显示经验日志列表
        List({ space: 8 }) {
          ForEach(this.expLogs, (log: ExpLog) => {
            ListItem() {
              Row() {
                Column() {
                  Text(log.description).fontSize(14).fontColor('#303133')
                  Text(log.source).fontSize(12).fontColor('#909399').margin({ top: 4 })
                }.layoutWeight(1)
                Text(`+${log.amount}`).fontSize(15).fontWeight(FontWeight.Bold).fontColor('#67C23A')
              }
              .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12)
            }
          })

          if (this.expLogs.length === 0 && !this.isLoading) {
            ListItem() {
              Text('暂无经验记录').fontSize(14).fontColor('#909399').width('100%').textAlign(TextAlign.Center).padding(40)
            }
          }
        }
        .width('100%').layoutWeight(1).padding({ left: 16, right: 16 }).scrollBar(BarState.Off)
      }
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
