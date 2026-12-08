<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <el-radio-group v-model="dim" size="small" @change="load">
          <el-radio-button label="class">按班级</el-radio-button>
          <el-radio-button label="course">按课程</el-radio-button>
          <el-radio-button label="day">按日期</el-radio-button>
        </el-radio-group>
        <el-date-picker v-model="range" type="daterange" range-separator="至" start-placeholder="开始日期"
                        end-placeholder="结束日期" value-format="yyyy-MM-dd" style="width:250px" @change="load" />
        <div class="grow"></div>
        <el-button icon="el-icon-refresh" @click="load">刷新</el-button>
        <el-button type="primary" icon="el-icon-download" @click="exportExcel">导出报表</el-button>
      </div>
      <div class="stat-cards">
        <div class="stat-card">
          <div class="label">签到任务</div>
          <div class="value">{{ summary.taskCount || 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="label">应到人次</div>
          <div class="value">{{ summary.total || 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="label">实到人次</div>
          <div class="value green">{{ summary.signed || 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="label">缺勤人次</div>
          <div class="value orange">{{ summary.absent || 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="label">平均签到率</div>
          <div class="value blue">{{ summary.rate || 0 }}%</div>
        </div>
      </div>
    </el-card>

    <el-row :gutter="14" style="margin-top:14px">
      <el-col :span="14">
        <el-card shadow="never">
          <div slot="header">各{{ dimName }}签到率对比</div>
          <div ref="bar" class="chart"></div>
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="never">
          <div slot="header">签到率趋势</div>
          <div ref="line" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" style="margin-top:14px">
      <div slot="header">明细数据</div>
      <el-table :data="rows" size="small" stripe border>
        <el-table-column prop="name" :label="dimName" min-width="160" />
        <el-table-column prop="taskCount" label="任务数" width="100" align="center" />
        <el-table-column prop="total" label="应到人次" width="110" align="center" />
        <el-table-column prop="signed" label="实到人次" width="110" align="center" />
        <el-table-column label="签到率" width="200">
          <template slot-scope="{ row }">
            <el-progress :percentage="row.rate" :stroke-width="10" :color="row.rate >= 90 ? '#67C23A' : row.rate >= 60 ? '#E6A23C' : '#F56C6C'" />
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script>
import * as echarts from 'echarts'
import { api, download } from '../../api'

export default {
  data() {
    return {
      dim: 'class', range: [], summary: {}, rows: [], trend: [], barChart: null, lineChart: null
    }
  },
  computed: {
    dimName() {
      return this.dim === 'course' ? '课程' : this.dim === 'day' ? '日期' : '班级'
    }
  },
  mounted() {
    this.load()
    window.addEventListener('resize', this.resize)
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.resize)
    if (this.barChart) this.barChart.dispose()
    if (this.lineChart) this.lineChart.dispose()
  },
  methods: {
    async load() {
      const data = await api.get('/api/teacher/report', {
        dim: this.dim,
        from: this.range && this.range[0],
        to: this.range && this.range[1]
      })
      this.summary = data.summary || {}
      this.rows = data.rows || []
      this.trend = data.trend || []
      this.$nextTick(this.render)
    },
    render() {
      if (!this.barChart) this.barChart = echarts.init(this.$refs.bar)
      if (!this.lineChart) this.lineChart = echarts.init(this.$refs.line)
      this.barChart.setOption({
        grid: { left: 45, right: 20, top: 30, bottom: 60 },
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'category', data: this.rows.map((r) => r.name), axisLabel: { rotate: 20 } },
        yAxis: { type: 'value', max: 100, name: '签到率(%)' },
        series: [{
          type: 'bar', data: this.rows.map((r) => r.rate), barMaxWidth: 38,
          itemStyle: {
            color: (p) => (p.value >= 90 ? '#67C23A' : p.value >= 60 ? '#E6A23C' : '#F56C6C'),
            borderRadius: [4, 4, 0, 0]
          },
          label: { show: true, position: 'top', formatter: '{c}%' }
        }]
      }, true)
      this.lineChart.setOption({
        grid: { left: 45, right: 20, top: 30, bottom: 45 },
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'category', data: this.trend.map((t) => t.date.slice(5)) },
        yAxis: { type: 'value', max: 100, name: '签到率(%)' },
        series: [{
          type: 'line', smooth: true, data: this.trend.map((t) => t.rate),
          areaStyle: { opacity: 0.15 }, itemStyle: { color: '#409EFF' },
          label: { show: true, formatter: '{c}%' }
        }]
      }, true)
    },
    resize() {
      if (this.barChart) this.barChart.resize()
      if (this.lineChart) this.lineChart.resize()
    },
    exportExcel() {
      const q = '?dim=' + this.dim
        + (this.range && this.range[0] ? '&from=' + this.range[0] : '')
        + (this.range && this.range[1] ? '&to=' + this.range[1] : '')
      download('/api/teacher/report/export' + q, '考勤统计报表.xlsx')
    }
  }
}
</script>

<style scoped>
.chart { height: 320px; }
</style>
