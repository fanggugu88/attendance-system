$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:8080'
$script:pass = 0
$script:fail = 0

function Check($name, $cond, $detail) {
    if ($cond) {
        $script:pass++
        Write-Host ("  [PASS] {0} {1}" -f $name, $detail) -ForegroundColor Green
    } else {
        $script:fail++
        Write-Host ("  [FAIL] {0} {1}" -f $name, $detail) -ForegroundColor Red
    }
}

function Call($method, $path, $body, $token) {
    $headers = @{}
    if ($token) { $headers.Authorization = "Bearer $token" }
    $params = @{ Uri = "$base$path"; Method = $method; Headers = $headers; TimeoutSec = 30; UseBasicParsing = $true }
    if ($body -ne $null) {
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = [System.Text.Encoding]::UTF8.GetBytes(($body | ConvertTo-Json -Depth 6 -Compress))
    }
    try {
        $resp = Invoke-WebRequest @params
        $text = [System.Text.Encoding]::UTF8.GetString($resp.RawContentStream.ToArray())
        return $text | ConvertFrom-Json
    } catch {
        $text = ''
        try {
            if ($_.Exception.Response) {
                $sr = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream(), [System.Text.Encoding]::UTF8)
                $text = $sr.ReadToEnd()
            }
        } catch { }
        if ($text) {
            try { return $text | ConvertFrom-Json } catch { }
        }
        return @{ code = -1; message = $_.Exception.Message }
    }
}

Write-Host "`n== 1. 公共接口 ==" -ForegroundColor Cyan
$health = Call 'GET' '/api/public/health' $null $null
Check '健康检查' ($health.code -eq 0) $health.data.status

Write-Host "`n== 2. 管理员登录与概览 ==" -ForegroundColor Cyan
$admin = Call 'POST' '/api/auth/login' @{ account = 'admin'; password = 'Admin@123456' } $null
Check '管理员登录' ($admin.code -eq 0) $admin.message
$adminToken = $admin.data.token

$stats = Call 'GET' '/api/admin/stats' $null $adminToken
Check '系统统计' ($stats.code -eq 0) ("学生=$($stats.data.students) 教师=$($stats.data.teachers) 班级=$($stats.data.classes) 课程=$($stats.data.courses) 任务=$($stats.data.tasks)")

$users = Call 'GET' '/api/admin/users?type=1' $null $adminToken
Check '学生列表' ($users.code -eq 0 -and $users.data.Count -ge 12) ("共 " + $users.data.Count + " 人")

$courses = Call 'GET' '/api/admin/courses' $null $adminToken
Check '课程列表' ($courses.code -eq 0 -and $courses.data.Count -eq 3) ("共 " + $courses.data.Count + " 门")

Write-Host "`n== 3. 教师创建签到 ==" -ForegroundColor Cyan
$teacher = Call 'POST' '/api/auth/login' @{ account = 'T001'; password = '123456' } $null
Check '教师登录' ($teacher.code -eq 0) $teacher.message
$tToken = $teacher.data.token

$tc = Call 'GET' '/api/teacher/courses' $null $tToken
Check '教师授课课程' ($tc.code -eq 0 -and $tc.data.Count -eq 2) ("课程：" + (($tc.data | ForEach-Object { $_.courseName }) -join '、'))

$courseId = $tc.data[0].courseId
$classId = $tc.data[0].classes[0].classId
$create = Call 'POST' '/api/teacher/tasks' @{ courseId = $courseId; classId = $classId; type = 1; duration = 10 } $tToken
Check '创建即时签到' ($create.code -eq 0) ("任务#" + $create.data.taskId + " 状态=" + $create.data.statusText)
$taskId = $create.data.taskId

$bad = Call 'POST' '/api/teacher/tasks' @{ courseId = 9999; classId = $classId; type = 1; duration = 10 } $tToken
Check '越权/非法课程被拦截' ($bad.code -ne 0) $bad.message

Write-Host "`n== 4. 学生绑定与签到 ==" -ForegroundColor Cyan
$bind = Call 'POST' '/api/auth/bind' @{ account = '2023001'; name = '陈晨'; device = 'test-device-001' } $null
Check '学生身份绑定' ($bind.code -eq 0) $bind.message
$sToken = $bind.data.token

