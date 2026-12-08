<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="filters.courseId" placeholder="全部课程" clearable style="width:170px" @change="load">
        <el-option v-for="c in courses" :key="c.courseId" :label="c.courseName" :value="c.courseId" />
      </el-select>
      <el-select v-model="filters.classId" placeholder="全部班级" clearable style="width:170px" @change="load">
        <el-option v-for="c in classes" :key="c.classId" :label="c.className" :value="c.classId" />
      </el-select>
      <el-date-picker v-model="range" type="daterange" range-separator="至" start-placeholder="开始日期"
                      end-placeholder="结束日期" value-format="yyyy-MM-dd" style="width:250px" @change="load" />
      <div class="grow"></div>
      <el-button icon="el-icon-refresh" @click="load">查询</el-button>
    </div>
    <el-table v-loading="loading" :data="list" stripe border size="small">
      <el-table-column prop="startTime" label="签到时间" width="145" />
      <el-table-column prop="courseName" label="课程" min-width="130" />
      <el-table-column prop="className" label="班级" min-width="130" />
      <el-table-column prop="typeText" label="类型" width="95" align="center" />
      <el-table-column label="签到情况" width="220">
        <template slot-scope="{ row }">
          <div class="rate-cell">
            <el-progress :percentage="row.rate" :stroke-width="9" :show-text="false" :color="row.rate >= 90 ? '#67C23A' : row.rate >= 60 ? '#E6A23C' : '#F56C6C'" />
            <div class="muted">{{ row.rate }}% · {{ row.signedCount }}/{{ row.totalCount }} 人</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="statusText" label="状态" width="90" align="center" />
      <el-table-column label="操作" width="130" align="center">
        <template slot-scope="{ row }">
          <el-button type="text" @click="$emit('open', row.taskId)">明细</el-button>
          <el-button type="text" @click="exportExcel(row)">导出</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script>
import { api, download } from '../../api'

export default {
  data() {
    return {
      courses: [], classes: [], list: [], loading: false, range: [],
      filters: { courseId: null, classId: null }
    }
  },
  mounted() {
    Promise.all([api.get('/api/teacher/courses'), api.get('/api/teacher/classes')])
      .then(([courses, classes]) => { this.courses = courses; this.classes = classes })
      .catch(() => {})
    this.load()
  },
  methods: {
    async load() {
      this.loading = true
      try {
        this.list = await api.get('/api/teacher/tasks', {
          courseId: this.filters.courseId,
          classId: this.filters.classId,
          from: this.range && this.range[0],
          to: this.range && this.range[1]
        })
      } finally {
        this.loading = false
      }
    },
    exportExcel(row) {
      download('/api/teacher/tasks/' + row.taskId + '/export', '签到明细_' + row.taskId + '.xlsx')
    }
  }
}
</script>

<style scoped>
.muted { color: #909399; font-size: 11px; margin-top: 2px; }
.rate-cell { line-height: 1.2; }
</style>
