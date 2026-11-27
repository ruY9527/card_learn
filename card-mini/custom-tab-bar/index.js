// custom-tab-bar/index.js
Component({
  data: {
    selected: 0,
    list: [
      { pagePath: '/pages/index/index', text: '首页', icon: '🏠' },
      { pagePath: '/pages/profile/profile', text: '我的', icon: '👤' }
    ]
  },

  methods: {
    switchTab(e) {
      // dataset 在部分基础库返回字符串，统一转数字后再比较/索引
      const index = Number(e.currentTarget.dataset.index)
      const url = this.data.list[index].pagePath

      wx.switchTab({ url })

      this.setData({
        selected: index
      })
    }
  }
})