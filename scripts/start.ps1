$ErrorActionPreference = 'SilentlyContinue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$jar = Join-Path $root 'target\attendance-system.jar'

function Show-Urls {
    $ip = (Get-NetIPAddress -AddressFamily IPv4 |
        Where-Object { $_.IPAddress -notmatch '^(127\.|169\.254)' } |
        Select-Object -First 1).IPAddress
    Write-Host ''
    Write-Host '  ============================================================' -ForegroundColor Cyan
    Write-Host '   本机教师/管理端 : http://localhost:8080' -ForegroundColor White
    Write-Host '   本机学生端     : http://localhost:8080/student.html' -ForegroundColor White
    if ($ip) {
        Write-Host "   校园网访问     : http://${ip}:8080/student.html" -ForegroundColor Green
        Write-Host "   同网段教师端   : http://${ip}:8080" -ForegroundColor Green
    } else {
        Write-Host '   未检测到局域网 IP，请检查网络连接' -ForegroundColor Yellow
    }
    Write-Host '  ============================================================' -ForegroundColor Cyan
    Write-Host ''
}

if (-not (Test-Path $jar)) {
    Write-Host '[错误] 未找到 target\attendance-system.jar，请先执行 mvn -DskipTests package' -ForegroundColor Red
    exit 1
}

$svc = Get-Service -Name 'MySQL80'
if ($svc -and $svc.Status -ne 'Running') {
    Write-Host 'MySQL80 服务未运行，正在尝试启动...' -ForegroundColor Yellow
    Start-Service 'MySQL80'
    Start-Sleep -Seconds 2
}

$listening = Get-NetTCPConnection -LocalPort 8080 -State Listen
if ($listening) {
    Write-Host '检测到服务已在运行（8080 端口被占用）。' -ForegroundColor Yellow
    Show-Urls
    Start-Process 'http://localhost:8080'
    exit 0
}

Write-Host '正在启动考勤签到系统，请稍候...' -ForegroundColor Cyan
# 注意：Windows 下 java 启动器对含中文的绝对路径参数会乱码，这里用相对路径 + WorkingDirectory
Start-Process -FilePath 'java' -ArgumentList @('-jar', 'target\attendance-system.jar') -WorkingDirectory $root -WindowStyle Minimized

$ok = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 1
    try {
        $r = Invoke-RestMethod 'http://127.0.0.1:8080/api/public/health' -TimeoutSec 2
        if ($r.code -eq 0) { $ok = $true; break }
    } catch { }
}

if (-not $ok) {
    Write-Host '[错误] 启动超时，最近日志：' -ForegroundColor Red
    if (Test-Path (Join-Path $root 'logs\attendance.log')) {
        Get-Content (Join-Path $root 'logs\attendance.log') -Tail 20
    }
    exit 1
}

Write-Host '启动成功！' -ForegroundColor Green
Show-Urls
Start-Process 'http://localhost:8080'
