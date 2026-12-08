$ErrorActionPreference = 'SilentlyContinue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
$password = 'Attendance2026'

Write-Host '该操作会清空 attendance_system 数据库并恢复为初始演示数据。' -ForegroundColor Yellow
$answer = Read-Host '确认继续？输入 y 回车'
if ($answer -ne 'y') {
    Write-Host '已取消。'
    exit 0
}

& $mysql -uroot "-p$password" -e "DROP DATABASE IF EXISTS attendance_system;" 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host '[错误] 无法连接 MySQL，请确认 MySQL80 服务已启动、密码正确。' -ForegroundColor Red
    exit 1
}
Write-Host '数据库已清空，正在重启服务...' -ForegroundColor Cyan

& (Join-Path $PSScriptRoot 'stop.ps1')
Start-Sleep -Seconds 2
& (Join-Path $PSScriptRoot 'start.ps1')
