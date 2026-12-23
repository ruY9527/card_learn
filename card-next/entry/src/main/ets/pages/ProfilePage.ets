import { router } from '@kit.ArkUI'
import { appState } from '../common/AppState'

@Entry
@Component
struct ProfilePage {
  @State isLoggedIn: boolean = false
  @State nickname: string = ''
  @State avatarLetter: string = 'U'

  aboutToAppear(): void {
    this.isLoggedIn = appState.isLoggedIn
    if (appState.userInfo) {
      this.nickname = appState.userInfo.nickname || appState.userInfo.username
      this.avatarLetter = appState.getAvatarLetter()
    }
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text('我的').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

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
            Text('备考路线图').fontSize(15).fontColor('#303133')
            Blank()
            Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
          }.width('100%').height(52).padding({ left: 16, right: 16 }).backgroundColor(Color.White)
        }.onClick(() => { router.pushUrl({ url: 'pages/RoadmapPage' }) })

        ListItem() {
          Row() {
            Text('真题模考').fontSize(15).fontColor('#303133')
            Blank()
            Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
          }.width('100%').height(52).padding({ left: 16, right: 16 }).backgroundColor(Color.White)
        }.onClick(() => { router.pushUrl({ url: 'pages/ExamPage' }) })

        ListItem() {
          Row() {
            Text('卡组广场').fontSize(15).fontColor('#303133')
            Blank()
            Image($r('sys.symbol.chevron_right')).width(16).height(16).fillColor('#C0C4CC')
          }.width('100%').height(52).padding({ left: 16, right: 16 }).backgroundColor(Color.White)
        }.onClick(() => { router.pushUrl({ url: 'pages/PlazaPage' }) })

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