$bind2 = Call 'POST' '/api/auth/bind' @{ account = '2023001'; name = '陈晨'; device = 'other-device' } $null
Check '换设备绑定被拒绝(防代签)' ($bind2.code -ne 0) $bind2.message

$st = Call 'GET' '/api/student/tasks' $null $sToken
Check '学生可见签到任务' ($st.code -eq 0 -and $st.data.Count -ge 1) ("共 " + $st.data.Count + " 条，首条可签到=" + $st.data[0].canSign)

$sign = Call 'POST' "/api/student/tasks/$taskId/sign" @{ device = 'test-device-001' } $sToken
Check '一键签到' ($sign.code -eq 0) ("签到时间 " + $sign.data.signTime)

$dup = Call 'POST' "/api/student/tasks/$taskId/sign" @{ device = 'test-device-001' } $sToken
Check '重复签到被拒绝' ($dup.code -ne 0) $dup.message

$rec = Call 'GET' '/api/student/records' $null $sToken
Check '个人签到记录' ($rec.code -eq 0 -and $rec.data.Count -ge 1) ("共 " + $rec.data.Count + " 条")

Write-Host "`n== 5. 教师实时统计与导出 ==" -ForegroundColor Cyan
$detail = Call 'GET' "/api/teacher/tasks/$taskId" $null $tToken
Check '实时统计' ($detail.code -eq 0 -and $detail.data.signedCount -ge 1) ("已签 $($detail.data.signedCount)/$($detail.data.totalCount)，签到率 $($detail.data.rate)%")

$xlsx = "$env:TEMP\attendance_export_test.xlsx"
$headers = @{ Authorization = "Bearer $tToken" }
Invoke-WebRequest -Uri "$base/api/teacher/tasks/$taskId/export?token=$tToken" -Headers $headers -OutFile $xlsx -TimeoutSec 30
Check 'Excel 导出' ((Test-Path $xlsx) -and ((Get-Item $xlsx).Length -gt 3000)) ("$([math]::Round((Get-Item $xlsx).Length/1KB,1)) KB")

$report = Call 'GET' '/api/teacher/report?dim=class' $null $tToken
Check '多维度报表' ($report.code -eq 0 -and $report.data.rows.Count -ge 1) ("汇总任务=$($report.data.summary.taskCount) 签到率=$($report.data.summary.rate)% 分组=" + $report.data.rows.Count)

$history = Call 'GET' '/api/teacher/tasks' $null $tToken
Check '历史考勤查询' ($history.code -eq 0 -and $history.data.Count -ge 3) ("共 " + $history.data.Count + " 条任务")

Write-Host "`n== 6. 管理员：日志 / 备份 ==" -ForegroundColor Cyan
$logs = Call 'GET' '/api/admin/logs?size=50' $null $adminToken
Check '系统日志' ($logs.code -eq 0 -and $logs.data.total -ge 5) ("共 " + $logs.data.total + " 条")

$backup = Call 'POST' '/api/admin/backups' $null $adminToken
Check '手动备份' ($backup.code -eq 0) ($backup.data.name + " " + $backup.data.sizeText)

$backups = Call 'GET' '/api/admin/backups' $null $adminToken
Check '备份记录列表' ($backups.code -eq 0 -and $backups.data.Count -ge 1) ("共 " + $backups.data.Count + " 个备份")

$unbind = Call 'POST' ('/api/admin/users/' + $bind.data.userId + '/unbind') @{} $adminToken
Check '管理员解绑设备' ($unbind.code -eq 0) '已解绑（恢复演示环境）'

$cancel = Call 'DELETE' "/api/teacher/tasks/$taskId" $null $tToken
Check '结束/清理任务' ($cancel.code -ne 0) '进行中任务不可取消（符合业务规则）'

Write-Host "`n======================================" -ForegroundColor Cyan
Write-Host ("  通过 {0} 项，失败 {1} 项" -f $script:pass, $script:fail) -ForegroundColor $(if ($script:fail -eq 0) { 'Green' } else { 'Red' })
Write-Host "======================================`n" -ForegroundColor Cyan
exit $script:fail
