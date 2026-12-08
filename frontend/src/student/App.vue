<template>
  <div class="page">
    <div v-if="toast" :class="['toast', toastType]">{{ toast }}</div>

    <!-- 身份绑定 -->
    <div v-if="!user" class="bind-page">
      <div class="bind-head">
        <div class="badge">勤</div>
        <h1>考勤签到</h1>
        <p>微信小程序 / 校园网手机浏览器均可使用</p>
      </div>
      <div class="bind-card">
        <div class="card-title">学生身份绑定</div>
        <label>学号</label>
        <input v-model="bindForm.account" placeholder="请输入学号" maxlength="30" />
        <label>姓名</label>
        <input v-model="bindForm.name" placeholder="请输入真实姓名" maxlength="20" />
        <button class="primary" :disabled="binding" @click="bind">{{ binding ? '绑定中...' : '绑定并进入' }}</button>
        <div class="tip">首次绑定会记录本机设备指纹，用于防止代签；同一学号仅能绑定一台设备。</div>
        <div class="demo">演示：学号 2023001，姓名 陈晨</div>
      </div>
    </div>

    <!-- 已绑定 -->
    <template v-else>
      <div class="header">
        <div class="avatar">{{ user.name ? user.name.slice(-1) : '生' }}</div>
        <div class="who">
          <div class="name">{{ user.name }}</div>
          <div class="meta">{{ user.className }} · {{ user.account }}</div>
        </div>
        <button class="logout" @click="logout">退出</button>
      </div>

      <div class="tabs">
        <div :class="['tab', activeTab === 'sign' ? 'active' : '']" @click="switchTab('sign')">课程签到</div>
        <div :class="['tab', activeTab === 'records' ? 'active' : '']" @click="switchTab('records')">我的记录</div>
      </div>

      <!-- 签到 -->
      <div v-show="activeTab === 'sign'" class="content">
        <div class="chips">
          <span :class="['chip', courseId === null ? 'active' : '']" @click="selectCourse(null)">全部课程</span>
          <span v-for="c in courses" :key="c.courseId" :class="['chip', courseId === c.courseId ? 'active' : '']"
                @click="selectCourse(c.courseId)">{{ c.courseName }}</span>
        </div>

        <div v-if="!tasks.length" class="empty">
          <div class="empty-icon">🗓️</div>
          <p>当前没有签到任务</p>
          <p class="sub">老师创建签到后会显示在这里</p>
        </div>

        <div v-for="t in tasks" :key="t.taskId" :class="['task-card', t.canSign ? 'running' : '']">
          <div class="task-top">
            <div>
              <div class="course">{{ t.courseName }}</div>
              <div class="sub">{{ t.teacherName }} · {{ t.className }}</div>
            </div>
            <span :class="['state', stateClass(t)]">{{ stateText(t) }}</span>
          </div>
          <div class="task-info">
            <span>开始 {{ t.startTime }}</span>
            <span>时长 {{ t.duration }} 分钟</span>
          </div>
          <div v-if="t.taskStatus === 2 && !t.signed" class="countdown">
            剩余签到时间 {{ fmt(t.remainingSeconds) }}
          </div>
          <div class="task-foot">
            <span class="muted">已签到 {{ t.signedCount }}/{{ t.totalCount }} 人</span>
            <button v-if="!t.signed" class="primary small" :disabled="!t.canSign" @click="sign(t)">
              {{ t.canSign ? '一键签到' : (t.taskStatus === 3 ? '已结束' : t.taskStatus === 1 ? '未开始' : '已超时') }}
            </button>
            <span v-else class="signed">✓ {{ t.mySignTime }} 已签到</span>
          </div>
        </div>
      </div>

      <!-- 记录 -->
      <div v-show="activeTab === 'records'" class="content">
        <div class="record-filters">
          <div class="chips">
            <span :class="['chip', recordCourseId === null ? 'active' : '']" @click="selectRecordCourse(null)">全部课程</span>
            <span v-for="c in courses" :key="c.courseId" :class="['chip', recordCourseId === c.courseId ? 'active' : '']"
                  @click="selectRecordCourse(c.courseId)">{{ c.courseName }}</span>
          </div>
          <div class="ranges">
            <span v-for="r in ranges" :key="r.value" :class="['range', recordRange === r.value ? 'active' : '']"
                  @click="setRange(r.value)">{{ r.label }}</span>
          </div>
        </div>
        <div class="record-summary">
          共 {{ records.length }} 条签到记录
        </div>
        <div v-if="!records.length" class="empty">
          <div class="empty-icon">📋</div>
          <p>暂无签到记录</p>
        </div>
        <div v-for="r in records" :key="r.recordId" class="record-item">
          <div class="record-left">
            <div class="course">{{ r.courseName }}</div>
            <div class="sub">{{ r.teacherName }} · {{ r.taskTime }}</div>
          </div>
          <div class="record-right">
            <span :class="['status', r.statusCode === 1 ? 'ok' : 'no']">{{ r.status }}</span>
            <div class="time">{{ r.signTime || '—' }}</div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script>
