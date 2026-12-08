<template>
  <div v-if="!user" class="login-page">
    <div class="login-card">
      <div class="brand">
        <div class="logo">勤</div>
        <div>
          <h1>考勤签到系统</h1>
          <p>教师端 · 管理端</p>
        </div>
      </div>
      <el-form :model="loginForm" @submit.native.prevent="login">
        <el-form-item>
          <el-input v-model="loginForm.account" placeholder="工号 / 账号" prefix-icon="el-icon-user" size="medium" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="loginForm.password" type="password" placeholder="密码" prefix-icon="el-icon-lock"
                    size="medium" show-password @keyup.enter.native="login" />
        </el-form-item>
        <el-button type="primary" :loading="loading" style="width:100%" size="medium" @click="login">登 录</el-button>
      </el-form>
      <div class="tips">
        <p>演示账号：教师 <b>T001 / 123456</b></p>
        <p>管理员 <b>admin / Admin@123456</b></p>
        <p class="student-link">学生请用手机访问 <b>{{ studentUrl }}</b></p>
      </div>
    </div>
  </div>

  <el-container v-else class="layout">
    <el-aside width="212px" class="aside">
      <div class="aside-brand">
        <span class="logo small">勤</span>
        <span>考勤签到系统</span>
      </div>
      <el-menu :default-active="view" class="menu" background-color="#1f2d3d" text-color="#bfcbd9"
               active-text-color="#409EFF" @select="onSelect">
        <el-menu-item v-for="m in menus" :key="m.key" :index="m.key">
          <i :class="m.icon"></i><span slot="title">{{ m.label }}</span>
        </el-menu-item>
      </el-menu>
      <div class="aside-foot">本机服务 · 局域网可访问</div>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="crumb">{{ title }}</div>
        <div class="right">
          <el-tag size="mini" type="success" effect="plain">{{ roleText }}</el-tag>
          <span class="name">{{ user.name }}</span>
          <el-button type="text" icon="el-icon-switch-button" @click="logout">退出</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <component :is="currentView" :task-id="detailId" :user="user"
                   @open="openDetail" @back="backToList" @go="onSelect" />
      </el-main>
    </el-container>
  </el-container>
</template>

<script>
import TaskList from './views/TaskList.vue'
import TaskCreate from './views/TaskCreate.vue'
import TaskDetail from './views/TaskDetail.vue'
import History from './views/History.vue'
import Report from './views/Report.vue'
import AdminHome from './views/AdminHome.vue'
import Users from './views/Users.vue'
import Classes from './views/Classes.vue'
import Courses from './views/Courses.vue'
import Logs from './views/Logs.vue'
import Backups from './views/Backups.vue'
import { api, tokenStore } from '../api'

export default {
  components: {
    TaskList, TaskCreate, TaskDetail, History, Report,
    AdminHome, Users, Classes, Courses, Logs, Backups
  },
  data() {
    return {
      user: null,
      view: '',
      detailId: null,
      loading: false,
      loginForm: { account: '', password: '' }
    }
  },
  computed: {
    studentUrl() {
      return window.location.origin + '/student.html'
    },
    menus() {
      if (!this.user) return []
      if (this.user.userType === 2) {
        return [
          { key: 'tasks', label: '签到任务', icon: 'el-icon-s-order' },
          { key: 'create', label: '创建签到', icon: 'el-icon-circle-plus-outline' },
          { key: 'history', label: '历史考勤', icon: 'el-icon-time' },
          { key: 'report', label: '统计报表', icon: 'el-icon-data-line' }
        ]
      }
      return [
        { key: 'overview', label: '系统概览', icon: 'el-icon-s-home' },
        { key: 'users', label: '用户管理', icon: 'el-icon-user' },
        { key: 'classes', label: '班级管理', icon: 'el-icon-office-building' },
        { key: 'courses', label: '课程管理', icon: 'el-icon-notebook-2' },
        { key: 'logs', label: '系统日志', icon: 'el-icon-document' },
        { key: 'backups', label: '备份恢复', icon: 'el-icon-folder-opened' }
      ]
    },
    roleText() {
      return this.user ? (this.user.userType === 2 ? '教师' : '管理员') : ''
    },
    title() {
      if (this.view === 'detail') return '签到详情'
      const m = this.menus.find((x) => x.key === this.view)
      return m ? m.label : ''
    },
    currentView() {
      if (this.view === 'detail') return 'TaskDetail'
      const map = {
        tasks: 'TaskList', create: 'TaskCreate', history: 'History', report: 'Report',
        overview: 'AdminHome', users: 'Users', classes: 'Classes', courses: 'Courses',
        logs: 'Logs', backups: 'Backups'
      }
      return map[this.view] || 'TaskList'
    }
  },
  mounted() {
    if (tokenStore.get()) this.loadMe()
  },
  methods: {
    async login() {
      if (!this.loginForm.account || !this.loginForm.password) {
        this.$message.warning('请输入账号和密码')
        return
      }
      this.loading = true
      try {
        const data = await api.post('/api/auth/login', this.loginForm)
        tokenStore.set(data.token)
        this.user = data
        this.view = data.userType === 2 ? 'tasks' : 'overview'
        this.$notifyOk('欢迎回来，' + data.name)
      } catch (e) {
        /* handled by interceptor */
      } finally {
        this.loading = false
      }
    },
    async loadMe() {
      try {
        const me = await api.get('/api/auth/me')
        this.user = me
        this.view = me.userType === 2 ? 'tasks' : 'overview'
      } catch (e) {
        tokenStore.clear()
      }
    },
    logout() {
      api.post('/api/auth/logout').catch(() => {})
      tokenStore.clear()
      this.user = null
      this.loginForm = { account: '', password: '' }
    },
    onSelect(key) {
      this.view = key
      this.detailId = null
    },
    openDetail(id) {
      this.detailId = id
      this.view = 'detail'
    },
    backToList() {
      this.view = 'tasks'
      this.detailId = null
    }
  }
}
</script>

