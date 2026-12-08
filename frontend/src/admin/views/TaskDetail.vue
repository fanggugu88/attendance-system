<template>
  <div v-loading="loading">
    <div class="toolbar">
      <el-button icon="el-icon-back" @click="$emit('back')">返回列表</el-button>
      <h3 class="title">{{ detail.courseName }} · {{ detail.className }}</h3>
      <el-tag :type="statusType(detail.taskStatus)" effect="dark" size="small">{{ detail.statusText }}</el-tag>
      <div class="grow"></div>
      <span v-if="detail.taskStatus === 2" class="countdown">剩余 {{ countdownText }}</span>
      <el-button type="primary" icon="el-icon-download" @click="exportExcel">导出 Excel</el-button>
    </div>

    <div class="stat-cards">
      <div class="stat-card">
        <div class="label">应到人数</div>
        <div class="value">{{ detail.total || 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">已签到</div>
        <div class="value green">{{ detail.signedCount || 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">未签到</div>
        <div class="value orange">{{ detail.unsignedCount || 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">签到率</div>
        <div class="value blue">{{ detail.rate || 0 }}%</div>
      </div>
    </div>

    <el-card shadow="never" class="info-card">
      <div class="info-row">
        <span>授课教师：{{ detail.teacherName }}</span>
        <span>签到方式：{{ detail.typeText }}</span>
        <span>开始时间：{{ detail.startTime }}</span>
        <span>结束时间：{{ detail.endTime }}</span>
        <span>有效时长：{{ detail.duration }} 分钟</span>
      </div>
      <div class="progress-row">
        <el-progress :percentage="detail.rate || 0" :stroke-width="16" :show-text="false"
                     :color="rateColor(detail.rate || 0)" />
        <span class="progress-label">{{ detail.rate || 0 }}%</span>
      </div>
    </el-card>

    <el-row :gutter="14">
      <el-col :span="12">
        <el-card shadow="never">
          <div slot="header">已签到（{{ (detail.signedList || []).length }}）</div>
          <el-table :data="detail.signedList || []" size="mini" max-height="420" stripe>
            <el-table-column type="index" label="#" width="50" />
            <el-table-column prop="name" label="姓名" width="100" />
            <el-table-column prop="account" label="学号" width="120" />
            <el-table-column prop="signTime" label="签到时间" />
            <el-table-column prop="device" label="设备" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <div slot="header" class="un">未签到（{{ (detail.unsignedList || []).length }}）</div>
          <el-table :data="detail.unsignedList || []" size="mini" max-height="420" stripe>
            <el-table-column type="index" label="#" width="50" />
            <el-table-column prop="name" label="姓名" width="100" />
            <el-table-column prop="account" label="学号" width="120" />
            <el-table-column label="状态">
              <template slot-scope>未签到</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { api, download } from '../../api'

export default {
  props: { taskId: { type: Number, default: null } },
  data() {
    return { loading: false, detail: {}, countdown: 0, timer: null, reloadTimer: null }
  },
  computed: {
    countdownText() {
      const s = Math.max(this.countdown, 0)
      const m = Math.floor(s / 60)
      const r = s % 60
      return (m < 10 ? '0' + m : m) + ':' + (r < 10 ? '0' + r : r)
    }
  },
  watch: {
    taskId: { immediate: true, handler() { this.load() } }
  },
  beforeDestroy() {
    clearInterval(this.timer)
    clearInterval(this.reloadTimer)
  },
  methods: {
    async load() {
      if (!this.taskId) return
      this.loading = true
      try {
        this.detail = await api.get('/api/teacher/tasks/' + this.taskId)
        this.countdown = this.detail.remainingSeconds || 0
        this.setupTimers()
      } finally {
        this.loading = false
      }
    },
    setupTimers() {
      clearInterval(this.timer)
      clearInterval(this.reloadTimer)
      this.timer = setInterval(() => {
        if (this.countdown > 0) this.countdown--
      }, 1000)
      this.reloadTimer = setInterval(() => {
        if (this.detail.taskStatus === 2) this.load()
        else if (this.detail.taskStatus === 1) this.load()
      }, 5000)
    },
    statusType(s) { return s === 2 ? 'success' : s === 1 ? 'warning' : 'info' },
    rateColor(r) { return r >= 90 ? '#67C23A' : r >= 60 ? '#E6A23C' : '#F56C6C' },
    exportExcel() {
      download('/api/teacher/tasks/' + this.taskId + '/export', '签到明细_' + this.taskId + '.xlsx')
    }
  }
}
</script>

<style scoped>
.title { margin: 0 10px 0 4px; font-size: 17px; color: #303133; }
.countdown { color: #F56C6C; font-weight: 600; margin-right: 12px; }
.info-card { margin: 14px 0; }
.info-row { display: flex; gap: 22px; flex-wrap: wrap; color: #606266; font-size: 13px; margin-bottom: 12px; }
.progress-row { display: flex; align-items: center; gap: 12px; }
.progress-row .el-progress { flex: 1; }
.progress-label { color: #606266; font-size: 13px; font-weight: 600; width: 52px; text-align: right; }
.un { color: #F56C6C; }
</style>
