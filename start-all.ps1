# ============================================================================
# Card Learn 本地调试一键启动脚本（前后端独立后台运行 + 单窗口实时合并日志）
#
# 用法：
#   .\start-all.ps1              # 后台启动前后端，并在当前窗口实时合并输出双方日志
#   .\start-all.ps1 -Restart     # 先停止已有前后端进程，再重新后台启动并查看日志
#   .\start-all.ps1 -LogsOnly    # 不重启服务，仅重新接入实时日志查看
#   .\start-all.ps1 -NoLogs      # 仅后台启动服务后立即返回，不阻塞看日志
#   .\start-all.ps1 -Split       # 使用 Windows Terminal 单窗口左右分屏查看日志
#   或直接双击 start-all.bat
#
# 退出与停止：
#   - 按 Ctrl+C、按 Q 或直接关闭日志窗口：仅退出日志查看，前后端继续在后台运行
#   - 需要关闭服务时：运行 .\stop-all.ps1 或双击 stop-all.bat
# ============================================================================

[CmdletBinding()]
param(
    [switch]$Restart,
    [switch]$NoLogs,
    [switch]$LogsOnly,
    [switch]$Split
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$RootDir        = Split-Path -Parent $MyInvocation.MyCommand.Path
$BackendDir     = Join-Path $RootDir "card-learn-boot"
$WebDir         = Join-Path $RootDir "card-ui"
$LogDir         = Join-Path $RootDir "logs"
$BackendPidFile = Join-Path $LogDir "backend-dev.pid"
$WebPidFile     = Join-Path $LogDir "web-dev.pid"
$BackendLogFile = Join-Path $LogDir "backend-dev.log"
$WebLogFile     = Join-Path $LogDir "web-dev.log"
$StopScript     = Join-Path $RootDir "stop-all.ps1"

$BackendPort    = 18080
$WebPort        = 3000

$Utf8NoBom      = New-Object System.Text.UTF8Encoding($false)
$AnsiPattern    = [regex]'\x1b\[[0-9;?]*[a-zA-Z]'

if (-not (Test-Path $LogDir)) {
    New-Item -ItemType Directory -Path $LogDir -Force | Out-Null
}

# ==================== 工具函数 ====================

function Get-ListeningPidsByPort {
    param([int]$Port)
    $pids = New-Object System.Collections.Generic.HashSet[int]
    try {
        $conns = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction Stop
        foreach ($c in $conns) {
            if ($c.OwningProcess -gt 0) { [void]$pids.Add([int]$c.OwningProcess) }
        }
    } catch {
        # Fallback to netstat
    }
    if ($pids.Count -eq 0) {
        $lines = & netstat.exe -ano 2>$null
        foreach ($line in $lines) {
            if ($line -match "^\s*TCP\s+\S+:${Port}\s+\S+\s+LISTENING\s+(\d+)\s*$") {
                $p = [int]$Matches[1]
                if ($p -gt 0) { [void]$pids.Add($p) }
            }
        }
    }
    return @($pids)
}

function Get-AliveRecordedPid {
    param([string]$PidFile)
    if (-not (Test-Path $PidFile)) { return $null }
    $raw = (Get-Content -Path $PidFile -ErrorAction SilentlyContinue | Out-String).Trim()
    if ($raw -notmatch '^\d+$') {
        Remove-Item -Path $PidFile -Force -ErrorAction SilentlyContinue
        return $null
    }
    $pidVal = [int]$raw
    $proc = Get-Process -Id $pidVal -ErrorAction SilentlyContinue
    if ($null -ne $proc -and -not $proc.HasExited) {
        return $pidVal
    }
    Remove-Item -Path $PidFile -Force -ErrorAction SilentlyContinue
    return $null
}

function Get-ServiceStatus {
    param(
        [string]$PidFile,
        [int]$Port
    )
    $recPid = Get-AliveRecordedPid -PidFile $PidFile
    if ($null -ne $recPid) {
        return @{ Running = $true; Pid = $recPid; Source = "pid" }
    }
    $portPids = @(Get-ListeningPidsByPort -Port $Port)
    if ($portPids.Count -gt 0) {
        return @{ Running = $true; Pid = $portPids[0]; Source = "port" }
    }
    return @{ Running = $false; Pid = $null; Source = "none" }
}

function Initialize-EmptyLog {
    param([string]$Path)
    [System.IO.File]::WriteAllText($Path, "", $Utf8NoBom)
}

function Start-DetachedCommand {
    param(
        [string]$Command,
        [string]$WorkingDirectory,
        [string]$LogFile,
        [string]$PidFile
    )
    Initialize-EmptyLog -Path $LogFile
    # /d 禁用 AutoRun；/s 剥离最外层引号并原样保留内部引号；WindowStyle Hidden 独立隐藏控制台，与当前窗口解耦
    $cmdLine = "/d /s /c `"chcp 65001 >nul & $Command >> `"$LogFile`" 2>&1`""
    $proc = Start-Process -FilePath "cmd.exe" `
        -ArgumentList $cmdLine `
        -WorkingDirectory $WorkingDirectory `
        -WindowStyle Hidden `
        -PassThru
    [System.IO.File]::WriteAllText($PidFile, "$($proc.Id)", $Utf8NoBom)
    return $proc
}

function New-LogTailState {
    param(
        [string]$Path,
        [string]$Tag,
        [ConsoleColor]$TagColor,
        [bool]$StartFromTail
    )
    if (-not (Test-Path $Path)) {
        Initialize-EmptyLog -Path $Path
    }
    $fs = New-Object System.IO.FileStream(
        $Path,
        [System.IO.FileMode]::Open,
        [System.IO.FileAccess]::Read,
        ([System.IO.FileShare]::ReadWrite -bor [System.IO.FileShare]::Delete)
    )
    $utf8Safe = New-Object System.Text.UTF8Encoding($false, $false)
    $sr = New-Object System.IO.StreamReader($fs, $utf8Safe, $true, 4096)

    if ($StartFromTail -and $fs.Length -gt 8192) {
        [void]$fs.Seek(-8192, [System.IO.SeekOrigin]::End)
        $sr.DiscardBufferedData()
        [void]$sr.ReadLine()
    }

    return @{
        Path       = $Path
        Tag        = $Tag
        TagColor   = $TagColor
        Stream     = $fs
        Reader     = $sr
        Pending    = ""
        LastLength = $fs.Length
        CharBuf    = New-Object char[] 4096
    }
}

function Read-NewLogLines {
    param([hashtable]$State)
    $lines = New-Object System.Collections.Generic.List[string]
    $fs = $State.Stream
    $sr = $State.Reader

    if ($fs.Length -lt $State.LastLength) {
        [void]$fs.Seek(0, [System.IO.SeekOrigin]::Begin)
        $sr.DiscardBufferedData()
        $State.Pending = ""
    }
    $State.LastLength = $fs.Length

    while ($true) {
        $count = $sr.Read($State.CharBuf, 0, $State.CharBuf.Length)
        if ($count -le 0) { break }
        $chunk = New-Object string($State.CharBuf, 0, $count)
        $State.Pending += $chunk
        if ($State.Pending.Contains("`n")) {
            $parts = $State.Pending.Split("`n")
            for ($i = 0; $i -lt ($parts.Length - 1); $i++) {
                $lines.Add($parts[$i].TrimEnd("`r"))
            }
            $State.Pending = $parts[$parts.Length - 1]
        }
    }
    return $lines
}

function Write-TaggedLogLine {
    param(
        [string]$Tag,
        [ConsoleColor]$TagColor,
        [string]$Line
    )
    $clean = $AnsiPattern.Replace($Line, "")
    $msgColor = [ConsoleColor]::Gray
    if ($Tag -eq "[WEB]    ") {
        if ($clean -match '(?i)\b(error|failed|ERR!)\b') {
            $msgColor = [ConsoleColor]::Red
        } elseif ($clean -match '(?i)\bwarn(ing)?\b') {
            $msgColor = [ConsoleColor]::Yellow
        } elseif ($clean -match 'Local:\s+http') {
            $msgColor = [ConsoleColor]::Cyan
        } else {
            $msgColor = [ConsoleColor]::White
        }
    } else {
        if ($clean -match '\b(ERROR|Exception|Caused by:|APPLICATION FAILED TO START)\b') {
            $msgColor = [ConsoleColor]::Red
        } elseif ($clean -match '\bWARN\b') {
            $msgColor = [ConsoleColor]::Yellow
        } elseif ($clean -match 'Started .+ in [0-9.]+ seconds') {
            $msgColor = [ConsoleColor]::Green
        }
    }

    Write-Host -NoNewline "$Tag " -ForegroundColor $TagColor
    Write-Host $clean -ForegroundColor $msgColor
}

function Open-SplitLogWindow {
    $wtCmd = Get-Command "wt.exe" -ErrorAction SilentlyContinue
    if ($null -eq $wtCmd) {
        Write-Host "[WARN] 未检测到 Windows Terminal (wt.exe)，自动回退到当前窗口合并日志模式。" -ForegroundColor Yellow
        return $false
    }

    $beEsc = $BackendLogFile.Replace("'", "''")
    $feEsc = $WebLogFile.Replace("'", "''")
    $bePs  = "[Console]::OutputEncoding=[Text.Encoding]::UTF8; Write-Host '=== 后端日志 (18080) | 关闭窗口不影响后台服务 ===' -ForegroundColor Cyan; Get-Content -Path '$beEsc' -Encoding UTF8 -Tail 60 -Wait"
    $fePs  = "[Console]::OutputEncoding=[Text.Encoding]::UTF8; Write-Host '=== 前端日志 (3000) | 关闭窗口不影响后台服务 ===' -ForegroundColor Green; Get-Content -Path '$feEsc' -Encoding UTF8 -Tail 60 -Wait"

    & wt.exe -w 0 new-tab --title "Card Learn 实时日志" powershell -NoProfile -Command $bePs `; split-pane -V powershell -NoProfile -Command $fePs
    Write-Host "[OK]   已在 Windows Terminal 单窗口左右分屏打开前后端实时日志。" -ForegroundColor Green
    Write-Host "[INFO] 关闭日志窗口不会停止后台服务；如需停止，请运行 .\stop-all.ps1 或双击 stop-all.bat" -ForegroundColor DarkGray
    return $true
}

# ==================== 主流程 ====================

Write-Host ""
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "   Card Learn 一键启动（后台独立运行 + 单窗口实时日志）" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host ""

$backendStartedNow = $false
$webStartedNow     = $false
$backendProc       = $null
$webProc           = $null

if (-not $LogsOnly) {
    # 0. 可选：强制重启时先调用停止脚本
    if ($Restart) {
        if (Test-Path $StopScript) {
            Write-Host "[INFO] 检测到 -Restart，正在先停止旧服务..." -ForegroundColor Yellow
            & $StopScript
            Write-Host ""
        } else {
            Write-Host "[WARN] 未找到 $StopScript，将跳过旧进程清理。" -ForegroundColor Yellow
        }
    }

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

    # 2. 检查 Redis 6379 端口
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

    # 4. 后台独立启动后端 (card-learn-boot)
    $beStatus = Get-ServiceStatus -PidFile $BackendPidFile -Port $BackendPort
    if ($beStatus.Running) {
        Write-Host "[OK]   后端 (card-learn-boot) 已在后台运行 (PID: $($beStatus.Pid))，跳过重复启动" -ForegroundColor Green
    } else {
        Write-Host "[INFO] 正在后台启动后端 (card-learn-boot -> http://localhost:$BackendPort)..." -ForegroundColor Cyan
        $backendProc = Start-DetachedCommand `
            -Command "`"$mvnExe`" spring-boot:run" `
            -WorkingDirectory $BackendDir `
            -LogFile $BackendLogFile `
            -PidFile $BackendPidFile
        $backendStartedNow = $true
        Write-Host "[OK]   后端已在后台拉起 (Launcher PID: $($backendProc.Id))" -ForegroundColor Green
    }

    # 5. 后台独立启动前端 (card-ui)
    $feStatus = Get-ServiceStatus -PidFile $WebPidFile -Port $WebPort
    if ($feStatus.Running) {
        Write-Host "[OK]   前端 (card-ui) 已在后台运行 (PID: $($feStatus.Pid))，跳过重复启动" -ForegroundColor Green
    } else {
        if (-not (Test-Path (Join-Path $WebDir "node_modules"))) {
            Write-Host "[WARN] 未检测到 card-ui\node_modules，请先在 card-ui 目录执行 npm install" -ForegroundColor Yellow
        }
        Write-Host "[INFO] 正在后台启动前端 (card-ui -> http://localhost:$WebPort)..." -ForegroundColor Cyan
        $webProc = Start-DetachedCommand `
            -Command "npm run dev" `
            -WorkingDirectory $WebDir `
            -LogFile $WebLogFile `
            -PidFile $WebPidFile
        $webStartedNow = $true
        Write-Host "[OK]   前端已在后台拉起 (Launcher PID: $($webProc.Id))" -ForegroundColor Green
    }
}

