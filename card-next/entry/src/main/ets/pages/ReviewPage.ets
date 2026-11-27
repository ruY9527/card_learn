import { router } from '@kit.ArkUI'
import { ReviewPlanItem } from '../models/Models'
import { LearningApiService } from '../services/ApiService'
import { appState } from '../common/AppState'

@Entry
@Component
struct ReviewPage {
  @State todayCount: number = 0
  @State overdueCount: number = 0
  @State reviewCards: ReviewPlanItem[] = []
  @State isLoading: boolean = false

  aboutToAppear(): void {
    this.loadReviewPlan()
  }

  async loadReviewPlan(): Promise<void> {
    this.isLoading = true
    const userId = appState.userInfo ? appState.userInfo.userId : 0
    const plan = await LearningApiService.getReviewPlan(userId)
    if (plan) {
      this.todayCount = plan.todayCount
      this.overdueCount = plan.overdueCount
      this.reviewCards = plan.plans || []
    }
    this.isLoading = false
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text('复习计划').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

      Row() {
        Column() {
          Text(String(this.todayCount)).fontSize(32).fontWeight(FontWeight.Bold).fontColor('#667eea')
          Text('今日待复习').fontSize(12).fontColor('#909399')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
        Column() {
          Text(String(this.overdueCount)).fontSize(32).fontWeight(FontWeight.Bold).fontColor('#F56C6C')
          Text('已逾期').fontSize(12).fontColor('#909399')
        }.layoutWeight(1).alignItems(HorizontalAlign.Center)
      }
      .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12).margin({ left: 16, right: 16, top: 16 })

      List({ space: 8 }) {
        ForEach(this.reviewCards, (item: ReviewPlanItem) => {
          ListItem() {
            Row() {
              Column() {
                Text(item.frontContent).fontSize(14).fontColor('#303133').maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
                Row() {
                  Text(item.subjectName).fontSize(12).fontColor('#909399')
                  Text(`复习${item.studyCount}次`).fontSize(12).fontColor('#909399').margin({ left: 12 })
                }.margin({ top: 4 })
              }.layoutWeight(1)
              Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
            }
            .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12)
          }
          .onClick(() => { router.pushUrl({ url: 'pages/CardDetailPage', params: { cardId: item.cardId, isReview: true } }) })
        })
      }
      .width('100%').layoutWeight(1).padding({ left: 16, right: 16, top: 16 }).scrollBar(BarState.Off)
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
