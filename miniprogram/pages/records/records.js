const { request } = require('../../utils/api')

function fmtDate(d) {
  const p = (n) => (n < 10 ? '0' + n : '' + n)
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate())
}

Page({
  data: {
    records: [],
    courses: [],
    courseId: null,
    range: 'all',
    loading: false
  },

  onShow() {
    if (!wx.getStorageSync('att_token')) {
      wx.reLaunch({ url: '/pages/bind/bind' })
      return
    }
    this.init()
  },

  async onPullDownRefresh() {
    await this.load()
    wx.stopPullDownRefresh()
  },

  async init() {
    try {
      const courses = await request('/api/student/courses')
      this.setData({ courses })
    } catch (e) {
      /* 已提示 */
    }
    this.load()
  },

  selectCourse(e) {
    const id = e.currentTarget.dataset.id
    this.setData({ courseId: id || null })
    this.load()
  },

  selectRange(e) {
    this.setData({ range: e.currentTarget.dataset.range })
    this.load()
  },

  async load() {
    this.setData({ loading: true })
    try {
      let query = ''
      if (this.data.courseId) query += '?courseId=' + this.data.courseId
      if (this.data.range !== 'all') {
        const days = this.data.range === '7' ? 7 : 30
        const from = new Date()
        from.setDate(from.getDate() - days)
        query += (query ? '&' : '?') + 'from=' + fmtDate(from)
      }
      const records = await request('/api/student/records' + query)
      this.setData({ records })
    } catch (e) {
      /* 已提示 */
    } finally {
      this.setData({ loading: false })
    }
  }
})
