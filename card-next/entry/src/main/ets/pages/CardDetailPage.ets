import { router } from '@kit.ArkUI'
import { Card, SM2ReviewRequest } from '../models/Models'
import { CardApiService, LearningApiService } from '../services/ApiService'
import { appState } from '../common/AppState'

@Entry
@Component
struct CardDetailPage {
  @State cardId: number = 0
  @State card: Card | null = null
  @State isReview: boolean = false
  @State isFlipped: boolean = false
  @State isLoading: boolean = false

  aboutToAppear(): void {
    const params = router.getParams() as Record<string, number | boolean | string>
    if (params) {
      this.cardId = params.cardId as number || 0
      this.isReview = params.isReview as boolean || false
    }
    this.loadCard()
  }

  async loadCard(): Promise<void> {
    this.isLoading = true
    this.card = await CardApiService.getCardDetail(this.cardId)
    this.isLoading = false
  }

  async onRate(quality: number): Promise<void> {
    if (!this.card) return
    const userId = appState.userInfo ? appState.userInfo.userId : 0
    if (this.isReview) {
      // 后端 POST /learning/review 收完整 SM2ReviewDTO（全字段 @NotNull）
      // 先取当前进度以填 easeFactor/repetitions/interval，再构造请求
      const progress = await LearningApiService.getSM2Progress(this.cardId, userId)
      const payload = new SM2ReviewRequest()
      payload.cardId = this.cardId
      payload.userId = userId
      payload.quality = quality
      if (progress) {
        payload.easeFactor = progress.easeFactor
        payload.repetitions = progress.repetitions
        payload.interval = progress.interval
      }
      payload.nextReviewTime = new Date().toISOString()
      await LearningApiService.submitReview(payload)
    } else {
      const status = quality >= 4 ? 1 : 0
      await CardApiService.updateProgress(this.cardId, status, userId)
    }
    router.back()
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text(this.isReview ? '复习卡片' : '卡片详情').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

      if (this.isLoading) {
        Column() {
          LoadingProgress().width(48).height(48).color('#667eea')
        }
        .width('100%').layoutWeight(1).justifyContent(FlexAlign.Center)
      } else if (this.card) {
        Column() {
          Stack() {
            Column() {
              Text('问题').fontSize(12).fontColor('#909399').margin({ bottom: 8 })
              Text(this.card!.frontContent).fontSize(18).fontColor('#303133').textAlign(TextAlign.Center).padding(20)
            }
            .width('90%').height(300).backgroundColor(Color.White).borderRadius(16)
            .justifyContent(FlexAlign.Center)
            .shadow({ radius: 8, color: '#1A000000', offsetY: 4 })
            .visibility(this.isFlipped ? Visibility.Hidden : Visibility.Visible)
            .rotate({ x: 0, y: 1, z: 0, angle: this.isFlipped ? 90 : 0 })
            .animation({ duration: 300, curve: Curve.EaseInOut })

            Column() {
              Text('答案').fontSize(12).fontColor('#909399').margin({ bottom: 8 })
              Scroll() {
                Text(this.card!.backContent).fontSize(16).fontColor('#303133').padding(20)
              }
              .layoutWeight(1)
            }
            .width('90%').height(300).backgroundColor(Color.White).borderRadius(16)
            .justifyContent(FlexAlign.Center)
            .shadow({ radius: 8, color: '#1A000000', offsetY: 4 })
            .visibility(this.isFlipped ? Visibility.Visible : Visibility.Hidden)
            .rotate({ x: 0, y: 1, z: 0, angle: this.isFlipped ? 0 : -90 })
            .animation({ duration: 300, curve: Curve.EaseInOut })
          }
          .width('100%').height(320).align(Alignment.Center)
          .onClick(() => { this.isFlipped = !this.isFlipped })

          Text(this.isFlipped ? '点击翻回正面' : '点击查看答案')
            .fontSize(13).fontColor('#909399').margin({ top: 12 })

          if (this.isFlipped) {
            Row() {
              Button('不熟').fontSize(14).fontColor(Color.White).backgroundColor('#F56C6C')
                .borderRadius(8).layoutWeight(1).height(44).margin({ right: 6 })
                .onClick(() => this.onRate(1))
              Button('模糊').fontSize(14).fontColor(Color.White).backgroundColor('#E6A23C')
                .borderRadius(8).layoutWeight(1).height(44).margin({ left: 6, right: 6 })
                .onClick(() => this.onRate(3))
              Button('掌握').fontSize(14).fontColor(Color.White).backgroundColor('#67C23A')
                .borderRadius(8).layoutWeight(1).height(44).margin({ left: 6 })
                .onClick(() => this.onRate(5))
            }
            .width('90%').margin({ top: 20 })
          }

          Column() {
            Row() {
              Text('科目').fontSize(13).fontColor('#909399')
              Blank()
              Text(this.card!.subjectName).fontSize(13).fontColor('#303133')
            }.width('100%')
            Row() {
              Text('难度').fontSize(13).fontColor('#909399')
              Blank()
              Text(`${this.card!.difficultyLevel} / 5`).fontSize(13).fontColor('#303133')
            }.width('100%').margin({ top: 8 })
          }
          .width('90%').padding(16).backgroundColor(Color.White).borderRadius(12).margin({ top: 20 })
        }
        .width('100%').layoutWeight(1).alignItems(HorizontalAlign.Center)
      }
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
