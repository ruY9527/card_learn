import { router } from '@kit.ArkUI'
import { appState, STORAGE_KEY_MAJORS, STORAGE_KEY_SELECTED_MAJOR } from '../common/AppState'
import { Major, Subject, Card } from '../models/Models'
import { CardApiService } from '../services/ApiService'

@Entry
@Component
struct HomePage {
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
            .fontSize(14).fontColor(Color.White).fontWeight(FontWeight.Medium)
        }
        .width('100%').height(36).backgroundColor('#667eea').justifyContent(FlexAlign.Center)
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
          .width('100%').padding({ left: 16, right: 16, top: 16 })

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

          Text('备考工具').fontSize(16).fontWeight(FontWeight.Bold).fontColor('#303133')
            .width('100%').padding({ left: 16, top: 20 })

          Column() {
            Row() {
              Column() {
                Text('备考路线图').fontSize(15).fontWeight(FontWeight.Medium).fontColor('#303133')
                Text('今日任务与周里程碑').fontSize(12).fontColor('#909399').margin({ top: 2 })
              }.layoutWeight(1).alignItems(HorizontalAlign.Start)
              Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
            }
            .width('100%').padding({ left: 16, right: 16, top: 12, bottom: 12 })
            .onClick(() => { router.pushUrl({ url: 'pages/RoadmapPage' }) })

            Row() {
              Column() {
                Text('真题模考').fontSize(15).fontWeight(FontWeight.Medium).fontColor('#303133')
                Text('限时答题与诊断报告').fontSize(12).fontColor('#909399').margin({ top: 2 })
              }.layoutWeight(1).alignItems(HorizontalAlign.Start)
              Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
            }
            .width('100%').padding({ left: 16, right: 16, top: 12, bottom: 12 })
            .onClick(() => { router.pushUrl({ url: 'pages/ExamPage' }) })

            Row() {
              Column() {
                Text('卡组广场').fontSize(15).fontWeight(FontWeight.Medium).fontColor('#303133')
                Text('共享卡组与研友自习室').fontSize(12).fontColor('#909399').margin({ top: 2 })
              }.layoutWeight(1).alignItems(HorizontalAlign.Start)
              Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
            }
            .width('100%').padding({ left: 16, right: 16, top: 12, bottom: 12 })
            .onClick(() => { router.pushUrl({ url: 'pages/PlazaPage' }) })
          }
          .width('100%').margin({ left: 16, right: 16, top: 8 })
          .backgroundColor(Color.White).borderRadius(12)

          Text('推荐卡片').fontSize(16).fontWeight(FontWeight.Bold).fontColor('#303133')
            .width('100%').padding({ left: 16, top: 20 })

          ForEach(this.recommendCards, (card: Card) => {
            Row() {
              Column() {
                Text(card.frontContent).fontSize(14).fontColor('#303133').maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
                Text(card.subjectName).fontSize(12).fontColor('#909399').margin({ top: 4 })
              }.layoutWeight(1).alignItems(HorizontalAlign.Start)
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
