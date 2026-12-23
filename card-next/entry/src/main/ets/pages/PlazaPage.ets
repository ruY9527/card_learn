// v2.7 卡组广场与研友自习室：公开卡组订阅/评分 + 自习室加入/打卡/周榜
import { router } from '@kit.ArkUI'
import {
  V2ApiService, V2PlazaDeckVO, V2StudyGroupVO, V2GroupRankingVO, V2RankItem
} from '../services/V2ApiService'
import { ThemeTokens } from '../common/ThemeTokens'

@Entry
@Component
struct PlazaPage {
  @State tabIndex: number = 0
  @State decks: V2PlazaDeckVO[] = []
  @State groups: V2StudyGroupVO[] = []
  @State ranking: V2GroupRankingVO | null = null
  @State message: string = ''

  aboutToAppear(): void {
    this.loadAll()
  }

  async loadAll(): Promise<void> {
    try {
      this.decks = await V2ApiService.plazaDecks()
      this.groups = await V2ApiService.groupList()
    } catch (e) {
      this.message = (e as Error).message || '加载失败'
    }
  }

  async toggleSubscribe(deckId: number): Promise<void> {
    try {
      await V2ApiService.plazaToggleSubscribe(deckId)
      this.decks = await V2ApiService.plazaDecks()
    } catch (e) {
      this.message = (e as Error).message || '订阅失败'
    }
  }

  async rateDeck(deckId: number): Promise<void> {
    try {
      await V2ApiService.plazaRateDeck(deckId, 5)
      this.message = '评分成功'
    } catch (e) {
      this.message = (e as Error).message || '评分失败'
    }
  }

  async joinGroup(groupId: number): Promise<void> {
    try {
      await V2ApiService.groupJoin({ 'groupId': groupId })
      this.groups = await V2ApiService.groupList()
      this.message = '已加入自习室'
    } catch (e) {
      this.message = (e as Error).message || '加入失败'
    }
  }

  async checkin(groupId: number): Promise<void> {
    try {
      await V2ApiService.groupCheckin(groupId, { 'studiedCards': 20, 'note': '已完成今日打卡' })
      this.message = '今日打卡成功'
    } catch (e) {
      this.message = (e as Error).message || '打卡失败'
    }
  }

  async loadRanking(groupId: number): Promise<void> {
    try {
      this.ranking = await V2ApiService.groupRanking(groupId)
    } catch (e) {
      this.message = (e as Error).message || '加载周榜失败'
    }
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor(ThemeTokens.TEXT_PRIMARY)
          .onClick(() => router.back())
        Text('卡组广场与自习室').fontSize(18).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
          .margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(ThemeTokens.SURFACE_LIGHT)

      Tabs({ barPosition: BarPosition.Start, index: this.tabIndex }) {
        TabContent() {
          Scroll() {
            Column({ space: 12 }) {
              ForEach(this.decks, (deck: V2PlazaDeckVO) => {
                Column({ space: 8 }) {
                  Text(deck.deckName).fontSize(15).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
                  Text(deck.description || '').fontSize(12).fontColor(ThemeTokens.TEXT_SECONDARY).maxLines(2)
                  Text(`订阅 ${deck.subscriberCount} · 评分 ${deck.ratingAvg} · 克隆 ${deck.cloneCount}`)
                    .fontSize(11).fontColor(ThemeTokens.TEXT_SECONDARY)
                  Row({ space: 8 }) {
                    Button(deck.subscribed ? '已订阅' : '订阅卡组').layoutWeight(1).height(34)
                      .backgroundColor(deck.subscribed ? ThemeTokens.SUCCESS : ThemeTokens.PRIMARY)
                      .onClick(() => this.toggleSubscribe(deck.deckId))
                    Button('评分 5').width(76).height(34).backgroundColor(ThemeTokens.PRIMARY_SOFT)
                      .fontColor(ThemeTokens.PRIMARY)
                      .onClick(() => this.rateDeck(deck.deckId))
                  }
                  .width('100%')
                }
                .width('100%').alignItems(HorizontalAlign.Start)
                .padding(16).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(12)
              }, (deck: V2PlazaDeckVO) => `${deck.deckId}`)
            }
            .width('100%').padding(16)
          }
          .layoutWeight(1).width('100%').scrollBar(BarState.Off)
        }
        .tabBar('共享卡组广场')

        TabContent() {
          Scroll() {
            Column({ space: 12 }) {
              ForEach(this.groups, (group: V2StudyGroupVO) => {
                Column({ space: 8 }) {
                  Row() {
                    Text(group.groupName).fontSize(15).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
                    Blank()
                    Text(`${group.memberCount}/${group.maxMembers} 人`).fontSize(11).fontColor(ThemeTokens.TEXT_SECONDARY)
                  }
                  .width('100%')
                  Text(group.description || '').fontSize(12).fontColor(ThemeTokens.TEXT_SECONDARY).maxLines(2)
                  Text(`邀请码 ${group.inviteCode} · 每日目标 ${group.dailyTargetCards} 张`)
                    .fontSize(11).fontColor(ThemeTokens.TEXT_SECONDARY)
                  Row({ space: 8 }) {
                    if (group.joined) {
                      Button('今日打卡').layoutWeight(1).height(34).backgroundColor(ThemeTokens.SUCCESS)
                        .onClick(() => this.checkin(group.groupId))
                      Button('周榜').width(68).height(34).backgroundColor(ThemeTokens.PRIMARY_SOFT)
                        .fontColor(ThemeTokens.PRIMARY)
                        .onClick(() => this.loadRanking(group.groupId))
                    } else {
                      Button('加入小组').width('100%').height(34).backgroundColor(ThemeTokens.PRIMARY)
                        .onClick(() => this.joinGroup(group.groupId))
                    }
                  }
                  .width('100%')
                  if (this.ranking && this.ranking.groupId === group.groupId) {
                    Column({ space: 4 }) {
                      Text(`近 7 天打卡榜 · 今日已打卡 ${this.ranking.todayCheckinCount} 人`)
                        .fontSize(11).fontWeight(FontWeight.Medium).fontColor(ThemeTokens.TEXT_PRIMARY)
                      ForEach(this.ranking.rankings.slice(0, 5), (item: V2RankItem) => {
                        Row() {
                          Text(`#${item.rank} 用户 ${item.userId}`).fontSize(11).fontColor(ThemeTokens.TEXT_SECONDARY)
                          Blank()
                          Text(`打卡 ${item.checkinDays} 天 · ${item.totalCards} 张`)
                            .fontSize(11).fontColor(ThemeTokens.TEXT_SECONDARY)
                        }
                        .width('100%')
                      }, (item: V2RankItem) => `${item.rank}`)
                    }
                    .width('100%').alignItems(HorizontalAlign.Start)
                  }
                }
                .width('100%').alignItems(HorizontalAlign.Start)
                .padding(16).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(12)
              }, (group: V2StudyGroupVO) => `${group.groupId}`)
            }
            .width('100%').padding(16)
          }
          .layoutWeight(1).width('100%').scrollBar(BarState.Off)
        }
        .tabBar('研友自习室')
      }
      .layoutWeight(1).width('100%')

      if (this.message.length > 0) {
        Text(this.message).fontSize(12).fontColor(ThemeTokens.PRIMARY)
          .width('100%').padding({ left: 16, right: 16, bottom: 8 })
          .backgroundColor(ThemeTokens.PRIMARY_SOFT)
      }
    }
    .width('100%').height('100%').backgroundColor(ThemeTokens.CANVAS_LIGHT)
  }
}
