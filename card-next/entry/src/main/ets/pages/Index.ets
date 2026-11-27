import { router } from '@kit.ArkUI'
import { appState, STORAGE_KEY_IS_LOGGED_IN, STORAGE_KEY_SELECTED_MAJOR, STORAGE_KEY_MAJORS, STORAGE_KEY_NICKNAME, STORAGE_KEY_AVATAR_LETTER } from '../common/AppState'
import { Major, Subject, Card, ReviewPlanItem } from '../models/Models'
import { CardApiService, LearningApiService } from '../services/ApiService'

@Entry
@Component
struct Index {
  @State currentIndex: number = 0

  private tabTitles: string[] = ['首页', '复习', '统计', '我的']
  private tabIcons: Resource[] = [
    $r('sys.symbol.house'),
    $r('sys.symbol.book'),
    $r('sys.symbol.chart_bar'),
    $r('sys.symbol.person')
  ]
  private tabSelectedIcons: Resource[] = [
    $r('sys.symbol.house_fill'),
    $r('sys.symbol.book_fill'),
    $r('sys.symbol.chart_bar_fill'),
    $r('sys.symbol.person_fill')
  ]

  aboutToAppear(): void {
    // appState.init() 已由 EntryAbility.onCreate 在注入 context 后调用，此处不再重复触发，避免启动竞态
  }

  @Builder
  TabBarBuilder(index: number) {
    Column() {
      Image(this.currentIndex === index ? this.tabSelectedIcons[index] : this.tabIcons[index])
        .width(24)
        .height(24)
        .fillColor(this.currentIndex === index ? '#667eea' : '#909399')
      Text(this.tabTitles[index])
        .fontSize(10)
        .fontColor(this.currentIndex === index ? '#667eea' : '#909399')
        .margin({ top: 2 })
    }
    .width('100%')
    .height('100%')
    .justifyContent(FlexAlign.Center)
    .onClick(() => {
      this.currentIndex = index
    })
  }

  build() {
    Column() {
      Stack() {
        if (this.currentIndex === 0) {
          HomePageComponent()
        } else if (this.currentIndex === 1) {
          ReviewPageComponent()
        } else if (this.currentIndex === 2) {
          StatsPageComponent()
        } else if (this.currentIndex === 3) {
          ProfilePageComponent()
        }
      }
      .layoutWeight(1)
      .width('100%')

      Row() {
        ForEach(this.tabTitles, (_item: string, index: number) => {
          this.TabBarBuilder(index)
        })
      }
      .width('100%')
      .height(56)
      .backgroundColor(Color.White)
      .border({ width: { top: 0.5 }, color: '#E0E0E0' })
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#F5F7FA')
  }
}

// 首页内容组件
@Component
struct HomePageComponent {
  @StorageLink(STORAGE_KEY_MAJORS) majorList: Major[] = []
  @StorageLink(STORAGE_KEY_SELECTED_MAJOR) selectedMajorId: number = 0
  @State subjectList: Subject[] = []
  @State recommendCards: Card[] = []
  @State sprintDays: number = 0
  @State isLoading: boolean = false

  aboutToAppear(): void {
    this.loadData()
  }

  async loadData(): Promise<void> {
    this.isLoading = true
    this.majorList = appState.majors
    this.selectedMajorId = appState.selectedMajorId || (this.majorList.length > 0 ? this.majorList[0].majorId : 0)
    await appState.loadSprintConfig()
    this.sprintDays = appState.getDaysUntilExam()
    if (this.selectedMajorId) {
      this.subjectList = await CardApiService.getSubjects(this.selectedMajorId)
      this.recommendCards = await CardApiService.getRecommendCards(this.selectedMajorId)
    }
    this.isLoading = false
  }

  async onMajorChange(majorId: number): Promise<void> {
    this.selectedMajorId = majorId
    await appState.saveSelectedMajor(majorId)
    this.subjectList = await CardApiService.getSubjects(majorId)
    this.recommendCards = await CardApiService.getRecommendCards(majorId)
  }

