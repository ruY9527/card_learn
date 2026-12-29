# ============================================================================
# Card Learn 本地调试一键启动脚本（后端 + 前端，当前窗口运行，不弹新窗口）
# 用法：在仓库根目录运行 .\start-all.ps1，或直接双击 start-all.bat
# 效果：检查 MySQL8 / Redis -> 在当前终端并行启动后端 (18080) 与前端 (3000)
# 停止：在当前窗口按 Ctrl+C 即可同时停止后端与前端进程树
# ============================================================================

$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$BackendDir = Join-Path $RootDir "card-learn-boot"
$WebDir = Join-Path $RootDir "card-ui"

Write-Host ""
Write-Host "=================================================" -ForegroundColor Cyan
Write-Host "   Card Learn 本地调试一键启动（单窗口模式）" -ForegroundColor Cyan
Write-Host "=================================================" -ForegroundColor Cyan
Write-Host ""

# 1. 检查本地 MySQL8 服务
$mysqlSvc = Get-Service -Name "MySQL8" -ErrorAction SilentlyContinue
if ($null -ne $mysqlSvc) {
    if ($mysqlSvc.Status -ne "Running") {
        Write-Host "[INFO] MySQL8 服务未运行，正在启动..." -ForegroundColor Yellow
        Start-Service -Name "MySQL8"
        Write-Host "[OK]   MySQL8 服务已启动" -ForegroundColor Green
    } else {
        Write-Host "[OK]   MySQL8 服务运行中 (127.0.0.1:3306)" -ForegroundColor Green
    }
} else {
    Write-Host "[WARN] 未检测到名为 MySQL8 的 Windows 服务，请确认 MySQL 已在 3306 端口启动" -ForegroundColor Yellow
}

# 2. 检查 Redis 6379 端口（如存在 Redis Windows 服务且未运行，自动尝试启动）
$redisSvc = Get-Service -Name "Redis" -ErrorAction SilentlyContinue
if ($null -ne $redisSvc -and $redisSvc.Status -ne "Running") {
    Write-Host "[INFO] Redis 服务未运行，正在启动..." -ForegroundColor Yellow
    Start-Service -Name "Redis" -ErrorAction SilentlyContinue
}
$redisListening = $false
$tcp = New-Object System.Net.Sockets.TcpClient
try {
    $iar = $tcp.BeginConnect("127.0.0.1", 6379, $null, $null)
    if ($iar.AsyncWaitHandle.WaitOne(500, $false)) {
        $tcp.EndConnect($iar)
        $redisListening = $true
    }
} catch {
    $redisListening = $false
} finally {
    $tcp.Close()
}
if ($redisListening) {
    Write-Host "[OK]   Redis 端口 6379 已就绪" -ForegroundColor Green
} else {
    Write-Host "[WARN] 未检测到本地 Redis (127.0.0.1:6379)，如后端报 Redis 连接错误请先启动 Redis" -ForegroundColor Yellow
}

# 3. 解析本地 JDK / Maven 路径（避免被 JDeck 等 PATH 垫片拦截）
$mvnExe = "mvn"
if ($env:MAVEN_HOME -and (Test-Path (Join-Path $env:MAVEN_HOME "bin\mvn.cmd"))) {
    $mvnExe = Join-Path $env:MAVEN_HOME "bin\mvn.cmd"
} elseif (Test-Path "D:\software_env\maven\apache-maven-3.9.16\bin\mvn.cmd") {
    $mvnExe = "D:\software_env\maven\apache-maven-3.9.16\bin\mvn.cmd"
}

if (-not $env:JAVA_HOME -and (Test-Path "D:\software_env\jdk21\bin\java.exe")) {
    $env:JAVA_HOME = "D:\software_env\jdk21"
}

Write-Host "[INFO] 使用 Maven: $mvnExe" -ForegroundColor DarkGray
if ($env:JAVA_HOME) {
    Write-Host "[INFO] 使用 JAVA_HOME: $env:JAVA_HOME" -ForegroundColor DarkGray
}

Write-Host ""
Write-Host "访问地址：" -ForegroundColor Cyan
Write-Host "  - Web 学习端 / 管理后台 : http://localhost:3000"
Write-Host "  - 后端 API 服务         : http://localhost:18080"
Write-Host "  - Knife4j 接口文档      : http://localhost:18080/doc.html"
Write-Host "  - 默认管理员账号        : admin / admin123"
Write-Host ""
Write-Host "提示：前后端日志将直接输出在当前窗口，按 Ctrl+C 可同时停止两个服务。" -ForegroundColor DarkGray
Write-Host ""

$backendProc = $null
$webProc = $null

function Stop-ProcessTree {
    param(
        [System.Diagnostics.Process]$Process,
        [string]$Label
    )
    if ($null -ne $Process -and -not $Process.HasExited) {
        Write-Host "[INFO] 正在停止 $Label (PID: $($Process.Id))..." -ForegroundColor Yellow
        & taskkill.exe /PID $Process.Id /T /F 2>&1 | Out-Null
    }
}

try {
    # 4. 在当前窗口启动后端 (card-learn-boot)
    Write-Host "[INFO] 启动后端 (card-learn-boot -> http://localhost:18080)..." -ForegroundColor Cyan
    $backendProc = Start-Process -FilePath "cmd.exe" `
        -ArgumentList "/c", "`"$mvnExe`" spring-boot:run" `
        -WorkingDirectory $BackendDir `
        -NoNewWindow `
        -PassThru

    # 5. 在当前窗口启动前端 (card-ui)
    Write-Host "[INFO] 启动前端 (card-ui -> http://localhost:3000)..." -ForegroundColor Cyan
    $webProc = Start-Process -FilePath "cmd.exe" `
        -ArgumentList "/c", "npm run dev" `
        -WorkingDirectory $WebDir `
        -NoNewWindow `
        -PassThru

    # 6. 保持当前窗口运行，监听子进程状态，Ctrl+C 时进入 finally 清理
    while (-not $backendProc.HasExited -or -not $webProc.HasExited) {
        Start-Sleep -Milliseconds 500
    }
}
finally {
    Write-Host ""
    Stop-ProcessTree -Process $webProc -Label "前端 (card-ui)"
    Stop-ProcessTree -Process $backendProc -Label "后端 (card-learn-boot)"
    Write-Host "[OK]   前后端服务已全部停止。" -ForegroundColor Green
}