import { api, tokenStore } from '../api'
import { bus } from '../bus'

function deviceId() {
  let id = localStorage.getItem('att_device')
  if (!id) {
    id = 'web-' + Math.random().toString(36).slice(2) + Date.now().toString(36)
    localStorage.setItem('att_device', id)
  }
  return id
}

export default {
  data() {
    return {
      user: null,
      binding: false,
      bindForm: { account: '', name: '' },
      courses: [],
      tasks: [],
      records: [],
      activeTab: 'sign',
      courseId: null,
      recordCourseId: null,
      recordRange: 'all',
      ranges: [
        { value: 'all', label: '全部' },
        { value: '7', label: '近 7 天' },
        { value: '30', label: '近 30 天' }
      ],
      toast: '',
      toastType: 'info',
      timer: null,
      refreshTimer: null
    }
  },
  mounted() {
    bus.$on('toast', (msg, type) => this.showToast(msg, type))
    if (tokenStore.get()) this.loadMe()
  },
  beforeDestroy() {
    clearInterval(this.timer)
    clearInterval(this.refreshTimer)
  },
  methods: {
    showToast(msg, type) {
      this.toast = msg
      this.toastType = type === 'success' ? 'success' : 'error'
      clearTimeout(this._toastTimer)
      this._toastTimer = setTimeout(() => { this.toast = '' }, 2200)
    },
    async bind() {
      if (!this.bindForm.account || !this.bindForm.name) {
        this.showToast('请输入学号和姓名')
        return
      }
      this.binding = true
      try {
        const data = await api.post('/api/auth/bind', {
          account: this.bindForm.account.trim(),
          name: this.bindForm.name.trim(),
          device: deviceId()
        })
        tokenStore.set(data.token)
        this.showToast('绑定成功，欢迎 ' + data.name, 'success')
        await this.loadMe()
      } catch (e) { /* handled */ } finally {
        this.binding = false
      }
    },
    async loadMe() {
      try {
        this.user = await api.get('/api/student/profile')
        this.courses = await api.get('/api/student/courses')
        await this.loadTasks()
        this.startTimers()
      } catch (e) {
        tokenStore.clear()
        this.user = null
      }
    },
    startTimers() {
      clearInterval(this.timer)
      clearInterval(this.refreshTimer)
      this.timer = setInterval(() => {
        this.tasks.forEach((t) => {
          if (t.remainingSeconds > 0) t.remainingSeconds--
          if (t.remainingSeconds <= 0) t.canSign = false
        })
      }, 1000)
      this.refreshTimer = setInterval(() => {
        if (this.user && this.activeTab === 'sign') this.loadTasks()
      }, 8000)
    },
    async loadTasks() {
      this.tasks = await api.get('/api/student/tasks', { courseId: this.courseId })
    },
    async loadRecords() {
      const params = { courseId: this.recordCourseId }
      if (this.recordRange !== 'all') {
        const from = new Date()
        from.setDate(from.getDate() - Number(this.recordRange))
        params.from = this.fmtDate(from)
      }
      this.records = await api.get('/api/student/records', params)
    },
    fmtDate(d) {
      const p = (n) => (n < 10 ? '0' + n : '' + n)
      return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate())
    },
    selectRecordCourse(id) {
      this.recordCourseId = id
      this.loadRecords()
    },
    setRange(value) {
      this.recordRange = value
      this.loadRecords()
    },
    selectCourse(id) {
      this.courseId = id
      this.loadTasks()
    },
    async switchTab(tab) {
      this.activeTab = tab
      if (tab === 'records') await this.loadRecords()
      else await this.loadTasks()
    },
    async sign(t) {
      try {
        await this.$confirmSign(t)
      } catch (e) {
        return
      }
      try {
        const data = await api.post('/api/student/tasks/' + t.taskId + '/sign', { device: deviceId() })
        this.showToast('签到成功 ' + data.signTime, 'success')
        await this.loadTasks()
        if (this.activeTab === 'records') await this.loadRecords()
      } catch (e) { /* handled */ }
    },
    confirmSign(t) {
      return new Promise((resolve, reject) => {
        const ok = window.confirm(`确认签到？\n${t.courseName} · ${t.className}\n剩余 ${this.fmt(t.remainingSeconds)}`)
        ok ? resolve() : reject()
      })
    },
    logout() {
      tokenStore.clear()
      this.user = null
      this.tasks = []
      this.records = []
      clearInterval(this.timer)
      clearInterval(this.refreshTimer)
    },
    fmt(sec) {
      const s = Math.max(sec || 0, 0)
      const m = Math.floor(s / 60)
      const r = s % 60
      return (m < 10 ? '0' + m : m) + ':' + (r < 10 ? '0' + r : r)
    },
    stateText(t) {
      if (t.signed) return '已签到'
      if (t.taskStatus === 1) return '待开始'
      if (t.taskStatus === 3) return '已结束'
      return '进行中'
    },
    stateClass(t) {
      if (t.signed) return 'done'
      if (t.taskStatus === 2) return 'live'
      return 'idle'
    }
  }
}
</script>

