import { router } from '@kit.ArkUI'
import { FeedbackApiService } from '../services/ApiService'
import { FeedbackType } from '../models/Models'

@Entry
@Component
struct FeedbackPage {
  // 后端 BizFeedback.type 枚举：SUGGESTION/ERROR/FUNCTION/OTHER
  @State feedbackType: FeedbackType = FeedbackType.ERROR
  @State title: string = ''
  @State content: string = ''
  @State isSubmitting: boolean = false

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text('意见反馈').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

      Column({ space: 12 }) {
        Row() {
          Text('反馈类型').fontSize(14).fontColor('#606266')
          Blank()
          Select([
            { value: 'Bug反馈', icon: '' },
            { value: '功能建议', icon: '' },
            { value: '内容纠错', icon: '' },
            { value: '其他', icon: '' }
          ])
            .selected(0)
            .onSelect((index: number) => {
              // 选项顺序：Bug反馈/功能建议/内容纠错/其他 → FUNCTION/SUGGESTION/ERROR/OTHER
              const types: FeedbackType[] = [FeedbackType.FUNCTION, FeedbackType.SUGGESTION, FeedbackType.ERROR, FeedbackType.OTHER]
              this.feedbackType = types[index]
            })
        }
        .width('100%').padding(16).backgroundColor(Color.White).borderRadius(12)

        TextInput({ placeholder: '请输入标题', text: this.title })
          .width('100%').height(44).backgroundColor(Color.White).borderRadius(12).padding({ left: 16, right: 16 })
          .onChange((value: string) => { this.title = value })

        TextArea({ placeholder: '请详细描述您的反馈...', text: this.content })
          .width('100%').height(200).backgroundColor(Color.White).borderRadius(12).padding(16)
          .onChange((value: string) => { this.content = value })

        Button(this.isSubmitting ? '提交中...' : '提交反馈')
          .width('100%').height(44).fontSize(16).fontWeight(FontWeight.Medium).fontColor(Color.White)
          .backgroundColor('#667eea').borderRadius(12)
          .enabled(!this.isSubmitting && this.title.length > 0 && this.content.length > 0)
          .onClick(async () => {
            this.isSubmitting = true
            // 后端 BizFeedback 无 title 字段，将标题并入 content；type 传后端枚举
            const fullContent = `${this.title}\n${this.content}`
            const success = await FeedbackApiService.submitFeedback(this.feedbackType, fullContent)
            this.isSubmitting = false
            if (success) router.back()
          })
      }
      .padding(16).layoutWeight(1)
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
