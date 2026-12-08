const { request, deviceId } = require('../../utils/api')

Page({
  data: {
    account: '',
    name: '',
    loading: false
  },

  onLoad() {
    if (wx.getStorageSync('att_token')) {
      wx.reLaunch({ url: '/pages/tasks/tasks' })
    }
  },

  onAccount(e) {
    this.setData({ account: e.detail.value })
  },

  onName(e) {
    this.setData({ name: e.detail.value })
  },

  async bind() {
    const account = this.data.account.trim()
    const name = this.data.name.trim()
    if (!account || !name) {
      wx.showToast({ title: '请输入学号和姓名', icon: 'none' })
      return
    }
    this.setData({ loading: true })
    try {
      const data = await request('/api/auth/bind', 'POST', {
        account,
        name,
        device: deviceId()
      })
      wx.setStorageSync('att_token', data.token)
      getApp().globalData.user = data
      wx.showToast({ title: '绑定成功', icon: 'success' })
      setTimeout(() => wx.reLaunch({ url: '/pages/tasks/tasks' }), 700)
    } catch (e) {
      /* 已提示 */
    } finally {
      this.setData({ loading: false })
    }
  }
})
