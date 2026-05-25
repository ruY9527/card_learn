import { router } from '@kit.ArkUI'
import { FeedbackApiService } from '../services/ApiService'

@Entry
@Component
struct FeedbackPage {
  @State feedbackType: string = 'bug'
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
              const types = ['bug', 'feature', 'content', 'other']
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
            const success = await FeedbackApiService.submitFeedback(this.feedbackType, this.title, this.content)
            this.isSubmitting = false
            if (success) router.back()
          })
      }
      .padding(16).layoutWeight(1)
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
