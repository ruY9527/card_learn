$root = 'D:\coding\github_self\card_learn\card-mini'
$handlerRe = '(?:bind|catch)(?:tap|longpress|longtap|input|change|confirm|focus|blur|submit|reset|scroll|scrolltolower|scrolltoupper|touchstart|touchmove|touchend|touchcancel|load|error|columnchange|linechange|play|pause|ended|timeupdate|waiting|progress|update|ready|begindrag|tapdrag|drag|dragend)\s*=\s*"([^"{}]+)"'
$w = Get-Item (Join-Path $root 'custom-tab-bar\index.wxml')
$js = $w.FullName -replace '\.wxml$', '.js'
Write-Output ("js path = " + $js)
Write-Output ("exists = " + (Test-Path $js))
$jsText = Get-Content $js -Raw -Encoding UTF8
$wxmlText = Get-Content $w.FullName -Raw -Encoding UTF8
$found = [regex]::Matches($wxmlText, $handlerRe)
Write-Output ("found = " + $found.Count)
foreach ($m in $found) {
    $fn = $m.Groups[1].Value.Trim()
    Write-Output ("fn=[" + $fn + "] groups=" + $m.Groups.Count)
    if (-not $fn) { Write-Output '  -> EMPTY, continue'; continue }
    $simple = ($fn -split '\.')[-1]
    Write-Output ("  simple=[" + $simple + "]")
    $pat = "(?m)(?:^|[\s,{])" + [regex]::Escape($simple) + "\s*(?:\(|:)"
    Write-Output ("  pat = " + $pat)
    Write-Output ("  match = " + ($jsText -match $pat))
}
