<#
.SYNOPSIS
  青年教师数字画像评价系统 - Windows 本地一键部署
.DESCRIPTION
  自动完成：依赖检查（JDK17 / Maven / Node / MySQL / Redis）→ 初始化数据库
            → 打包启动后端（8080）→ 安装依赖并启动前端（5173）
  用法（管理员身份打开 PowerShell，在项目根目录执行）：
      powershell -ExecutionPolicy Bypass -File .\deploy\windows\setup.ps1
  可选参数：
      -DbPassword "你的密码"   直接传入 MySQL root 密码，不传则交互输入
      -SkipInstall             不尝试用 winget 安装缺失的 JDK / Maven / Node
#>
param(
    [string]$DbPassword = '',
    [switch]$SkipInstall
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$backendDir = Join-Path $root 'backend'
$frontPort = 5173
$backPort = 8080

function Write-Step([string]$text) { Write-Host "`n==> $text" -ForegroundColor Cyan }
function Write-Warn([string]$text) { Write-Host "[!] $text" -ForegroundColor Yellow }
function Write-Ok([string]$text) { Write-Host "[OK] $text" -ForegroundColor Green }

function Test-Admin {
    $id = [Security.Principal.WindowsIdentity]::GetCurrent()
    return (New-Object Security.Principal.WindowsPrincipal($id)).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
}

function Update-SessionPath {
    $machine = [Environment]::GetEnvironmentVariable('Path', 'Machine')
    $user = [Environment]::GetEnvironmentVariable('Path', 'User')
    $env:Path = (@($machine, $user) | Where-Object { $_ }) -join ';'
}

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

function Install-WingetPackage([string]$id, [string]$name, [string]$url) {
    if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
        Write-Warn "未找到 winget，请手动安装 $name：$url"
        return $false
    }
    $listed = & winget list --id $id --exact --accept-source-agreements 2>$null
    if (($LASTEXITCODE -eq 0) -and ($listed -match [regex]::Escape($id))) {
        Write-Ok "$name 已安装"
        return $true
    }
    Write-Host "[*] 正在通过 winget 安装 $name ..."
    & winget install --id $id --exact --silent --accept-package-agreements --accept-source-agreements
    Update-SessionPath
    return ($LASTEXITCODE -eq 0)
}

function Find-JavaHome {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    $candidates += @(Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName })
    $candidates += @(Get-ChildItem 'C:\Program Files\Java' -Directory -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName })
    $javaCmd = Get-Command java -ErrorAction SilentlyContinue
    if ($javaCmd) { $candidates += (Split-Path (Split-Path $javaCmd.Source -Parent) -Parent) }
    foreach ($home in $candidates) {
        $exe = Join-Path $home 'bin\java.exe'
        if (Test-Path $exe) {
            $line = (& $exe -version 2>&1 | Select-Object -First 1 | Out-String)
            if ($line -match 'version "17') { return $home }
        }
    }
    return $null
}

function Find-MavenExe {
    $cmd = Get-Command mvn -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $patterns = @(
        'C:\Program Files\Apache\maven\bin\mvn.cmd',
        'C:\Program Files\Apache\apache-maven*\bin\mvn.cmd',
        'C:\apache-maven*\bin\mvn.cmd',
        'C:\dev\apache-maven*\bin\mvn.cmd',
        'C:\ProgramData\chocolatey\bin\mvn.exe'
    )
    foreach ($pattern in $patterns) {
        $hit = Get-ChildItem $pattern -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($hit) { return $hit.FullName }
    }
    return $null
}

function Find-MysqlExe {
    $cmd = Get-Command mysql -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $hit = Get-ChildItem 'C:\Program Files\MySQL\MySQL Server 8*\bin\mysql.exe' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($hit) { return $hit.FullName }
    return $null
}

if (-not (Test-Admin)) {
    Write-Warn '请以“管理员身份”打开 PowerShell 再运行本脚本（右键 PowerShell -> 以管理员身份运行）。'
    exit 1
}

Write-Host '青年教师数字画像评价系统 - Windows 本地部署' -ForegroundColor Cyan
Write-Host "项目目录：$root"

