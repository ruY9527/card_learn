import { router } from '@kit.ArkUI'
import { Card } from '../models/Models'
import { CardApiService } from '../services/ApiService'

@Entry
@Component
struct StudyPage {
  @State subjectId: number = 0
  @State subjectName: string = ''
  @State cardList: Card[] = []
  @State isLoading: boolean = false
  @State filterStatus: number = -1
  @State pageNum: number = 1
  @State hasMore: boolean = true

  aboutToAppear(): void {
    const params = router.getParams() as Record<string, number | string>
    if (params) {
      this.subjectId = params.subjectId as number || 0
      this.subjectName = params.subjectName as string || ''
    }
    this.loadCards()
  }

  async loadCards(): Promise<void> {
    this.isLoading = true
    const status = this.filterStatus >= 0 ? this.filterStatus : undefined
    const result = await CardApiService.getCards(this.subjectId, undefined, undefined, status, this.pageNum, 10)
    if (result) {
      if (this.pageNum === 1) {
        this.cardList = result.records
      } else {
        this.cardList = [...this.cardList, ...result.records]
      }
      this.hasMore = this.cardList.length < result.total
    }
    this.isLoading = false
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text(this.subjectName).fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

      Row() {
        Button('全部').fontSize(13)
          .fontColor(this.filterStatus === -1 ? Color.White : '#606266')
          .backgroundColor(this.filterStatus === -1 ? '#667eea' : '#F0F0F0')
          .borderRadius(16).height(32)
          .onClick(() => { this.filterStatus = -1; this.pageNum = 1; this.loadCards() })
        Button('未学习').fontSize(13)
          .fontColor(this.filterStatus === 0 ? Color.White : '#606266')
          .backgroundColor(this.filterStatus === 0 ? '#667eea' : '#F0F0F0')
          .borderRadius(16).height(32).margin({ left: 8 })
          .onClick(() => { this.filterStatus = 0; this.pageNum = 1; this.loadCards() })
        Button('已学习').fontSize(13)
          .fontColor(this.filterStatus === 1 ? Color.White : '#606266')
          .backgroundColor(this.filterStatus === 1 ? '#667eea' : '#F0F0F0')
          .borderRadius(16).height(32).margin({ left: 8 })
          .onClick(() => { this.filterStatus = 1; this.pageNum = 1; this.loadCards() })
      }
      .width('100%').padding({ left: 16, right: 16, top: 12, bottom: 12 })

      List({ space: 8 }) {
        ForEach(this.cardList, (card: Card) => {
          ListItem() {
            Row() {
              Column() {
                Text(card.frontContent).fontSize(14).fontColor('#303133').maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
                Row() {
                  Text(card.subjectName).fontSize(12).fontColor('#909399')
                  if (card.status === 1) {
                    Text('已学习').fontSize(10).fontColor('#67C23A').backgroundColor('#F0F9EB')
                      .borderRadius(4).padding({ left: 4, right: 4, top: 2, bottom: 2 }).margin({ left: 8 })
                  }
                }.margin({ top: 4 })
              }
              .layoutWeight(1)
              Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
            }
            .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12)
          }
          .onClick(() => { router.pushUrl({ url: 'pages/CardDetailPage', params: { cardId: card.cardId } }) })
        })

        if (this.hasMore) {
          ListItem() {
            Text('加载更多...').fontSize(13).fontColor('#909399').width('100%').textAlign(TextAlign.Center).padding(12)
              .onClick(() => { this.pageNum++; this.loadCards() })
          }
        }
      }
      .width('100%').layoutWeight(1).padding({ left: 16, right: 16 }).scrollBar(BarState.Off)
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
