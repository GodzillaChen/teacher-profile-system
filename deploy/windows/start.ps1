<#
.SYNOPSIS
  青年教师数字画像评价系统 - Windows 日常启动
.DESCRIPTION
  确保 MySQL / Redis 运行 -> 启动后端（8080）-> 启动前端（5173）-> 打开浏览器
  用法（项目根目录）：
      powershell -ExecutionPolicy Bypass -File .\deploy\windows\start.ps1
  若 MySQL root 密码不是 root：
      powershell -ExecutionPolicy Bypass -File .\deploy\windows\start.ps1 -DbPassword "你的密码"
#>
param(
    [string]$DbPassword = ''
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$backendDir = Join-Path $root 'backend'

function Write-Ok([string]$text) { Write-Host "[OK] $text" -ForegroundColor Green }
function Write-Warn([string]$text) { Write-Host "[!] $text" -ForegroundColor Yellow }

function Test-Port([int]$port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $client.Connect('127.0.0.1', $port)
        return $true
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

function Wait-Port([int]$port, [int]$seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-Port $port) { return $true }
        Start-Sleep -Milliseconds 800
    }
    return $false
}

# MySQL
if (-not (Test-Port 3306)) {
    $svc = Get-Service -Name 'MySQL*' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($svc) {
        Write-Host "[*] 启动服务 $($svc.Name) ..."
        Start-Service $svc.Name
        Start-Sleep -Seconds 3
    }
}
if (-not (Test-Port 3306)) {
    Write-Warn 'MySQL 未运行，请先启动 MySQL 服务或运行 setup.ps1。'
    exit 1
}
Write-Ok 'MySQL 3306 正常'

# Redis
if (-not (Test-Port 6379)) {
    $svc = Get-Service -Name 'Memurai*', 'Redis*' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($svc) {
        Write-Host "[*] 启动服务 $($svc.Name) ..."
        Start-Service $svc.Name
        Start-Sleep -Seconds 2
    }
}
if (-not (Test-Port 6379)) {
    Write-Warn 'Redis 未运行（登录会失败）。请启动 Memurai 服务或 redis-server.exe 后重试。'
    exit 1
}
Write-Ok 'Redis 6379 正常'

# 后端
if (Test-Port 8080) {
    Write-Ok '后端已在 8080 运行'
} else {
    $jar = Get-ChildItem (Join-Path $backendDir 'target\*.jar') -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $jar) {
        Write-Warn '未找到后端 jar，请先运行 .\deploy\windows\setup.ps1'
        exit 1
    }
    $javaHome = $env:JAVA_HOME
    $javaExe = if ($javaHome) { Join-Path $javaHome 'bin\java.exe' } else { 'java.exe' }
    if ($DbPassword) { $env:SPRING_DATASOURCE_PASSWORD = $DbPassword }
    Start-Process -FilePath $javaExe -ArgumentList @('-jar', $jar.Name) -WorkingDirectory $backendDir
    if (-not (Wait-Port 8080 120)) {
        Write-Warn '后端启动失败，请查看新窗口中的日志。'
        exit 1
    }
    Write-Ok '后端已启动'
}

# 前端
if (Test-Port 5173) {
    Write-Ok '前端已在 5173 运行'
} else {
    if (-not (Test-Path (Join-Path $root 'node_modules'))) {
        Write-Host '[*] 首次启动，安装前端依赖 ...'
        Push-Location $root
        try { & npm install --no-audit --no-fund } finally { Pop-Location }
    }
    Start-Process -FilePath 'powershell.exe' -ArgumentList @('-NoExit', '-Command', 'npm run dev') -WorkingDirectory $root
    if (-not (Wait-Port 5173 90)) {
        Write-Warn '前端启动失败，请查看新窗口中的日志。'
        exit 1
    }
    Write-Ok '前端已启动'
}

Write-Host ''
Write-Host ' 系统地址：http://localhost:5173' -ForegroundColor Cyan
Write-Host ' 演示账号：teacher01 / 123456'
Start-Process 'http://localhost:5173'
