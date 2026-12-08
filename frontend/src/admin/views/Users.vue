<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="filters.type" placeholder="全部身份" clearable style="width:130px" @change="load">
        <el-option label="学生" :value="1" />
        <el-option label="教师" :value="2" />
        <el-option label="管理员" :value="3" />
      </el-select>
      <el-input v-model="filters.keyword" placeholder="搜索姓名/学号" clearable style="width:200px" @keyup.enter.native="load" />
      <el-button icon="el-icon-search" @click="load">查询</el-button>
      <div class="grow"></div>
      <el-button type="primary" icon="el-icon-plus" @click="openCreate">新增用户</el-button>
    </div>

    <el-table v-loading="loading" :data="list" stripe border size="small">
      <el-table-column prop="userAccount" label="学号/工号" width="120" />
      <el-table-column prop="userName" label="姓名" width="110" />
      <el-table-column prop="typeText" label="身份" width="90" align="center">
        <template slot-scope="{ row }">
          <el-tag size="mini" :type="row.userType === 1 ? '' : row.userType === 2 ? 'success' : 'danger'" effect="plain">
            {{ row.typeText }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="className" label="班级" min-width="130" />
      <el-table-column prop="phone" label="手机号" width="130" />
      <el-table-column label="设备绑定" width="110" align="center">
        <template slot-scope="{ row }">
          <el-tag v-if="row.bound" size="mini" type="success">已绑定</el-tag>
          <span v-else class="muted">未绑定</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" align="center">
        <template slot-scope="{ row }">
          <el-button type="text" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="row.userType === 1 && row.bound" type="text" @click="unbind(row)">解绑设备</el-button>
          <el-button type="text" class="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog :title="editing ? '编辑用户' : '新增用户'" :visible.sync="dialog" width="460px">
      <el-form ref="form" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="身份" prop="userType">
          <el-radio-group v-model="form.userType">
            <el-radio :label="1">学生</el-radio>
            <el-radio :label="2">教师</el-radio>
            <el-radio :label="3">管理员</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="姓名" prop="userName">
          <el-input v-model="form.userName" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="学号/工号" prop="userAccount">
          <el-input v-model="form.userAccount" placeholder="登录账号" />
        </el-form-item>
        <el-form-item v-if="form.userType === 1" label="所属班级" prop="classId">
          <el-select v-model="form.classId" placeholder="请选择班级" style="width:100%">
            <el-option v-for="c in classes" :key="c.classId" :label="c.className" :value="c.classId" />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" placeholder="选填，加密存储" />
        </el-form-item>
        <el-form-item :label="editing ? '重置密码' : '初始密码'">
          <el-input v-model="form.password" :placeholder="editing ? '留空表示不修改' : '留空默认 123456'" show-password />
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
      loading: false, saving: false, dialog: false, editing: false, list: [], classes: [],
      filters: { type: null, keyword: '' },
      form: { userId: null, userType: 1, userName: '', userAccount: '', classId: null, phone: '', password: '' },
      rules: {
        userName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
        userAccount: [{ required: true, message: '请输入学号/工号', trigger: 'blur' }],
        userType: [{ required: true, message: '请选择身份', trigger: 'change' }]
      }
    }
  },
  mounted() {
    api.get('/api/admin/classes').then((d) => { this.classes = d }).catch(() => {})
    this.load()
  },
  methods: {
    async load() {
      this.loading = true
      try {
        this.list = await api.get('/api/admin/users', this.filters)
      } finally {
        this.loading = false
      }
    },
    openCreate() {
      this.editing = false
      this.form = { userId: null, userType: 1, userName: '', userAccount: '', classId: null, phone: '', password: '' }
      this.dialog = true
    },
    openEdit(row) {
      this.editing = true
      this.form = {
        userId: row.userId, userType: row.userType, userName: row.userName,
        userAccount: row.userAccount, classId: row.classId, phone: row.phone, password: ''
      }
      this.dialog = true
    },
    save() {
      this.$refs.form.validate(async (valid) => {
        if (!valid) return
        this.saving = true
        try {
          if (this.editing) await api.put('/api/admin/users/' + this.form.userId, this.form)
          else await api.post('/api/admin/users', this.form)
          this.$notifyOk('保存成功')
          this.dialog = false
          this.load()
        } catch (e) { /* handled */ } finally {
          this.saving = false
        }
      })
    },
    async remove(row) {
      try {
        await this.$confirm('确定删除用户「' + row.userName + '」吗？', '提示', { type: 'warning' })
        await api.del('/api/admin/users/' + row.userId)
        this.$notifyOk('已删除')
        this.load()
      } catch (e) { /* ignore */ }
    },
    async unbind(row) {
      try {
        await this.$confirm('解绑后该学生可在新设备重新绑定，确定继续？', '提示', { type: 'warning' })
        await api.post('/api/admin/users/' + row.userId + '/unbind')
        this.$notifyOk('已解绑')
        this.load()
      } catch (e) { /* ignore */ }
    }
  }
}
</script>

<style scoped>
.muted { color: #C0C4CC; font-size: 12px; }
.danger { color: #F56C6C; }
</style>
