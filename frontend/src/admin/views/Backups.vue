<template>
  <el-card shadow="never">
    <div class="toolbar">
      <span class="hint">备份目录：C:\attendance-backup（数据库全量 SQL），恢复前建议先手动备份一次</span>
      <div class="grow"></div>
      <el-button type="primary" icon="el-icon-folder-add" :loading="creating" @click="create">立即备份</el-button>
    </div>
    <el-table v-loading="loading" :data="list" stripe border size="small">
      <el-table-column prop="name" label="备份文件" min-width="300" />
      <el-table-column prop="sizeText" label="大小" width="110" align="center" />
      <el-table-column prop="createTime" label="备份时间" width="180" />
      <el-table-column label="操作" width="180" align="center">
        <template slot-scope="{ row }">
          <el-button type="text" @click="restore(row)">恢复</el-button>
          <el-button type="text" class="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
      <template slot="empty">
        <div class="empty">暂无备份文件，点击「立即备份」生成</div>
      </template>
    </el-table>
  </el-card>
</template>

<script>
import { api } from '../../api'

export default {
  data() {
    return { loading: false, creating: false, list: [] }
  },
  mounted() { this.load() },
  methods: {
    async load() {
      this.loading = true
      try { this.list = await api.get('/api/admin/backups') } finally { this.loading = false }
    },
    async create() {
      this.creating = true
      try {
        await api.post('/api/admin/backups')
        this.$notifyOk('备份完成')
        this.load()
      } catch (e) { /* handled */ } finally { this.creating = false }
    },
    async restore(row) {
      try {
        await this.$confirm('恢复将覆盖当前数据库数据，确定使用「' + row.name + '」恢复吗？', '危险操作',
          { type: 'warning', confirmButtonText: '确认恢复' })
        await api.post('/api/admin/backups/restore', { file: row.name })
        this.$notifyOk('恢复完成')
        this.load()
      } catch (e) { /* ignore */ }
    },
    async remove(row) {
      try {
        await this.$confirm('确定删除备份文件「' + row.name + '」吗？', '提示', { type: 'warning' })
        await api.del('/api/admin/backups/' + encodeURIComponent(row.name))
        this.$notifyOk('已删除')
        this.load()
      } catch (e) { /* ignore */ }
    }
  }
}
</script>

<style scoped>
.hint { color: #909399; font-size: 12px; }
.danger { color: #F56C6C; }
.empty { color: #909399; padding: 24px 0; }
</style>
