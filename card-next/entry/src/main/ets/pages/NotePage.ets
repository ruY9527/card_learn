import { router } from '@kit.ArkUI'
import { Note } from '../models/Models'
import { NoteApiService } from '../services/ApiService'
import { appState } from '../common/AppState'

@Entry
@Component
struct NotePage {
  @State noteList: Note[] = []
  @State isLoading: boolean = false
  @State pageNum: number = 1

  aboutToAppear(): void {
    this.loadNotes()
  }

  async loadNotes(): Promise<void> {
    this.isLoading = true
    const userId = appState.userInfo ? appState.userInfo.userId : 0
    const result = await NoteApiService.getMyNotes(userId, undefined, undefined, this.pageNum)
    if (result) this.noteList = result.records
    this.isLoading = false
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text('学习笔记').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

      List({ space: 8 }) {
        ForEach(this.noteList, (note: Note) => {
          ListItem() {
            Column() {
              Text(note.cardFrontContent || '笔记').fontSize(14).fontWeight(FontWeight.Medium).fontColor('#303133')
                .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
              Text(note.content).fontSize(13).fontColor('#606266')
                .maxLines(3).textOverflow({ overflow: TextOverflow.Ellipsis }).margin({ top: 6 })
              Text(note.updateTime).fontSize(12).fontColor('#909399').margin({ top: 6 })
            }
            .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12)
          }
        })

        if (this.noteList.length === 0 && !this.isLoading) {
          ListItem() {
            Text('暂无笔记').fontSize(14).fontColor('#909399').width('100%').textAlign(TextAlign.Center).padding(40)
          }
        }
      }
      .width('100%').layoutWeight(1).padding({ left: 16, right: 16, top: 12 }).scrollBar(BarState.Off)
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