# ---------------------------------------------------------------- 1. JDK 17
Write-Step '检查 JDK 17'
$javaHome = Find-JavaHome
if (-not $javaHome -and -not $SkipInstall) {
    Install-WingetPackage 'EclipseAdoptium.Temurin.17.JDK' 'JDK 17' 'https://adoptium.net/temurin/releases/?version=17' | Out-Null
    Update-SessionPath
    $javaHome = Find-JavaHome
}
if (-not $javaHome) {
    Write-Warn '未找到 JDK 17，请安装后重试：https://adoptium.net/temurin/releases/?version=17'
    exit 1
}
[Environment]::SetEnvironmentVariable('JAVA_HOME', $javaHome, 'Machine')
$env:JAVA_HOME = $javaHome
$env:Path = (Join-Path $javaHome 'bin') + ';' + $env:Path
Write-Ok "JDK: $javaHome"

# ---------------------------------------------------------------- 2. Maven
Write-Step '检查 Maven'
$mvn = Find-MavenExe
if (-not $mvn -and -not $SkipInstall) {
    Install-WingetPackage 'Apache.Maven' 'Maven' 'https://maven.apache.org/download.cgi' | Out-Null
    Update-SessionPath
    $mvn = Find-MavenExe
}
if (-not $mvn) {
    Write-Warn '未找到 Maven，请安装后重试：https://maven.apache.org/download.cgi'
    exit 1
}
$mvnHome = Split-Path (Split-Path $mvn -Parent) -Parent
if (Test-Path (Join-Path $mvnHome 'bin')) {
    $env:Path = (Join-Path $mvnHome 'bin') + ';' + $env:Path
}
Write-Ok "Maven: $mvn"

# 首次使用时写入国内镜像，避免中央仓库下载超时（已有配置则不覆盖）
$settingsFile = Join-Path $env:USERPROFILE '.m2\settings.xml'
if (-not (Test-Path $settingsFile)) {
    New-Item -ItemType Directory -Force -Path (Split-Path $settingsFile -Parent) | Out-Null
    @"
<?xml version="1.0" encoding="UTF-8"?>
<settings>
  <mirrors>
    <mirror>
      <id>aliyun</id>
      <mirrorOf>central</mirrorOf>
      <url>https://maven.aliyun.com/repository/public</url>
    </mirror>
  </mirrors>
</settings>
"@ | Set-Content -Path $settingsFile -Encoding UTF8
    Write-Ok "已写入 Maven 镜像配置：$settingsFile"
}

# ---------------------------------------------------------------- 3. Node.js
Write-Step '检查 Node.js'
if (-not (Get-Command node -ErrorAction SilentlyContinue) -and -not $SkipInstall) {
    Install-WingetPackage 'OpenJS.NodeJS.LTS' 'Node.js LTS' 'https://nodejs.org/zh-cn/download' | Out-Null
    Update-SessionPath
}
if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    Write-Warn '未找到 Node.js，请安装后重试：https://nodejs.org/zh-cn/download'
    exit 1
}
Write-Ok ("Node: " + (& node -v))

# ---------------------------------------------------------------- 4. MySQL
Write-Step '检查 MySQL 8'
$mysql = Find-MysqlExe
if (-not $mysql) {
    Write-Warn '未检测到 MySQL，请安装 MySQL 8：https://dev.mysql.com/downloads/installer/'
    Write-Warn '安装向导里把 root 密码设为 root（或稍后运行脚本时输入你自己的密码），装完重新运行本脚本。'
    Start-Process 'https://dev.mysql.com/downloads/installer/'
    exit 1
}
$mysqlService = Get-Service -Name 'MySQL*' -ErrorAction SilentlyContinue | Select-Object -First 1
if ($mysqlService -and $mysqlService.Status -ne 'Running') {
    Write-Host "[*] 启动服务 $($mysqlService.Name) ..."
    Start-Service $mysqlService.Name
    Start-Sleep -Seconds 3
}
if (-not (Test-Port 3306)) {
    Write-Warn 'MySQL 3306 端口未监听，请确认 MySQL 服务已启动。'
    exit 1
}
Write-Ok 'MySQL 已在 3306 运行'

# ---------------------------------------------------------------- 5. Redis
Write-Step '检查 Redis'
if (-not (Test-Port 6379)) {
    $redisService = Get-Service -Name 'Memurai*', 'Redis*' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($redisService) {
        Write-Host "[*] 启动服务 $($redisService.Name) ..."
        Start-Service $redisService.Name
        Start-Sleep -Seconds 2
    }
}
if (-not (Test-Port 6379)) {
    Write-Warn 'Redis 未运行，登录会失败。二选一安装后重新运行本脚本：'
    Write-Warn '  Memurai（推荐，可注册为 Windows 服务）：https://www.memurai.com/get-memurai'
    Write-Warn '  Redis for Windows：https://github.com/tporadowski/redis/releases （解压后双击 redis-server.exe）'
    Start-Process 'https://www.memurai.com/get-memurai'
    exit 1
}
Write-Ok 'Redis 已在 6379 运行'

