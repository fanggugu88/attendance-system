App({
  globalData: {
    // 本机/局域网服务地址：改成你电脑的局域网 IP 即可
    baseUrl: 'http://172.19.146.247:8080',
    user: null
  },

  onLaunch() {
    const token = wx.getStorageSync('att_token')
    if (token) {
      this.globalData.token = token
    }
    // 设备指纹：用于防代签校验（同一学号绑定同一设备）
    let device = wx.getStorageSync('att_device')
    if (!device) {
      try {
        const info = wx.getSystemInfoSync()
        device = 'wx-' + (info.brand || '') + '-' + (info.model || '') + '-' + (info.system || '')
      } catch (e) {
        device = 'wx-' + Date.now()
      }
      wx.setStorageSync('att_device', device)
    }
  }
})
