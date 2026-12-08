const BASE_URL = () => getApp().globalData.baseUrl

function request(path, method = 'GET', data = {}) {
  return new Promise((resolve, reject) => {
    const token = wx.getStorageSync('att_token')
    wx.request({
      url: BASE_URL() + path,
      method,
      data,
      header: {
        'content-type': 'application/json',
        Authorization: token ? 'Bearer ' + token : ''
      },
      success(res) {
        if (res.statusCode === 401) {
          wx.removeStorageSync('att_token')
          wx.reLaunch({ url: '/pages/bind/bind' })
          reject(new Error('未登录'))
          return
        }
        const body = res.data || {}
        if (body.code !== 0) {
          wx.showToast({ title: body.message || '操作失败', icon: 'none', duration: 2400 })
          reject(new Error(body.message || '操作失败'))
          return
        }
        resolve(body.data)
      },
      fail(err) {
        wx.showToast({ title: '网络异常，请检查服务地址', icon: 'none', duration: 2600 })
        reject(err)
      }
    })
  })
}

function deviceId() {
  return wx.getStorageSync('att_device') || 'wx-unknown'
}

module.exports = { request, deviceId }
