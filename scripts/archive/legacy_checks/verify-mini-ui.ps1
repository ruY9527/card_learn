# scripts/verify-mini-ui.ps1 —— card-mini UI 重构静态验收（计划第五章 5 项检查）
# 用法: powershell -NoProfile -ExecutionPolicy Bypass -File scripts\verify-mini-ui.ps1

$ErrorActionPreference = 'Stop'
$root = Join-Path (Split-Path -Parent $PSScriptRoot) 'card-mini'
if (-not (Test-Path $root)) { Write-Host "ROOT NOT FOUND: $root"; exit 2 }

$fail = 0

function Show-Result($label, $hits) {
    $n = @($hits).Count
    if ($n -eq 0) {
        Write-Host ("  OK    {0}: 0" -f $label) -ForegroundColor Green
    } else {
        Write-Host ("  FAIL  {0}: {1}" -f $label, $n) -ForegroundColor Red
        @($hits) | Select-Object -First 40 | ForEach-Object {
            Write-Host ("        {0}" -f $_) -ForegroundColor Red
        }
        $script:fail++
    }
}

# ------------------------------------------------------------------
Write-Host '=== 1. 旧主色 / 旧紫蓝渐变残留 (#409EFF / #667eea / #764ba2 / #43e97b) ==='
$oldColors = Get-ChildItem $root -Recurse -Include '*.wxss', '*.wxml', '*.json', '*.js' |
    Where-Object { $_.FullName -notmatch '\\node_modules\\' } |
    Select-String -Pattern '#409EFF|#667eea|#764ba2|#43e97b' -CaseSensitive:$false |
    ForEach-Object { "$($_.Path.Substring($root.Length + 1)):$($_.LineNumber)  $($_.Line.Trim())" }
Show-Result 'old color leftovers' $oldColors

# ------------------------------------------------------------------
Write-Host '=== 2. 底部安全区适配覆盖 (safe-area-inset-bottom) ==='
$safeFiles = Get-ChildItem $root -Recurse -Filter '*.wxss' |
    Select-String -Pattern 'safe-area-inset-bottom' -List |
    ForEach-Object { $_.Path.Substring($root.Length + 1) }
Write-Host ("  files with safe-area: {0}" -f (@($safeFiles) -join ', '))

# 必须覆盖的文件 / 页面
$required = @(
    'custom-tab-bar\index.wxss',
    'pages\index\index.wxss',
    'pages\profile\profile.wxss',
    'pages\card\card.wxss',
    'pages\study\study.wxss',
    'pages\add-card\add-card.wxss',
    'pages\feedback\feedback.wxss'
)
$missingSafe = @()
foreach ($rel in $required) {
    $p = Join-Path $root $rel
    if (-not (Test-Path $p)) { $missingSafe += "$rel (file missing)"; continue }
    if (-not ((Get-Content $p -Raw) -match 'safe-area-inset-bottom')) { $missingSafe += $rel }
}
Show-Result 'missing safe-area coverage' $missingSafe

# ------------------------------------------------------------------
Write-Host '=== 3. WXML 中 UI Emoji 残留 ==='
$emojiPattern = '\uD83C[\uDF00-\uDFFF]|\uD83D[\uDC00-\uDEFF]|\uD83E[\uDD00-\uDDFF]|\u2699|\u26A0|\u2705|\u274C|\u2714|\u2716|\u2728|\u2B50|\u2764|\u270F|\u2611|\u2610|\u25B6|\u25C0'
$emojiHits = Get-ChildItem $root -Recurse -Filter '*.wxml' |
    Select-String -Pattern $emojiPattern |
    ForEach-Object { "$($_.Path.Substring($root.Length + 1)):$($_.LineNumber)  $($_.Line.Trim())" }
Show-Result 'UI emoji in wxml' $emojiHits

# ------------------------------------------------------------------
Write-Host '=== 4. WXML 事件绑定在对应 JS 中是否存在 ==='
$handlerRe = '(?:bind|catch)(?:tap|longpress|longtap|input|change|confirm|focus|blur|submit|reset|scroll|scrolltolower|scrolltoupper|touchstart|touchmove|touchend|touchcancel|load|error|columnchange|linechange|play|pause|ended|timeupdate|waiting|progress|update|ready|begindrag|tapdrag|drag|dragend)\s*=\s*"([^"{}]+)"'
$missingHandlers = @()
$wxmlFiles = Get-ChildItem $root -Recurse -Filter '*.wxml' |
    Where-Object { $_.FullName -match '\\pages\\|\\custom-tab-bar\\|\\components\\' }

foreach ($w in $wxmlFiles) {
    $js = $w.FullName -replace '\.wxml$', '.js'
    if (-not (Test-Path $js)) { continue }
    $jsText = Get-Content $js -Raw -Encoding UTF8
    $wxmlText = Get-Content $w.FullName -Raw -Encoding UTF8

    $found = [regex]::Matches($wxmlText, $handlerRe)
    foreach ($m in $found) {
        $fn = $m.Groups[1].Value.Trim()
        if (-not $fn) { continue }
        # 支持 obj.method 形式的绑定（如 wx: 内部方法）
        $simple = ($fn -split '\.')[-1]
        if ($jsText -notmatch ("(?m)(?:^|[\s,{])" + [regex]::Escape($simple) + "\s*(?:\(|:)")) {
            $rel = $w.FullName.Substring($root.Length + 1)
            $missingHandlers += "$rel -> $simple"
        }
    }
}
Show-Result 'MISSING HANDLER' $missingHandlers

# ------------------------------------------------------------------
Write-Host '=== 5. JSON 文件语法校验 ==='
$badJson = @()
Get-ChildItem $root -Recurse -Filter '*.json' |
    Where-Object { $_.FullName -notmatch '\\node_modules\\' } |
    ForEach-Object {
        try {
            Get-Content $_.FullName -Raw -Encoding UTF8 | ConvertFrom-Json | Out-Null
        } catch {
            $badJson += "$($_.FullName.Substring($root.Length + 1)) -> $($_.Exception.Message)"
        }
    }
Show-Result 'INVALID JSON' $badJson

# ------------------------------------------------------------------
Write-Host ''
if ($fail -eq 0) {
    Write-Host 'RESULT: ALL CHECKS PASSED' -ForegroundColor Green
    exit 0
} else {
    Write-Host ("RESULT: {0} CHECK GROUP(S) FAILED" -f $fail) -ForegroundColor Red
    exit 1
}