# ---------------------------------------------------------------- 6. 初始化数据库
Write-Step '初始化数据库 teacher_photo'
if (-not $DbPassword) {
    $secure = Read-Host '请输入本机 MySQL root 密码（若按向导默认设置就是 root）' -AsSecureString
    $DbPassword = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
        [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
}

$tableCount = & $mysql -uroot ("-p" + $DbPassword) -N -B `
    -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='teacher_photo' AND table_name='t_teacher';" 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Warn 'MySQL 登录失败，请确认 root 密码是否正确（可在安装向导处重置）。'
    exit 1
}
if ([int]$tableCount -eq 0) {
    Write-Host '[*] 首次部署，执行 backend\sql\schema.sql ...'
    Push-Location (Join-Path $backendDir 'sql')
    try {
        & $mysql -uroot ("-p" + $DbPassword) --default-character-set=utf8mb4 -e 'source schema.sql'
        if ($LASTEXITCODE -ne 0) { throw '建库脚本执行失败' }
    } finally {
        Pop-Location
    }
    Write-Ok '数据库初始化完成（含演示数据）'
} else {
    Write-Ok '数据库已存在，跳过初始化'
}

# ---------------------------------------------------------------- 7. 打包后端
Write-Step '打包后端（首次需下载依赖，耐心等待）'
Push-Location $backendDir
try {
    & $mvn -B clean package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw '后端打包失败，请查看上方 Maven 报错' }
} finally {
    Pop-Location
}
$jarName = 'teacher-photo-backend-1.0.0.jar'
if (-not (Test-Path (Join-Path $backendDir "target\$jarName"))) {
    $jarName = (Get-ChildItem (Join-Path $backendDir 'target\*.jar') | Select-Object -First 1).Name
}
Write-Ok "后端包：$jarName"

# ---------------------------------------------------------------- 8. 启动后端
Write-Step '启动后端（端口 8080）'
if (Test-Port $backPort) {
    Write-Ok '8080 已在运行，跳过后端启动'
} else {
    $env:SPRING_DATASOURCE_PASSWORD = $DbPassword
    Start-Process -FilePath (Join-Path $javaHome 'bin\java.exe') `
        -ArgumentList @('-jar', $jarName) `
        -WorkingDirectory $backendDir
    if (-not (Wait-Port $backPort 120)) {
        Write-Warn '后端 120 秒内未启动成功，看新开窗口里的报错；常见原因是 MySQL 密码与配置不一致。'
        exit 1
    }
    Write-Ok '后端已启动'
}

# ---------------------------------------------------------------- 9. 启动前端
Write-Step '准备前端（端口 5173）'
if (-not (Test-Path (Join-Path $root 'node_modules'))) {
    Write-Host '[*] 安装前端依赖 ...'
    Push-Location $root
    try {
        & npm install --no-audit --no-fund
        if ($LASTEXITCODE -ne 0) { throw 'npm install 失败' }
    } finally {
        Pop-Location
    }
}
if (-not (Test-Port $frontPort)) {
    Start-Process -FilePath 'powershell.exe' `
        -ArgumentList @('-NoExit', '-Command', 'npm run dev') `
        -WorkingDirectory $root
    if (-not (Wait-Port $frontPort 90)) {
        Write-Warn '前端 90 秒内未启动成功，看新开窗口里的报错。'
        exit 1
    }
}
Write-Ok '前端已启动'

# ---------------------------------------------------------------- 完成
Write-Host ''
Write-Host '==============================================' -ForegroundColor Green
Write-Host ' 部署完成，浏览器访问：http://localhost:5173' -ForegroundColor Green
Write-Host '==============================================' -ForegroundColor Green
Write-Host ' 演示账号：'
Write-Host '   校级管理者  satc_cj7x3 / Cjj6#Sc9!Hx'
Write-Host '   部门管理者  dept01 / 123456'
Write-Host '   青年教师    teacher01 / 123456'
Write-Host ''
Write-Host ' 后端日志在单独弹出的窗口，关闭该窗口即停止后端。'
Write-Host ' 日常再次启动只需运行：.\deploy\windows\start.ps1'
Start-Process 'http://localhost:5173'
