// v5.4 卡组快捷工具：硬骨头瘦身 / 卡组合并 / 文本导入预演与一键入库
import { V2ApiService } from '../services/V2ApiService'
import { ThemeTokens } from '../common/ThemeTokens'

@Component
export struct DeckQuickToolsCard {
  @State expanded: boolean = false
  @State targetDeckId: string = ''
  @State sourceDeckId: string = ''
  @State importText: string = ''
  @State statusMessage: string = ''

  async handlePrune(): Promise<void> {
    const tid = Number(this.targetDeckId.trim())
    if (!tid) {
      this.statusMessage = '请输入有效的目标卡组 ID'
      return
    }
    try {
      await V2ApiService.pruneMasteredFromDeck(tid)
      this.statusMessage = `已移出卡组 #${tid} 内已掌握卡片`
    } catch (e) {
      this.statusMessage = (e as Error).message || '瘦身失败'
    }
  }

  async handleMerge(): Promise<void> {
    const tid = Number(this.targetDeckId.trim())
    const sid = Number(this.sourceDeckId.trim())
    if (!tid || !sid) {
      this.statusMessage = '请输入有效的目标/源卡组 ID'
      return
    }
    try {
      await V2ApiService.mergeDecks(tid, sid)
      this.statusMessage = `已将 #${sid} 合并至 #${tid}`
    } catch (e) {
      this.statusMessage = (e as Error).message || '合并失败'
    }
  }

  async handlePreview(): Promise<void> {
    if (!this.importText.trim()) {
      this.statusMessage = '请先粘贴待导入文本'
      return
    }
    try {
      await V2ApiService.previewDeckImport({ 'content': this.importText, 'format': 'AUTO' })
      this.statusMessage = '预演解析完成，格式有效'
    } catch (e) {
      this.statusMessage = (e as Error).message || '预演失败'
    }
  }

  async handleImport(): Promise<void> {
    const tid = Number(this.targetDeckId.trim())
    if (!tid || !this.importText.trim()) {
      this.statusMessage = '请填写目标卡组 ID 与导入文本'
      return
    }
    try {
      await V2ApiService.importDeckText(tid, {
        'content': this.importText,
        'format': 'AUTO',
        'skipDuplicates': true
      })
      this.statusMessage = `已一键入库至卡组 #${tid}`
    } catch (e) {
      this.statusMessage = (e as Error).message || '入库失败'
    }
  }

  build() {
    Column({ space: 10 }) {
      Row() {
        Text('卡组快捷工具').fontSize(15).fontWeight(FontWeight.Bold).fontColor(ThemeTokens.TEXT_PRIMARY)
        Blank()
        Text(this.expanded ? '收起' : '展开')
          .fontSize(13).fontColor(ThemeTokens.PRIMARY)
          .onClick(() => { this.expanded = !this.expanded })
      }.width('100%')

      if (this.expanded) {
        if (this.statusMessage.length > 0) {
          Text(this.statusMessage).fontSize(12).fontColor(ThemeTokens.PRIMARY)
        }
        Row({ space: 8 }) {
          TextInput({ placeholder: '目标卡组 ID', text: this.targetDeckId })
            .layoutWeight(1).backgroundColor(ThemeTokens.CANVAS_LIGHT)
            .onChange((v: string) => { this.targetDeckId = v })
          TextInput({ placeholder: '源卡组 ID（合并）', text: this.sourceDeckId })
            .layoutWeight(1).backgroundColor(ThemeTokens.CANVAS_LIGHT)
            .onChange((v: string) => { this.sourceDeckId = v })
        }.width('100%')

        Row({ space: 8 }) {
          Button('移出已掌握').layoutWeight(1).height(34)
            .fontColor(ThemeTokens.PRIMARY).backgroundColor(ThemeTokens.PRIMARY_SOFT)
            .onClick(() => this.handlePrune())
          Button('合并卡组').layoutWeight(1).height(34)
            .fontColor(ThemeTokens.PRIMARY).backgroundColor(ThemeTokens.PRIMARY_SOFT)
            .onClick(() => this.handleMerge())
        }.width('100%')

        TextArea({ placeholder: '粘贴 JSON / Markdown / Anki TSV 文本', text: this.importText })
          .height(80).width('100%').backgroundColor(ThemeTokens.CANVAS_LIGHT)
          .onChange((v: string) => { this.importText = v })

        Row({ space: 8 }) {
          Button('导入预演').layoutWeight(1).height(34)
            .fontColor(ThemeTokens.PRIMARY).backgroundColor(ThemeTokens.PRIMARY_SOFT)
            .onClick(() => this.handlePreview())
          Button('一键入库').layoutWeight(1).height(34)
            .backgroundColor(ThemeTokens.PRIMARY)
            .onClick(() => this.handleImport())
        }.width('100%')
      }
    }
    .width('100%').alignItems(HorizontalAlign.Start)
    .padding(14).backgroundColor(ThemeTokens.SURFACE_LIGHT).borderRadius(12)
  }
}