  build() {
    Column() {
      if (this.sprintDays > 0) {
        Row() {
          Text(`距离考试还有 ${this.sprintDays} 天`)
            .fontSize(14)
            .fontColor(Color.White)
            .fontWeight(FontWeight.Medium)
        }
        .width('100%')
        .height(36)
        .backgroundColor('#667eea')
        .justifyContent(FlexAlign.Center)
      }

      Scroll() {
        Column() {
          Row() {
            Text('选择专业').fontSize(16).fontWeight(FontWeight.Bold).fontColor('#303133')
            Blank()
            Select(this.majorList.map((m: Major) => ({ value: m.majorName, icon: '' })))
              .selected(this.majorList.findIndex((m: Major) => m.majorId === this.selectedMajorId))
              .value(this.majorList.find((m: Major) => m.majorId === this.selectedMajorId)?.majorName || '请选择')
              .onSelect((index: number) => {
                if (this.majorList[index]) this.onMajorChange(this.majorList[index].majorId)
              })
          }
          .width('100%')
          .padding({ left: 16, right: 16, top: 16 })

          Text('学习科目').fontSize(16).fontWeight(FontWeight.Bold).fontColor('#303133')
            .width('100%').padding({ left: 16, top: 16 })

          Grid() {
            ForEach(this.subjectList, (subject: Subject) => {
              GridItem() {
                Column() {
                  Text(subject.subjectName).fontSize(14).fontWeight(FontWeight.Medium).fontColor('#303133')
                    .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
                  Text(`${subject.learnedCount}/${subject.cardCount}`).fontSize(12).fontColor('#909399').margin({ top: 4 })
                  Progress({ value: subject.masteryRate * 100, total: 100, type: ProgressType.Ring })
                    .width(40).height(40).margin({ top: 8 }).color('#667eea').backgroundColor('#E8E8E8')
                }
                .width('100%').padding(12).backgroundColor(Color.White).borderRadius(12).alignItems(HorizontalAlign.Center)
              }
              .onClick(() => {
                router.pushUrl({ url: 'pages/StudyPage', params: { subjectId: subject.subjectId, subjectName: subject.subjectName } })
              })
            })
          }
          .columnsTemplate('1fr 1fr 1fr 1fr').columnsGap(8).rowsGap(8)
          .width('100%').padding({ left: 16, right: 16, top: 8 })

          Text('推荐卡片').fontSize(16).fontWeight(FontWeight.Bold).fontColor('#303133')
            .width('100%').padding({ left: 16, top: 20 })

          ForEach(this.recommendCards, (card: Card) => {
            Row() {
              Column() {
                Text(card.frontContent).fontSize(14).fontColor('#303133').maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
                Text(card.subjectName).fontSize(12).fontColor('#909399').margin({ top: 4 })
              }
              .layoutWeight(1).alignItems(HorizontalAlign.Start)
              Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
            }
            .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12).margin({ left: 16, right: 16, top: 8 })
            .onClick(() => { router.pushUrl({ url: 'pages/CardDetailPage', params: { cardId: card.cardId } }) })
          })
        }
        .width('100%').padding({ bottom: 20 })
      }
      .layoutWeight(1).width('100%').scrollBar(BarState.Off)
    }
    .width('100%').height('100%')
  }
}

// 复习页内容组件
@Component
struct ReviewPageComponent {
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
      this.reviewCards = plan.plans
    }
    this.isLoading = false
  }

  build() {
    Column() {
      Text('复习计划').fontSize(20).fontWeight(FontWeight.Bold).fontColor('#303133')
        .width('100%').padding({ left: 16, top: 16, bottom: 8 })

      Row() {
        Column() {
          Text(String(this.todayCount)).fontSize(32).fontWeight(FontWeight.Bold).fontColor('#667eea')
          Text('今日待复习').fontSize(12).fontColor('#909399')
        }
        .layoutWeight(1).alignItems(HorizontalAlign.Center)
        Column() {
          Text(String(this.overdueCount)).fontSize(32).fontWeight(FontWeight.Bold).fontColor('#F56C6C')
          Text('已逾期').fontSize(12).fontColor('#909399')
        }
        .layoutWeight(1).alignItems(HorizontalAlign.Center)
      }
      .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12).margin({ left: 16, right: 16 })

      List({ space: 8 }) {
        ForEach(this.reviewCards, (card: ReviewPlanItem) => {
          ListItem() {
            Row() {
              Column() {
                Text(card.frontContent).fontSize(14).fontColor('#303133').maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
                Row() {
                  Text(card.subjectName).fontSize(12).fontColor('#909399')
                  Text(`复习${card.studyCount}次`).fontSize(12).fontColor('#909399').margin({ left: 12 })
                }.margin({ top: 4 })
              }
              .layoutWeight(1)
              Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
            }
            .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12)
          }
          .onClick(() => { router.pushUrl({ url: 'pages/CardDetailPage', params: { cardId: card.cardId, isReview: true } }) })
        })
      }
      .width('100%').layoutWeight(1).padding({ left: 16, right: 16, top: 16 }).scrollBar(BarState.Off)
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}