Write-Host ""
Write-Host "访问地址与日志文件：" -ForegroundColor Cyan
Write-Host "  - Web 学习端 / 管理后台 : http://localhost:$WebPort"
Write-Host "  - 后端 API 服务         : http://localhost:$BackendPort"
Write-Host "  - Knife4j 接口文档      : http://localhost:$BackendPort/doc.html"
Write-Host "  - 默认管理员账号        : admin / admin123"
Write-Host "  - 后端日志              : $BackendLogFile" -ForegroundColor DarkGray
Write-Host "  - 前端日志              : $WebLogFile" -ForegroundColor DarkGray
Write-Host ""

if ($NoLogs) {
    Write-Host "[OK]   前后端已在后台运行（-NoLogs 模式）。" -ForegroundColor Green
    Write-Host "[INFO] 查看实时日志: .\start-all.ps1 -LogsOnly" -ForegroundColor DarkGray
    Write-Host "[INFO] 停止全部服务: .\stop-all.ps1 或双击 stop-all.bat" -ForegroundColor DarkGray
    exit 0
}

if ($Split) {
    if (Open-SplitLogWindow) {
        exit 0
    }
}

# ==================== 单窗口实时合并日志 ====================

Write-Host "----------------------------------------------------------" -ForegroundColor DarkGray
Write-Host "实时日志已开启（[BACKEND]=后端, [WEB]=前端，无需切换窗口）" -ForegroundColor Yellow
Write-Host "提示：按 Ctrl+C 或 Q 仅退出日志查看，前后端继续在后台运行。" -ForegroundColor DarkGray
Write-Host "      停止前后端请运行：.\stop-all.ps1（或双击 stop-all.bat）" -ForegroundColor DarkGray
Write-Host "      分屏模式看日志：.\start-all.ps1 -Split" -ForegroundColor DarkGray
Write-Host "----------------------------------------------------------" -ForegroundColor DarkGray
Write-Host ""