<style>
* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
html, body, #app { margin: 0; height: 100%; }
body { background: #f2f4f8; font-family: -apple-system, "PingFang SC", "Microsoft YaHei", sans-serif; }
.page { min-height: 100%; padding-bottom: 26px; }
.toast {
  position: fixed; top: 14px; left: 50%; transform: translateX(-50%); z-index: 99;
  background: rgba(48,49,51,.92); color: #fff; padding: 9px 18px; border-radius: 18px; font-size: 13px;
}
.toast.success { background: rgba(103,194,58,.95); }
.bind-page {
  min-height: 100vh; padding: 46px 22px;
  background: linear-gradient(160deg, #2b5876 0%, #4e8cff 60%, #6aa8ff 100%);
}
.bind-head { text-align: center; color: #fff; margin-bottom: 26px; }
.bind-head h1 { margin: 10px 0 6px; font-size: 24px; letter-spacing: 2px; }
.bind-head p { margin: 0; font-size: 12px; opacity: .85; }
.badge {
  width: 62px; height: 62px; margin: 0 auto; border-radius: 18px; background: rgba(255,255,255,.18);
  border: 1px solid rgba(255,255,255,.4); color: #fff; font-size: 30px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
.bind-card { background: #fff; border-radius: 16px; padding: 22px 20px; box-shadow: 0 16px 40px rgba(0,0,0,.18); }
.card-title { font-size: 16px; font-weight: 600; color: #1f2d3d; margin-bottom: 18px; }
.bind-card label { display: block; font-size: 12px; color: #909399; margin: 12px 0 6px; }
.bind-card input {
  width: 100%; height: 44px; border: 1px solid #dcdfe6; border-radius: 10px; padding: 0 12px;
  font-size: 15px; outline: none; background: #fafbfc;
}
.bind-card input:focus { border-color: #409EFF; background: #fff; }
button.primary {
  width: 100%; height: 46px; border: 0; border-radius: 10px; margin-top: 20px;
  background: linear-gradient(90deg, #409EFF, #2f7ce0); color: #fff; font-size: 16px; font-weight: 600;
}
button.primary:disabled { opacity: .55; }
button.primary.small { width: auto; height: 34px; margin: 0; padding: 0 18px; font-size: 13px; border-radius: 17px; }
.tip { color: #a8abb2; font-size: 11px; line-height: 18px; margin-top: 14px; }
.demo { margin-top: 12px; background: #f4f8ff; color: #409EFF; font-size: 12px; padding: 8px 10px; border-radius: 8px; }
.header {
  display: flex; align-items: center; gap: 12px; padding: 22px 18px 26px;
  background: linear-gradient(135deg, #2b5876, #4e8cff); color: #fff;
}
.avatar {
  width: 46px; height: 46px; border-radius: 50%; background: rgba(255,255,255,.22);
  display: flex; align-items: center; justify-content: center; font-size: 18px; font-weight: 600;
}
.who { flex: 1; }
.who .name { font-size: 17px; font-weight: 600; }
.who .meta { font-size: 12px; opacity: .85; margin-top: 3px; }
.logout { background: rgba(255,255,255,.16); color: #fff; border: 0; border-radius: 15px; padding: 6px 14px; font-size: 12px; }
.tabs { display: flex; background: #fff; margin-top: -10px; border-radius: 14px 14px 0 0; }
.tab { flex: 1; text-align: center; padding: 14px 0; font-size: 14px; color: #606266; position: relative; }
.tab.active { color: #409EFF; font-weight: 600; }
.tab.active::after {
  content: ''; position: absolute; bottom: 6px; left: 50%; transform: translateX(-50%);
  width: 26px; height: 3px; border-radius: 2px; background: #409EFF;
}
.content { padding: 14px; }
.chips { display: flex; gap: 8px; overflow-x: auto; padding-bottom: 10px; }
.chip { flex: none; padding: 6px 14px; background: #fff; color: #606266; border-radius: 15px; font-size: 12px; }
.chip.active { background: #409EFF; color: #fff; }
.task-card { background: #fff; border-radius: 12px; padding: 14px; margin-bottom: 12px; box-shadow: 0 2px 8px rgba(0,0,0,.04); border-left: 4px solid #dcdfe6; }
.task-card.running { border-left-color: #409EFF; }
.task-top { display: flex; justify-content: space-between; align-items: flex-start; }
.course { font-size: 15px; font-weight: 600; color: #303133; }
.sub { color: #909399; font-size: 11px; margin-top: 4px; }
.state { font-size: 11px; padding: 3px 8px; border-radius: 10px; background: #f0f2f5; color: #909399; }
.state.live { background: #ecf5ff; color: #409EFF; }
.state.done { background: #f0f9eb; color: #67C23A; }
.task-info { display: flex; gap: 14px; color: #606266; font-size: 12px; margin-top: 12px; }
.countdown { margin-top: 10px; color: #E6A23C; font-size: 13px; font-weight: 600; }
.task-foot { display: flex; justify-content: space-between; align-items: center; margin-top: 12px; }
.muted { color: #a8abb2; font-size: 11px; }
.signed { color: #67C23A; font-size: 13px; }
.empty { text-align: center; color: #909399; padding: 60px 0; }
.empty-icon { font-size: 36px; margin-bottom: 8px; }
.empty .sub { font-size: 12px; }
.record-summary { color: #909399; font-size: 12px; padding: 4px 2px 10px; }
.record-filters { background: #fff; border-radius: 12px; padding: 10px; margin-bottom: 10px; }
.record-filters .chips { padding-bottom: 8px; }
.ranges { display: flex; gap: 8px; }
.range { font-size: 12px; color: #909399; padding: 4px 12px; border-radius: 8px; }
.range.active { color: #409EFF; background: #ecf5ff; font-weight: 600; }
.record-item { background: #fff; border-radius: 12px; padding: 12px 14px; margin-bottom: 10px; display: flex; justify-content: space-between; gap: 10px; }
.record-right { text-align: right; }
.status { font-size: 11px; padding: 3px 8px; border-radius: 10px; }
.status.ok { background: #f0f9eb; color: #67C23A; }
.status.no { background: #fef0f0; color: #F56C6C; }
.time { color: #a8abb2; font-size: 10px; margin-top: 6px; }
</style>
