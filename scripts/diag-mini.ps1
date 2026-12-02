$root = 'D:\coding\github_self\card_learn\card-mini'

$emojiPattern = '\uD83C[\uDF00-\uDFFF]|\uD83D[\uDC00-\uDEFF]|\uD83E[\uDD00-\uDDFF]|\u2699|\u26A0|\u2705|\u274C|\u2714|\u2716|\u2728|\u2B50|\u2764|\u270F|\u2611|\u2610|\u25B6|\u25C0'
Write-Output '--- EMOJI HITS ---'
Get-ChildItem $root -Recurse -Filter '*.wxml' | ForEach-Object {
    $f = $_
    $tx = Get-Content $f.FullName -Raw -Encoding UTF8
    $ms = [regex]::Matches($tx, $emojiPattern)
    if ($ms.Count -gt 0) {
        foreach ($m in $ms) {
            $codes = ([int[]][char[]]$m.Value) -join ','
            Write-Output ("FILE=" + $f.Name + " IDX=" + $m.Index + " CODES=" + $codes)
        }
    }
}

Write-Output '--- TABBAR HANDLERS ---'
$handlerRe = '(?:bind|catch)(?:tap|longpress|longtap|input|change|confirm|focus|blur|submit|reset|scroll|scrolltolower|scrolltoupper|touchstart|touchmove|touchend|touchcancel|load|error|columnchange|linechange|play|pause|ended|timeupdate|waiting|progress|update|ready|begindrag|tapdrag|drag|dragend)\s*=\s*"([^"{}]+)"'
$w = Join-Path $root 'custom-tab-bar\index.wxml'
$tx = Get-Content $w -Raw -Encoding UTF8
$ms = [regex]::Matches($tx, $handlerRe)
Write-Output ("TABBAR MATCH COUNT=" + $ms.Count)
foreach ($m in $ms) {
    $fn = $m.Groups[1].Value.Trim()
    $codes = ([int[]][char[]]$fn) -join ','
    Write-Output ("FN LEN=" + $fn.Length + " CODES=" + $codes)
}
$js = Get-Content (Join-Path $root 'custom-tab-bar\index.js') -Raw -Encoding UTF8
Write-Output ("JS CONTAINS switchTab = " + ($js -match 'switchTab'))
Write-Output ("REGEX TEST = " + ($js -match '(?m)(?:^|[\s,{])switchTab\s*(?:\(|:)'))

Write-Output '--- ALL WXML HANDLER VALUES THAT FAIL JS CHECK ---'
$wxmlFiles = Get-ChildItem $root -Recurse -Filter '*.wxml' | Where-Object { $_.FullName -match '\\pages\\|\\custom-tab-bar\\|\\components\\' }
foreach ($wf in $wxmlFiles) {
    $jsPath = $wf.FullName -replace '\.wxml$', '.js'
    if (-not (Test-Path $jsPath)) { continue }
    $jt = Get-Content $jsPath -Raw -Encoding UTF8
    $wt = Get-Content $wf.FullName -Raw -Encoding UTF8
    foreach ($m in [regex]::Matches($wt, $handlerRe)) {
        $fn = $m.Groups[1].Value.Trim()
        if (-not $fn) { continue }
        $simple = ($fn -split '\.')[-1]
        $esc = [regex]::Escape($simple)
        if ($jt -notmatch ("(?m)(?:^|[\s,{])" + $esc + "\s*(?:\(|:)")) {
            $codes = ([int[]][char[]]$simple) -join ','
            Write-Output ("FILE=" + $wf.Name + " FN=[" + $fn + "] SIMPLE LEN=" + $simple.Length + " CODES=" + $codes)
        }
    }
}
Write-Output '--- DIAG DONE ---'