$beState = $null
$feState = $null
$controlCHandled = $false
$beExitWarned = $false
$feExitWarned = $false

try {
    $beState = New-LogTailState -Path $BackendLogFile -Tag "[BACKEND]" -TagColor Cyan  -StartFromTail (-not $backendStartedNow)
    $feState = New-LogTailState -Path $WebLogFile     -Tag "[WEB]    " -TagColor Green -StartFromTail (-not $webStartedNow)

    try {
        if (-not [Console]::IsInputRedirected) {
            [Console]::TreatControlCAsInput = $true
            $controlCHandled = $true
        }
    } catch {
        $controlCHandled = $false
    }

    while ($true) {
        $hadOutput = $false

        foreach ($line in (Read-NewLogLines -State $beState)) {
            Write-TaggedLogLine -Tag $beState.Tag -TagColor $beState.TagColor -Line $line
            $hadOutput = $true
        }
        foreach ($line in (Read-NewLogLines -State $feState)) {
            Write-TaggedLogLine -Tag $feState.Tag -TagColor $feState.TagColor -Line $line
            $hadOutput = $true
        }

        if ($null -ne $backendProc -and -not $beExitWarned -and $backendProc.HasExited) {
            $beExitWarned = $true
            Write-Host "[WARN] 后端启动进程已退出 (ExitCode: $($backendProc.ExitCode))，请检查上方 [BACKEND] 日志。" -ForegroundColor Yellow
        }
        if ($null -ne $webProc -and -not $feExitWarned -and $webProc.HasExited) {
            $feExitWarned = $true
            Write-Host "[WARN] 前端启动进程已退出 (ExitCode: $($webProc.ExitCode))，请检查上方 [WEB] 日志。" -ForegroundColor Yellow
        }

        if ($controlCHandled) {
            try {
                if ([Console]::KeyAvailable) {
                    $key = [Console]::ReadKey($true)
                    $isCtrlC = ($key.Key -eq [ConsoleKey]::C) -and (($key.Modifiers -band [ConsoleModifiers]::Control) -ne 0)
                    $isQuit  = ($key.Key -eq [ConsoleKey]::Q) -and ($key.Modifiers -eq 0)
                    if ($isCtrlC -or $isQuit) {
                        break
                    }
                }
            } catch {
                # 忽略非交互控制台异常
            }
        }

        if (-not $hadOutput) {
            Start-Sleep -Milliseconds 150
        }
    }
}
finally {
    if ($controlCHandled) {
        try { [Console]::TreatControlCAsInput = $false } catch {}
    }
    if ($null -ne $beState) {
        try { $beState.Reader.Dispose() } catch {}
        try { $beState.Stream.Dispose() } catch {}
    }
    if ($null -ne $feState) {
        try { $feState.Reader.Dispose() } catch {}
        try { $feState.Stream.Dispose() } catch {}
    }

    Write-Host ""
    Write-Host "==========================================================" -ForegroundColor DarkGray
    Write-Host "[INFO] 已退出日志查看，前后端服务仍在后台运行。" -ForegroundColor Cyan
    Write-Host "[INFO] 重新看日志: .\start-all.ps1 -LogsOnly" -ForegroundColor DarkGray
    Write-Host "[INFO] 停止服务  : .\stop-all.ps1（或双击 stop-all.bat）" -ForegroundColor DarkGray
    Write-Host "==========================================================" -ForegroundColor DarkGray
}