// 统计页内容组件
@Component
struct StatsPageComponent {
  @State currentStreak: number = 0
  @State longestStreak: number = 0
  @State todayLearned: number = 0
  @State masteryRate: number = 0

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
  }

  build() {
    Column() {
      Text('学习统计').fontSize(20).fontWeight(FontWeight.Bold).fontColor('#303133')
        .width('100%').padding({ left: 16, top: 16, bottom: 8 })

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
          .width('100%').padding(20).backgroundColor(Color.White).borderRadius(12).margin({ left: 16, right: 16 })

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
        }
        .width('100%').padding({ bottom: 20 })
      }
      .layoutWeight(1).width('100%')
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}

// 我的页面内容组件
@Component
struct ProfilePageComponent {
  @StorageLink(STORAGE_KEY_IS_LOGGED_IN) isLoggedIn: boolean = false
  @StorageLink(STORAGE_KEY_NICKNAME) nickname: string = ''
  @StorageLink(STORAGE_KEY_AVATAR_LETTER) avatarLetter: string = 'U'

  aboutToAppear(): void {
    this.isLoggedIn = appState.isLoggedIn
    this.nickname = appState.getNickname()
    this.avatarLetter = appState.getAvatarLetter()
  }

  build() {
    Column() {
      Column() {
        Circle({ width: 72, height: 72 })
          .fill('#667eea')
          .overlay(Text(this.avatarLetter).fontSize(28).fontColor(Color.White).fontWeight(FontWeight.Bold))
          .margin({ top: 20 })
        Text(this.isLoggedIn ? this.nickname : '点击登录')
          .fontSize(18).fontWeight(FontWeight.Medium).fontColor('#303133').margin({ top: 12 })
          .onClick(() => { if (!this.isLoggedIn) router.pushUrl({ url: 'pages/LoginPage' }) })
      }
      .width('100%').padding({ bottom: 20 }).backgroundColor(Color.White)

      List({ space: 1 }) {
        ListItem() {
          Row() {
            Text('激励中心').fontSize(15).fontColor('#303133')
            Blank()
            Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
          }.width('100%').height(52).padding({ left: 16, right: 16 }).backgroundColor(Color.White)
        }.onClick(() => { router.pushUrl({ url: 'pages/IncentivePage' }) })

        ListItem() {
          Row() {
            Text('学习笔记').fontSize(15).fontColor('#303133')
            Blank()
            Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
          }.width('100%').height(52).padding({ left: 16, right: 16 }).backgroundColor(Color.White)
        }.onClick(() => { router.pushUrl({ url: 'pages/NotePage' }) })

        ListItem() {
          Row() {
            Text('意见反馈').fontSize(15).fontColor('#303133')
            Blank()
            Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
          }.width('100%').height(52).padding({ left: 16, right: 16 }).backgroundColor(Color.White)
        }.onClick(() => { router.pushUrl({ url: 'pages/FeedbackPage' }) })

        if (this.isLoggedIn) {
          ListItem() {
            Text('退出登录').fontSize(15).fontColor('#F56C6C')
              .width('100%').textAlign(TextAlign.Center).height(52).backgroundColor(Color.White)
          }.onClick(() => {
            appState.logout()
            this.isLoggedIn = false
            this.nickname = ''
            this.avatarLetter = 'U'
          })
        }
      }
      .width('100%').layoutWeight(1).divider({ strokeWidth: 0.5, color: '#F0F0F0', startMargin: 16, endMargin: 16 })
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
