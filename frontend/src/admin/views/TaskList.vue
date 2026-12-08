<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="filters.courseId" placeholder="全部课程" clearable style="width:180px" @change="load">
        <el-option v-for="c in courses" :key="c.courseId" :label="c.courseName" :value="c.courseId" />
      </el-select>
      <el-select v-model="filters.classId" placeholder="全部班级" clearable style="width:180px" @change="load">
        <el-option v-for="c in classes" :key="c.classId" :label="c.className" :value="c.classId" />
      </el-select>
      <el-select v-model="filters.status" placeholder="全部状态" clearable style="width:130px" @change="load">
        <el-option label="进行中" :value="2" />
        <el-option label="待开始" :value="1" />
        <el-option label="已结束" :value="3" />
      </el-select>
      <div class="grow"></div>
      <el-button icon="el-icon-refresh" @click="load">刷新</el-button>
      <el-button type="primary" icon="el-icon-plus" @click="$emit('go', 'create')">创建签到</el-button>
    </div>

    <el-table v-loading="loading" :data="list" stripe border size="small">
      <el-table-column prop="courseName" label="课程" min-width="130" />
      <el-table-column prop="className" label="班级" min-width="130" />
      <el-table-column label="类型" width="100" align="center">
        <template slot-scope="{ row }">
          <el-tag size="mini" :type="row.taskType === 1 ? 'warning' : 'info'" effect="plain">{{ row.typeText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="startTime" label="开始时间" width="145" />
      <el-table-column prop="duration" label="时长" width="80" align="center">
        <template slot-scope="{ row }">{{ row.duration }} 分钟</template>
      </el-table-column>
      <el-table-column label="状态" width="95" align="center">
        <template slot-scope="{ row }">
          <el-tag size="mini" :type="statusType(row.taskStatus)">{{ row.statusText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="签到率" width="180">
        <template slot-scope="{ row }">
          <div class="rate-cell">
            <el-progress :percentage="row.rate" :stroke-width="9" :show-text="false" :color="rateColor(row.rate)" />
            <div class="muted">{{ row.rate }}% · {{ row.signedCount }}/{{ row.totalCount }} 人</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="210" align="center" fixed="right">
        <template slot-scope="{ row }">
          <el-button type="text" icon="el-icon-view" @click="$emit('open', row.taskId)">详情</el-button>
          <el-button type="text" icon="el-icon-download" @click="exportExcel(row)">导出</el-button>
          <el-button v-if="row.taskStatus === 1" type="text" class="danger" @click="cancel(row)">取消</el-button>
        </template>
      </el-table-column>
      <template slot="empty">
        <div class="empty">暂无签到任务，点击右上角「创建签到」开始</div>
      </template>
    </el-table>
  </el-card>
</template>

<script>
import { api, download } from '../../api'

export default {
  data() {
    return {
      loading: false,
      courses: [],
      classes: [],
      filters: { courseId: null, classId: null, status: null },
      list: []
    }
  },
  mounted() {
    this.init()
  },
  methods: {
    async init() {
      try {
        const [courses, classes] = await Promise.all([api.get('/api/teacher/courses'), api.get('/api/teacher/classes')])
        this.courses = courses
        this.classes = classes
      } catch (e) { /* ignore */ }
      this.load()
    },
    async load() {
      this.loading = true
      try {
        this.list = await api.get('/api/teacher/tasks', this.filters)
      } finally {
        this.loading = false
      }
    },
    statusType(s) {
      return s === 2 ? 'success' : s === 1 ? 'warning' : 'info'
    },
    rateColor(r) {
      return r >= 90 ? '#67C23A' : r >= 60 ? '#E6A23C' : '#F56C6C'
    },
    exportExcel(row) {
      download('/api/teacher/tasks/' + row.taskId + '/export', '签到明细.xlsx')
    },
    async cancel(row) {
      try {
        await this.$confirm('确定取消该定时签到任务吗？取消后不可恢复。', '提示', { type: 'warning' })
        await api.del('/api/teacher/tasks/' + row.taskId)
        this.$notifyOk('任务已取消')
        this.load()
      } catch (e) { /* ignore */ }
    }
  }
}
</script>

<style scoped>
.muted { color: #909399; font-size: 11px; margin-top: 2px; }
.rate-cell { line-height: 1.2; }
.danger { color: #F56C6C; }
.empty { color: #909399; padding: 24px 0; }
</style>
