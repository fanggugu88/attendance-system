$ErrorActionPreference = 'Stop'

$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)

if (-not $isAdmin) {
    Write-Host '需要管理员权限：请右键点击「开放防火墙.bat」→ 以管理员身份运行。' -ForegroundColor Red
    exit 1
}

$name = '考勤签到系统 8080'
$exists = Get-NetFirewallRule -DisplayName $name
if ($exists) {
    Write-Host '防火墙规则已存在，无需重复添加。' -ForegroundColor Yellow
} else {
    New-NetFirewallRule -DisplayName $name -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow -Profile Any | Out-Null
    Write-Host '已放行 8080 端口（TCP 入站）。' -ForegroundColor Green
}

Write-Host '同一校园网的设备现在可以访问你的服务了。' -ForegroundColor Green