<style>
* { box-sizing: border-box; }
html, body, #app { height: 100%; margin: 0; }
body { font-family: "Microsoft YaHei", "PingFang SC", Arial, sans-serif; background: #f0f2f5; }
.login-page {
  height: 100%; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #1f3a5f 0%, #2b5876 45%, #4e8cff 100%);
}
.login-card {
  width: 380px; background: #fff; border-radius: 12px; padding: 34px 34px 24px;
  box-shadow: 0 18px 46px rgba(0, 0, 0, .28);
}
.brand { display: flex; align-items: center; gap: 12px; margin-bottom: 22px; }
.brand h1 { margin: 0; font-size: 21px; color: #1f2d3d; }
.brand p { margin: 3px 0 0; color: #909399; font-size: 12px; letter-spacing: 1px; }
.logo {
  width: 46px; height: 46px; border-radius: 11px; background: #409EFF; color: #fff;
  display: flex; align-items: center; justify-content: center; font-size: 22px; font-weight: 700;
}
.logo.small { width: 30px; height: 30px; font-size: 15px; border-radius: 8px; }
.tips { margin-top: 16px; border-top: 1px dashed #e4e7ed; padding-top: 12px; color: #909399; font-size: 12px; line-height: 20px; }
.tips p { margin: 2px 0; }
.tips b { color: #606266; }
.student-link { color: #409EFF; }
.layout { height: 100%; }
.aside { background: #1f2d3d; display: flex; flex-direction: column; }
.aside-brand {
  height: 60px; display: flex; align-items: center; gap: 10px; color: #fff;
  font-size: 15px; padding: 0 16px; border-bottom: 1px solid rgba(255,255,255,.08);
}
.menu { border-right: 0; flex: 1; }
.aside-foot { color: #5d6b7b; font-size: 11px; padding: 12px 16px; border-top: 1px solid rgba(255,255,255,.06); }
.header {
  background: #fff; display: flex; align-items: center; justify-content: space-between;
  box-shadow: 0 1px 4px rgba(0,21,41,.08); z-index: 5;
}
.crumb { font-size: 15px; color: #303133; font-weight: 600; }
.right { display: flex; align-items: center; gap: 12px; }
.right .name { color: #606266; font-size: 13px; }
.main { padding: 18px; overflow: auto; }
.el-card { border-radius: 8px; }
.toolbar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin-bottom: 14px; }
.toolbar .grow { flex: 1; }
.stat-cards { display: flex; gap: 14px; flex-wrap: wrap; margin-bottom: 16px; }
.stat-card {
  flex: 1; min-width: 150px; background: #fff; border-radius: 8px; padding: 16px 18px;
  box-shadow: 0 1px 4px rgba(0,21,41,.06);
}
.stat-card .label { color: #909399; font-size: 12px; }
.stat-card .value { font-size: 26px; font-weight: 700; color: #303133; margin-top: 6px; }
.stat-card .value.blue { color: #409EFF; }
.stat-card .value.green { color: #67C23A; }
.stat-card .value.orange { color: #E6A23C; }
</style>
