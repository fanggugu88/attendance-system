<template>
  <div>
    <div class="stat-cards">
      <div class="stat-card">
        <div class="label">学生总数</div>
        <div class="value blue">{{ stats.students || 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">教师总数</div>
        <div class="value">{{ stats.teachers || 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">班级 / 课程</div>
        <div class="value">{{ stats.classes || 0 }} / {{ stats.courses || 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">签到任务</div>
        <div class="value">{{ stats.tasks || 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">进行中任务</div>
        <div class="value green">{{ stats.runningTasks || 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">今日签到人次</div>
        <div class="value orange">{{ stats.todaySigned || 0 }}</div>
      </div>
    </div>

    <el-row :gutter="14">
      <el-col :span="12">
        <el-card shadow="never">
          <div slot="header">快速入口</div>
          <div class="quick">
            <el-button icon="el-icon-user" @click="$emit('go', 'users')">用户管理</el-button>
            <el-button icon="el-icon-office-building" @click="$emit('go', 'classes')">班级管理</el-button>
            <el-button icon="el-icon-notebook-2" @click="$emit('go', 'courses')">课程管理</el-button>
            <el-button icon="el-icon-document" @click="$emit('go', 'logs')">系统日志</el-button>
            <el-button icon="el-icon-folder-opened" @click="$emit('go', 'backups')">备份恢复</el-button>
          </div>
          <el-alert class="net-tip" type="success" :closable="false" show-icon
                    title="本机即服务器：同一校园网内的手机/电脑访问下方地址即可使用"
                    :description="lanUrl" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <div slot="header">系统说明</div>
          <ul class="desc">
            <li>技术栈：Spring Boot 3.2.5 + MySQL 8.0 + Vue2 + 微信小程序</li>
            <li>学生端：微信小程序，或手机浏览器访问 <b>/student.html</b></li>
            <li>防代签：学号唯一绑定设备，签到记录设备指纹，重复签到/超时签到均被拦截</li>
            <li>数据安全：密码 BCrypt 加密，手机号 AES 加密存储，登录令牌 12 小时有效</li>
            <li>数据备份：支持手动一键备份，每天凌晨 2:00 自动备份</li>
          </ul>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { api } from '../../api'

export default {
  data() {
    return { stats: {} }
  },
  computed: {
    lanUrl() {
      return window.location.origin + '/student.html'
    }
  },
  mounted() {
    api.get('/api/admin/stats').then((d) => { this.stats = d }).catch(() => {})
  }
}
</script>

<style scoped>
.quick { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 16px; }
.quick .el-button { margin-left: 0; }
.desc { color: #606266; font-size: 13px; line-height: 26px; padding-left: 18px; margin: 0; }
.net-tip { margin-top: 6px; }
</style>
