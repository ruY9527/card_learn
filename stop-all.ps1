# ============================================================================
# Card Learn 本地调试一键停止脚本（关闭后台运行的后端 + 前端进程树）
#
# 用法：
#   .\stop-all.ps1               # 停止后台后端 (18080) 与前端 (3000)
#   .\stop-all.ps1 -BackendOnly  # 仅停止后端
#   .\stop-all.ps1 -WebOnly      # 仅停止前端
#   或直接双击 stop-all.bat
#
# 说明：
#   - 优先根据 logs\*.pid 终止完整进程树（递归子进程后序清理），再按端口兜底清理残留进程
#   - 不会停止系统级 MySQL8 / Redis 服务
# ============================================================================

[CmdletBinding()]
param(
    [switch]$BackendOnly,
    [switch]$WebOnly
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$RootDir        = Split-Path -Parent $MyInvocation.MyCommand.Path
$LogDir         = Join-Path $RootDir "logs"
$BackendPidFile = Join-Path $LogDir "backend-dev.pid"
$WebPidFile     = Join-Path $LogDir "web-dev.pid"
$BackendPort    = 18080
$WebPort        = 3000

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

if (-not ("CardLearn.ProcessTreeHelper" -as [type])) {
    Add-Type -TypeDefinition @"
using System;
using System.Collections.Generic;
using System.Runtime.InteropServices;

namespace CardLearn {
    public static class ProcessTreeHelper {
        [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Auto)]
        private struct PROCESSENTRY32 {
            public uint dwSize;
            public uint cntUsage;
            public uint th32ProcessID;
            public IntPtr th32DefaultHeapID;
            public uint th32ModuleID;
            public uint cntThreads;
            public uint th32ParentProcessID;
            public int pcPriClassBase;
            public uint dwFlags;
            [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 260)]
            public string szExeFile;
        }

        [DllImport("kernel32.dll", SetLastError = true)]
        private static extern IntPtr CreateToolhelp32Snapshot(uint dwFlags, uint th32ProcessID);

        [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Auto)]
        private static extern bool Process32First(IntPtr hSnapshot, ref PROCESSENTRY32 lppe);

        [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Auto)]
        private static extern bool Process32Next(IntPtr hSnapshot, ref PROCESSENTRY32 lppe);

        [DllImport("kernel32.dll", SetLastError = true)]
        private static extern bool CloseHandle(IntPtr hObject);

        public static int[] GetDescendantPidsPostOrder(int rootPid) {
            var children = new Dictionary<int, List<int>>();
            IntPtr snap = CreateToolhelp32Snapshot(0x00000002, 0);
            if (snap == IntPtr.Zero || snap == new IntPtr(-1)) return new int[] { rootPid };
            try {
                var entry = new PROCESSENTRY32 { dwSize = (uint)Marshal.SizeOf(typeof(PROCESSENTRY32)) };
                if (Process32First(snap, ref entry)) {
                    do {
                        int pid = (int)entry.th32ProcessID;
                        int ppid = (int)entry.th32ParentProcessID;
                        if (!children.ContainsKey(ppid)) children[ppid] = new List<int>();
                        children[ppid].Add(pid);
                    } while (Process32Next(snap, ref entry));
                }
            } finally {
                CloseHandle(snap);
            }

            var result = new List<int>();
            var visited = new HashSet<int>();
            Action<int> dfs = null;
            dfs = (int p) => {
                if (!visited.Add(p)) return;
                if (children.ContainsKey(p)) {
                    foreach (int c in children[p]) dfs(c);
                }
                result.Add(p);
            };
            dfs(rootPid);
            return result.ToArray();
        }
    }
}
"@
}

function Stop-PidTree {
    param(
        [int]$ProcessId,
        [string]$Label
    )
    $proc = Get-Process -Id $ProcessId -ErrorAction SilentlyContinue
    if ($null -eq $proc -or $proc.HasExited) {
        return $false
    }
    $treePids = [CardLearn.ProcessTreeHelper]::GetDescendantPidsPostOrder($ProcessId)
    Write-Host "[INFO] 正在停止 $Label (PID: $ProcessId, 进程: $($proc.ProcessName), 进程树共 $($treePids.Length) 个进程)..." -ForegroundColor Yellow
    foreach ($p in $treePids) {
        if ($p -eq $PID) { continue }
        Stop-Process -Id $p -Force -ErrorAction SilentlyContinue
    }
    return $true
}

function Stop-DevService {
    param(
        [string]$Label,
        [string]$PidFile,
        [int]$Port,
        [string[]]$ExpectedProcessNames
    )

    $stoppedAny = $false

    # 1. 按 PID 文件停止完整进程树
    if (Test-Path $PidFile) {
        $raw = (Get-Content -Path $PidFile -ErrorAction SilentlyContinue | Out-String).Trim()
        if ($raw -match '^\d+$') {
            $recPid = [int]$raw
            if (Stop-PidTree -ProcessId $recPid -Label "$Label (PID 文件)") {
                $stoppedAny = $true
            }
        }
        Remove-Item -Path $PidFile -Force -ErrorAction SilentlyContinue
    }

    # 等待子进程释放端口
    if ($stoppedAny) {
        Start-Sleep -Milliseconds 400
    }

    # 2. 按端口兜底检查是否有孤儿/脱离父进程的监听进程
    $remainingPids = @(Get-ListeningPidsByPort -Port $Port)
    foreach ($p in $remainingPids) {
        $proc = Get-Process -Id $p -ErrorAction SilentlyContinue
        if ($null -eq $proc) { continue }
        $pname = $proc.ProcessName.ToLowerInvariant()
        if ($ExpectedProcessNames -contains $pname) {
            if (Stop-PidTree -ProcessId $p -Label "$Label (端口 $Port 残留)") {
                $stoppedAny = $true
            }
        } else {
            Write-Host "[WARN] 端口 $Port 当前被非预期进程占用 ($($proc.ProcessName), PID: $p)，未强制终止，请手动确认。" -ForegroundColor Yellow
        }
    }

    # 3. 确认端口释放状态（最长等待 3 秒）
    $deadline = (Get-Date).AddSeconds(3)
    while ((Get-Date) -lt $deadline) {
        $still = @(Get-ListeningPidsByPort -Port $Port)
        if ($still.Count -eq 0) { break }
        Start-Sleep -Milliseconds 250
    }

    $after = @(Get-ListeningPidsByPort -Port $Port)
    if ($after.Count -eq 0) {
        if ($stoppedAny) {
            Write-Host "[OK]   $Label 已停止，端口 $Port 已释放" -ForegroundColor Green
        } else {
            Write-Host "[INFO] $Label 未在运行 (端口 $Port 空闲)" -ForegroundColor DarkGray
        }
    } else {
        Write-Host "[WARN] 端口 $Port 仍有监听进程 (PID: $($after -join ', '))，请手动检查" -ForegroundColor Yellow
    }
}

Write-Host ""
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "   Card Learn 一键停止后台服务" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host ""

$stopWeb     = -not $BackendOnly
$stopBackend = -not $WebOnly

if ($stopWeb) {
    Stop-DevService -Label "前端 (card-ui)" -PidFile $WebPidFile -Port $WebPort -ExpectedProcessNames @("node", "cmd", "esbuild")
}

if ($stopBackend) {
    Stop-DevService -Label "后端 (card-learn-boot)" -PidFile $BackendPidFile -Port $BackendPort -ExpectedProcessNames @("java", "javaw", "cmd")
}

Write-Host ""
Write-Host "[OK]   停止流程执行完毕（MySQL8 / Redis 服务保持运行）。" -ForegroundColor Green
Write-Host ""
