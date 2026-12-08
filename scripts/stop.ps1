$ErrorActionPreference = 'SilentlyContinue'

$conns = Get-NetTCPConnection -LocalPort 8080 -State Listen
if (-not $conns) {
    Write-Host '服务未在运行（8080 端口空闲）。' -ForegroundColor Yellow
    exit 0
}

foreach ($c in $conns) {
    $procId = $c.OwningProcess
    $proc = Get-Process -Id $procId
    Write-Host ("正在停止进程 {0}（{1}）..." -f $proc.ProcessName, $procId)
    Stop-Process -Id $procId -Force
}

Start-Sleep -Seconds 1
if (Get-NetTCPConnection -LocalPort 8080 -State Listen) {
    Write-Host '停止失败，请手动结束占用 8080 的进程。' -ForegroundColor Red
} else {
    Write-Host '考勤签到系统已停止。' -ForegroundColor Green
}
