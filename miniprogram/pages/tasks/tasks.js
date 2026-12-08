const { request, deviceId } = require('../../utils/api')

Page({
  data: {
    user: null,
    courses: [],
    courseId: null,
    tasks: [],
    loading: false,
    now: Date.now()
  },

  onShow() {
    if (!wx.getStorageSync('att_token')) {
      wx.reLaunch({ url: '/pages/bind/bind' })
      return
    }
    this.init()
    this.startTimer()
  },

  onHide() {
    this.clearTimer()
  },

  onUnload() {
    this.clearTimer()
  },

  async onPullDownRefresh() {
    await this.loadTasks()
    wx.stopPullDownRefresh()
  },

  startTimer() {
    this.clearTimer()
    this.timer = setInterval(() => {
      const tasks = this.data.tasks.map((t) => {
        if (t.remainingSeconds > 0) t.remainingSeconds -= 1
        if (t.remainingSeconds <= 0) t.canSign = false
        t.remainingText = this.fmt(t.remainingSeconds)
        return t
      })
      this.setData({ tasks, now: Date.now() })
    }, 1000)
  },

  clearTimer() {
    if (this.timer) clearInterval(this.timer)
    this.timer = null
  },

  async init() {
    try {
      const user = await request('/api/student/profile')
      user.avatarText = user.name ? user.name.slice(-1) : '生'
      const courses = await request('/api/student/courses')
      this.setData({ user, courses })
      await this.loadTasks()
    } catch (e) {
      /* 已提示 */
    }
  },

  async loadTasks() {
    this.setData({ loading: true })
    try {
      const query = this.data.courseId ? '?courseId=' + this.data.courseId : ''
      const tasks = await request('/api/student/tasks' + query)
      tasks.forEach((t) => { t.remainingText = this.fmt(t.remainingSeconds) })
      this.setData({ tasks })
    } catch (e) {
      /* 已提示 */
    } finally {
      this.setData({ loading: false })
    }
  },

  selectCourse(e) {
    const id = e.currentTarget.dataset.id
    this.setData({ courseId: id || null })
    this.loadTasks()
  },

  sign(e) {
    const id = Number(e.currentTarget.dataset.id)
    const task = this.data.tasks.find((t) => t.taskId === id)
    if (!task) return
    wx.showModal({
      title: '确认签到',
      content: `${task.courseName} · ${task.className}\n剩余 ${this.fmt(task.remainingSeconds)}`,
      success: async (res) => {
        if (!res.confirm) return
        try {
          const data = await request('/api/student/tasks/' + task.taskId + '/sign', 'POST', {
            device: deviceId()
          })
          wx.showToast({ title: '签到成功', icon: 'success' })
          await this.loadTasks()
        } catch (e) {
          /* 已提示 */
        }
      }
    })
  },

  goRecords() {
    wx.navigateTo({ url: '/pages/records/records' })
  },

  logout() {
    wx.removeStorageSync('att_token')
    wx.reLaunch({ url: '/pages/bind/bind' })
  },

  fmt(sec) {
    const s = Math.max(sec || 0, 0)
    const m = Math.floor(s / 60)
    const r = s % 60
    return (m < 10 ? '0' + m : m) + ':' + (r < 10 ? '0' + r : r)
  }
})
