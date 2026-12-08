<template>
  <el-card shadow="never">
    <div class="toolbar">
      <span class="hint">班级是学生归属与签到任务下发的基本单位</span>
      <div class="grow"></div>
      <el-button type="primary" icon="el-icon-plus" @click="openCreate">新增班级</el-button>
    </div>
    <el-table v-loading="loading" :data="list" stripe border size="small">
      <el-table-column prop="classId" label="ID" width="70" align="center" />
      <el-table-column prop="className" label="班级名称" min-width="160" />
      <el-table-column prop="grade" label="年级" width="110" />
      <el-table-column prop="major" label="专业" min-width="180" />
      <el-table-column prop="studentCount" label="学生数" width="90" align="center" />
      <el-table-column label="操作" width="150" align="center">
        <template slot-scope="{ row }">
          <el-button type="text" @click="openEdit(row)">编辑</el-button>
          <el-button type="text" class="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog :title="editing ? '编辑班级' : '新增班级'" :visible.sync="dialog" width="440px">
      <el-form ref="form" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="班级名称" prop="className">
          <el-input v-model="form.className" placeholder="如：计算机2301班" />
        </el-form-item>
        <el-form-item label="年级" prop="grade">
          <el-input v-model="form.grade" placeholder="如：2023级" />
        </el-form-item>
        <el-form-item label="专业">
          <el-input v-model="form.major" placeholder="如：计算机科学与技术" />
        </el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </span>
    </el-dialog>
  </el-card>
</template>

<script>
import { api } from '../../api'

export default {
  data() {
    return {
      loading: false, saving: false, dialog: false, editing: false, list: [],
      form: { classId: null, className: '', grade: '', major: '' },
      rules: {
        className: [{ required: true, message: '请输入班级名称', trigger: 'blur' }],
        grade: [{ required: true, message: '请输入年级', trigger: 'blur' }]
      }
    }
  },
  mounted() { this.load() },
  methods: {
    async load() {
      this.loading = true
      try { this.list = await api.get('/api/admin/classes') } finally { this.loading = false }
    },
    openCreate() {
      this.editing = false
      this.form = { classId: null, className: '', grade: '', major: '' }
      this.dialog = true
    },
    openEdit(row) {
      this.editing = true
      this.form = { classId: row.classId, className: row.className, grade: row.grade, major: row.major }
      this.dialog = true
    },
    save() {
      this.$refs.form.validate(async (valid) => {
        if (!valid) return
        this.saving = true
        try {
          if (this.editing) await api.put('/api/admin/classes/' + this.form.classId, this.form)
          else await api.post('/api/admin/classes', this.form)
          this.$notifyOk('保存成功')
          this.dialog = false
          this.load()
        } catch (e) { /* handled */ } finally { this.saving = false }
      })
    },
    async remove(row) {
      try {
        await this.$confirm('确定删除班级「' + row.className + '」吗？', '提示', { type: 'warning' })
        await api.del('/api/admin/classes/' + row.classId)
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
</style>
