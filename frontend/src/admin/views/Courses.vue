<template>
  <el-card shadow="never">
    <div class="toolbar">
      <span class="hint">课程与班级为多对多关系，教师只能为自己授课的课程创建签到</span>
      <div class="grow"></div>
      <el-button type="primary" icon="el-icon-plus" @click="openCreate">新增课程</el-button>
    </div>
    <el-table v-loading="loading" :data="list" stripe border size="small">
      <el-table-column prop="courseId" label="ID" width="70" align="center" />
      <el-table-column prop="courseName" label="课程名称" min-width="150" />
      <el-table-column prop="teacherName" label="授课教师" width="110" />
      <el-table-column label="关联班级" min-width="220">
        <template slot-scope="{ row }">
          <el-tag v-for="c in row.classes" :key="c.classId" size="mini" style="margin-right:6px">{{ c.className }}</el-tag>
          <span v-if="!row.classes.length" class="muted">未关联</span>
        </template>
      </el-table-column>
      <el-table-column prop="courseDesc" label="课程描述" min-width="170" show-overflow-tooltip />
      <el-table-column prop="taskCount" label="任务数" width="80" align="center" />
      <el-table-column label="操作" width="150" align="center">
        <template slot-scope="{ row }">
          <el-button type="text" @click="openEdit(row)">编辑</el-button>
          <el-button type="text" class="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog :title="editing ? '编辑课程' : '新增课程'" :visible.sync="dialog" width="480px">
      <el-form ref="form" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="课程名称" prop="courseName">
          <el-input v-model="form.courseName" placeholder="如：数据结构" />
        </el-form-item>
        <el-form-item label="授课教师" prop="teacherId">
          <el-select v-model="form.teacherId" placeholder="请选择教师" style="width:100%">
            <el-option v-for="t in teachers" :key="t.userId" :label="t.name + '（' + t.account + '）'" :value="t.userId" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联班级">
          <el-select v-model="form.classIds" multiple placeholder="选择开课班级" style="width:100%">
            <el-option v-for="c in classes" :key="c.classId" :label="c.className" :value="c.classId" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程描述">
          <el-input v-model="form.courseDesc" type="textarea" :rows="2" placeholder="选填" />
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
      loading: false, saving: false, dialog: false, editing: false,
      list: [], teachers: [], classes: [],
      form: { courseId: null, courseName: '', teacherId: null, courseDesc: '', classIds: [] },
      rules: {
        courseName: [{ required: true, message: '请输入课程名称', trigger: 'blur' }],
        teacherId: [{ required: true, message: '请选择授课教师', trigger: 'change' }]
      }
    }
  },
  mounted() {
    Promise.all([api.get('/api/admin/teachers'), api.get('/api/admin/classes')])
      .then(([teachers, classes]) => { this.teachers = teachers; this.classes = classes })
      .catch(() => {})
    this.load()
  },
  methods: {
    async load() {
      this.loading = true
      try { this.list = await api.get('/api/admin/courses') } finally { this.loading = false }
    },
    openCreate() {
      this.editing = false
      this.form = { courseId: null, courseName: '', teacherId: null, courseDesc: '', classIds: [] }
      this.dialog = true
    },
    openEdit(row) {
      this.editing = true
      this.form = {
        courseId: row.courseId, courseName: row.courseName, teacherId: row.teacherId,
        courseDesc: row.courseDesc, classIds: row.classIds.slice()
      }
      this.dialog = true
    },
    save() {
      this.$refs.form.validate(async (valid) => {
        if (!valid) return
        this.saving = true
        try {
          if (this.editing) await api.put('/api/admin/courses/' + this.form.courseId, this.form)
          else await api.post('/api/admin/courses', this.form)
          this.$notifyOk('保存成功')
          this.dialog = false
          this.load()
        } catch (e) { /* handled */ } finally { this.saving = false }
      })
    },
    async remove(row) {
      try {
        await this.$confirm('确定删除课程「' + row.courseName + '」吗？', '提示', { type: 'warning' })
        await api.del('/api/admin/courses/' + row.courseId)
        this.$notifyOk('已删除')
        this.load()
      } catch (e) { /* ignore */ }
    }
  }
}
</script>

<style scoped>
.hint { color: #909399; font-size: 12px; }
.muted { color: #C0C4CC; font-size: 12px; }
.danger { color: #F56C6C; }
</style>
