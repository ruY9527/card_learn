const {
  sendEmailCode,
  emailRegister,
  emailLogin,
  sendResetCode,
  resetPassword
} = require('../../utils/request')

Page({
  data: {
    mode: 'login',
    email: '',
    password: '',
    code: '',
    nickname: '',
    submitting: false
  },

  switchMode(e) {
    this.setData({ mode: e.currentTarget.dataset.mode })
  },

  onInput(e) {
    const field = e.currentTarget.dataset.field
    this.setData({ [field]: e.detail.value })
  },

  handleSendCode() {
    if (!this.data.email) {
      wx.showToast({ title: '请输入邮箱', icon: 'none' })
      return
    }
    const req = this.data.mode === 'reset'
      ? sendResetCode(this.data.email.trim())
      : sendEmailCode(this.data.email.trim())
    req.then(() => {
      wx.showToast({ title: '验证码已发送', icon: 'success' })
    })
  },

  handleSubmit() {
    const { mode, email, password, code, nickname } = this.data
    if (!email || !password) {
      wx.showToast({ title: '请填写邮箱和密码', icon: 'none' })
      return
    }
    this.setData({ submitting: true })
    let promise
    if (mode === 'login') {
      promise = emailLogin({ username: email.trim(), password })
    } else if (mode === 'register') {
      promise = emailRegister({ email: email.trim(), password, code: code.trim(), nickname: nickname.trim() })
    } else {
      promise = resetPassword({ email: email.trim(), newPassword: password, code: code.trim() })
    }

    promise
      .then((res) => {
        if (mode === 'reset') {
          wx.showToast({ title: '密码已重置，请登录', icon: 'success' })
          this.setData({ mode: 'login', submitting: false })
          return
        }
        const data = res.data || {}
        if (data.token) {
          wx.setStorageSync('token', data.token)
        }
        if (data.userInfo || data.user) {
          wx.setStorageSync('userInfo', data.userInfo || data.user)
        }
        wx.showToast({ title: mode === 'login' ? '登录成功' : '注册成功', icon: 'success' })
        setTimeout(() => wx.navigateBack(), 600)
      })
      .finally(() => this.setData({ submitting: false }))
  }
})
