<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="filters.operation" placeholder="全部操作类型" clearable style="width:160px" @change="load">
        <el-option v-for="op in operations" :key="op" :label="op" :value="op" />
      </el-select>
      <el-input v-model="filters.keyword" placeholder="搜索操作内容/操作人" clearable style="width:230px" @keyup.enter.native="load" />
      <el-button icon="el-icon-search" @click="load">查询</el-button>
      <div class="grow"></div>
      <span class="muted">共 {{ total }} 条日志</span>
    </div>
    <el-table v-loading="loading" :data="rows" stripe border size="small">
      <el-table-column prop="createTime" label="操作时间" width="170" />
      <el-table-column prop="userName" label="操作人" width="110" />
      <el-table-column prop="operation" label="操作类型" width="110">
        <template slot-scope="{ row }">
          <el-tag size="mini" effect="plain">{{ row.operation }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="content" label="操作内容" min-width="300" show-overflow-tooltip />
      <el-table-column prop="ip" label="操作 IP" width="130" />
    </el-table>
    <el-pagination background layout="prev, pager, next" :total="total" :page-size="size"
                   :current-page="page + 1" style="margin-top:14px; text-align:right"
                   @current-change="onPage" />
  </el-card>
</template>

<script>
import { api } from '../../api'

export default {
  data() {
    return {
      loading: false, rows: [], total: 0, page: 0, size: 20,
      filters: { operation: null, keyword: '' },
      operations: ['登录', '身份绑定', '学生签到', '创建任务', '取消任务', '用户管理', '班级管理',
        '课程管理', '数据备份', '数据恢复', '设备解绑', '删除备份']
    }
  },
  mounted() { this.load() },
  methods: {
    async load() {
      this.loading = true
      try {
        const data = await api.get('/api/admin/logs', {
          operation: this.filters.operation, keyword: this.filters.keyword, page: this.page, size: this.size
        })
        this.rows = data.rows
        this.total = data.total
      } finally { this.loading = false }
    },
    onPage(p) {
      this.page = p - 1
      this.load()
    }
  }
}
</script>

<style scoped>
.muted { color: #909399; font-size: 12px; }
</style>
