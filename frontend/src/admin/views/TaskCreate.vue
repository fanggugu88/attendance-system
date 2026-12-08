<template>
  <div class="create-wrap">
    <el-card shadow="never" class="form-card">
      <div slot="header" class="card-head">
        <span>创建签到任务</span>
        <el-tag size="mini" type="info" effect="plain">即时签到立即生效，定时签到到点自动开始</el-tag>
      </div>
      <el-form ref="form" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="授课课程" prop="courseId">
          <el-select v-model="form.courseId" placeholder="请选择课程" style="width:320px" @change="onCourseChange">
            <el-option v-for="c in courses" :key="c.courseId" :label="c.courseName" :value="c.courseId" />
          </el-select>
        </el-form-item>
        <el-form-item label="签到班级" prop="classId">
          <el-select v-model="form.classId" placeholder="请选择班级" style="width:320px" :disabled="!form.courseId">
            <el-option v-for="c in classOptions" :key="c.classId"
                       :label="c.className + '（' + c.studentCount + ' 人）'" :value="c.classId" />
          </el-select>
          <span v-if="form.courseId && classOptions.length === 0" class="warn">该课程尚未关联班级，请先联系管理员配置</span>
        </el-form-item>
        <el-form-item label="签到方式" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio :label="1">即时签到</el-radio>
            <el-radio :label="2">定时签到</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.type === 2" label="开始时间" prop="startTime">
          <el-date-picker v-model="form.startTime" type="datetime" placeholder="选择开始时间"
                          format="yyyy-MM-dd HH:mm" value-format="yyyy-MM-dd HH:mm"
                          :picker-options="pickerOptions" style="width:320px" />
        </el-form-item>
        <el-form-item label="有效时长" prop="duration">
          <el-input-number v-model="form.duration" :min="1" :max="180" :step="1" />
          <span class="unit">分钟（1~180）</span>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">创建并进入统计</el-button>
          <el-button @click="$emit('go', 'tasks')">返回列表</el-button>
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" show-icon
                title="创建成功后，该班级学生可在学生端（微信小程序 / 手机网页）看到签到任务并在有效时长内一键签到。" />
    </el-card>
  </div>
</template>

<script>
import { api } from '../../api'

function pad(n) { return n < 10 ? '0' + n : '' + n }

export default {
  data() {
    const now = new Date()
    const def = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}`
    return {
      courses: [],
      submitting: false,
      form: { courseId: null, classId: null, type: 1, startTime: def, duration: 10 },
      rules: {
        courseId: [{ required: true, message: '请选择课程', trigger: 'change' }],
        classId: [{ required: true, message: '请选择班级', trigger: 'change' }],
        duration: [{ required: true, message: '请设置有效时长', trigger: 'blur' }],
        startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }]
      },
      pickerOptions: {
        disabledDate(time) { return time.getTime() < Date.now() - 86400000 }
      }
    }
  },
  computed: {
    classOptions() {
      const course = this.courses.find((c) => c.courseId === this.form.courseId)
      return course ? course.classes : []
    }
  },
  mounted() {
    api.get('/api/teacher/courses').then((data) => {
      this.courses = data
      if (data.length && !this.form.courseId) {
        this.form.courseId = data[0].courseId
        this.onCourseChange(data[0].courseId)
      }
    })
  },
  methods: {
    onCourseChange(id) {
      const course = this.courses.find((c) => c.courseId === id)
      this.form.classId = course && course.classes.length ? course.classes[0].classId : null
    },
    submit() {
      this.$refs.form.validate(async (valid) => {
        if (!valid) return
        if (this.form.type === 1) this.form.startTime = null
        this.submitting = true
        try {
          const data = await api.post('/api/teacher/tasks', this.form)
          this.$notifyOk('签到任务已创建')
          this.$emit('open', data.taskId)
        } catch (e) { /* handled */ } finally {
          this.submitting = false
        }
      })
    }
  }
}
</script>

<style scoped>
.form-card { max-width: 760px; }
.card-head { display: flex; align-items: center; justify-content: space-between; }
.unit { color: #909399; margin-left: 10px; font-size: 12px; }
.warn { color: #E6A23C; font-size: 12px; margin-left: 10px; }
</style>
