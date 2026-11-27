import { router } from '@kit.ArkUI'
import { appState } from '../common/AppState'
import { AuthApiService } from '../services/ApiService'

@Entry
@Component
struct LoginPage {
  @State isLogin: boolean = true
  @State username: string = ''
  @State password: string = ''
  @State email: string = ''
  @State captchaCode: string = ''
  @State captchaKey: string = ''
  @State captchaImage: string = ''
  @State nickname: string = ''
  @State emailCode: string = ''
  @State emailCodeKey: string = ''
  @State isLoading: boolean = false
  @State errorMessage: string = ''
  @State countdown: number = 0
  private countdownTimer: number = 0

  aboutToAppear(): void {
    this.refreshCaptcha()
  }

  // 页面销毁时清理倒计时定时器，避免内存泄漏与野指针回调
  aboutToDisappear(): void {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer)
      this.countdownTimer = 0
    }
  }

  async refreshCaptcha(): Promise<void> {
    const captcha = await AuthApiService.generateCaptcha()
    if (captcha) {
      this.captchaKey = captcha.key
      this.captchaImage = captcha.image
    }
  }

  async onLogin(): Promise<void> {
    if (!this.username || !this.password || !this.captchaCode) {
      this.errorMessage = '请填写完整信息'
      return
    }
    this.isLoading = true
    this.errorMessage = ''
    const success = await appState.login(this.username, this.password, this.captchaKey, this.captchaCode)
    this.isLoading = false
    if (success) {
      router.back()
    } else {
      this.errorMessage = appState.errorMessage || '登录失败'
      this.refreshCaptcha()
    }
  }

  async onRegister(): Promise<void> {
    if (!this.email || !this.emailCode || !this.password) {
      this.errorMessage = '请填写完整信息'
      return
    }
    this.isLoading = true
    this.errorMessage = ''
    // 后端 EmailRegisterDTO{email,code,codeKey,password}：code 为邮箱验证码，codeKey 为发送验证码时返回的 key
    const result = await AuthApiService.emailRegister(this.email, this.emailCode, this.emailCodeKey, this.password)
    this.isLoading = false
    if (result) {
      router.back()
    } else {
      this.errorMessage = '注册失败'
    }
  }

  async sendEmailCode(): Promise<void> {
    if (!this.email) {
      this.errorMessage = '请输入邮箱'
      return
    }
    const res = await AuthApiService.sendEmailCode(this.email, 'register')
    if (res?.codeKey) {
      this.emailCodeKey = res.codeKey
    }
    this.countdown = 60
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer)
    }
    this.countdownTimer = setInterval(() => {
      this.countdown--
      if (this.countdown <= 0) {
        clearInterval(this.countdownTimer)
        this.countdownTimer = 0
      }
    }, 1000)
  }

  build() {
    Column() {
      Row() {
        Image($r('sys.symbol.chevron_left')).width(24).height(24).fillColor('#303133')
          .onClick(() => router.back())
        Text(this.isLogin ? '登录' : '注册').fontSize(18).fontWeight(FontWeight.Bold).fontColor('#303133').margin({ left: 8 })
      }
      .width('100%').height(48).padding({ left: 16 }).backgroundColor(Color.White)

      Column({ space: 12 }) {
        if (this.isLogin) {
          TextInput({ placeholder: '用户名', text: this.username })
            .width('100%').height(44).backgroundColor(Color.White).borderRadius(8).padding({ left: 16, right: 16 })
            .onChange((value: string) => { this.username = value })

          TextInput({ placeholder: '密码', text: this.password })
            .width('100%').height(44).type(InputType.Password).backgroundColor(Color.White).borderRadius(8).padding({ left: 16, right: 16 })
            .onChange((value: string) => { this.password = value })

          Row() {
            TextInput({ placeholder: '验证码', text: this.captchaCode })
              .layoutWeight(1).height(44).backgroundColor(Color.White).borderRadius(8).padding({ left: 16, right: 16 })
              .onChange((value: string) => { this.captchaCode = value })
            if (this.captchaImage) {
              Image(this.captchaImage).width(100).height(44).borderRadius(8).margin({ left: 8 })
                .onClick(() => this.refreshCaptcha())
            }
          }.width('100%')

          Button(this.isLoading ? '登录中...' : '登录')
            .width('100%').height(44).fontSize(16).fontColor(Color.White).backgroundColor('#667eea').borderRadius(8)
            .enabled(!this.isLoading).onClick(() => this.onLogin())

          Row() {
            Text('没有账号？').fontSize(13).fontColor('#909399')
            Text('去注册').fontSize(13).fontColor('#667eea').margin({ left: 4 })
              .onClick(() => { this.isLogin = false; this.errorMessage = '' })
          }
        } else {
          TextInput({ placeholder: '昵称', text: this.nickname })
            .width('100%').height(44).backgroundColor(Color.White).borderRadius(8).padding({ left: 16, right: 16 })
            .onChange((value: string) => { this.nickname = value })

          TextInput({ placeholder: '邮箱', text: this.email })
            .width('100%').height(44).backgroundColor(Color.White).borderRadius(8).padding({ left: 16, right: 16 })
            .onChange((value: string) => { this.email = value })

          Row() {
            TextInput({ placeholder: '邮箱验证码', text: this.emailCode })
              .layoutWeight(1).height(44).backgroundColor(Color.White).borderRadius(8).padding({ left: 16, right: 16 })
              .onChange((value: string) => { this.emailCode = value })
            Button(this.countdown > 0 ? `${this.countdown}s` : '发送验证码')
              .width(100).height(44).fontSize(12).fontColor(Color.White)
              .backgroundColor(this.countdown > 0 ? '#C0C4CC' : '#667eea').borderRadius(8).margin({ left: 8 })
              .enabled(this.countdown <= 0).onClick(() => this.sendEmailCode())
          }.width('100%')

          TextInput({ placeholder: '密码', text: this.password })
            .width('100%').height(44).type(InputType.Password).backgroundColor(Color.White).borderRadius(8).padding({ left: 16, right: 16 })
            .onChange((value: string) => { this.password = value })

          Button(this.isLoading ? '注册中...' : '注册')
            .width('100%').height(44).fontSize(16).fontColor(Color.White).backgroundColor('#667eea').borderRadius(8)
            .enabled(!this.isLoading).onClick(() => this.onRegister())

          Row() {
            Text('已有账号？').fontSize(13).fontColor('#909399')
            Text('去登录').fontSize(13).fontColor('#667eea').margin({ left: 4 })
              .onClick(() => { this.isLogin = true; this.errorMessage = '' })
          }
        }

        if (this.errorMessage) {
          Text(this.errorMessage).fontSize(13).fontColor('#F56C6C').width('100%').textAlign(TextAlign.Center)
        }
      }
      .padding(16).layoutWeight(1)
    }
    .width('100%').height('100%').backgroundColor('#F5F7FA')
  }
}
