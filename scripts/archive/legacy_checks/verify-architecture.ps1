# Architecture acceptance gates: API route baseline diff + static rule scan
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verify-architecture.ps1
$ErrorActionPreference = 'Stop'
$root = 'D:\coding\github_self\card_learn'
Set-Location $root

$src = 'card-learn-boot/src/main/java'
$xmlDir = 'card-learn-boot/src/main/resources/mapper'
# Durable baseline (survives `mvn clean`); target copy is a convenience mirror
$baseline = 'plan/routes_baseline.txt'

Write-Output "===== 1. API route baseline diff ====="
$routes = Get-ChildItem $src -Recurse -Filter '*Controller.java' | Sort-Object Name | ForEach-Object {
    $prefix = ''
    foreach ($line in (Get-Content $_.FullName)) {
        if ($line -match '@RequestMapping\("([^"]+)"\)') { $prefix = $Matches[1] }
        elseif ($line -match '@(Get|Post|Put|Delete|Patch)Mapping(?:\((?:value\s*=\s*)?"([^"]*)"\))?') {
            $m = $Matches[1].ToUpper()
            $sub = if ($Matches[2]) { $Matches[2] } else { '' }
            "$m`t$prefix$sub"
        }
    }
}

$current = @($routes | Where-Object { $_ -and $_.Trim() } | ForEach-Object { $_.Trim() } | Sort-Object -Unique)
$base = @(Get-Content $baseline | Where-Object { $_.Trim() } | ForEach-Object { $_.Trim() } | Sort-Object -Unique)

Write-Output ("baseline count: " + $base.Count)
Write-Output ("current  count: " + $current.Count)

$diff = Compare-Object -ReferenceObject $base -DifferenceObject $current
if ($null -eq $diff) {
    Write-Output "RESULT: NO DIFF - all routes preserved"
} else {
    Write-Output "RESULT: DIFF FOUND"
    $diff | ForEach-Object { "{0} {1}" -f $_.SideIndicator, $_.InputObject }
}

Write-Output ""
Write-Output "===== 2. Static architecture scan ====="

$c1 = @(Get-ChildItem $src -Recurse -Filter '*Controller.java' | Select-String -Pattern 'Mapper\b')
Write-Output ("1) Controller referencing Mapper (target 0): " + $c1.Count)
$c1 | ForEach-Object { "   $($_.Filename):$($_.LineNumber): $($_.Line.Trim())" }

$c2 = @(Get-ChildItem $src -Recurse -Filter '*Controller.java' | Select-String -Pattern '\btry\s*\{')
Write-Output ("2) Controller manual try-catch (target 0): " + $c2.Count)
$c2 | ForEach-Object { "   $($_.Filename):$($_.LineNumber)" }

$c3 = @(Get-ChildItem $src -Recurse -Filter '*Mapper.java' | Select-String -Pattern '@(Select|Update|Insert|Delete)\b')
Write-Output ("3) Mapper annotation SQL (target 0): " + $c3.Count)
$c3 | ForEach-Object { "   $($_.Filename):$($_.LineNumber): $($_.Line.Trim())" }

$c4 = @()
if (Test-Path $xmlDir) {
    $c4 = @(Get-ChildItem $xmlDir -Recurse -Filter '*.xml' | Select-String -Pattern 'SELECT\s+\*')
}
Write-Output ("4) XML SELECT * (target 0): " + $c4.Count)
$c4 | ForEach-Object { "   $($_.Filename):$($_.LineNumber)" }

$c5 = @(Get-ChildItem $src -Recurse -Filter '*.java' | ForEach-Object {
    $n = (Get-Content $_.FullName).Count
    if (($_.Name -like '*Controller.java' -and $n -gt 180) -or ($_.Name -like '*ServiceImpl.java' -and $n -gt 400)) {
        "$n`t$($_.Name)"
    }
})
Write-Output ("5) Controller>180 or ServiceImpl>400 (target 0): " + $c5.Count)
$c5 | ForEach-Object { "   $_" }

$c6 = @(Get-ChildItem $src -Recurse -Filter '*.java' | Select-String -Pattern '@Autowired')
Write-Output ("6) @Autowired field injection (target 0): " + $c6.Count)
$c6 | ForEach-Object { "   $($_.Filename):$($_.LineNumber)" }

$c7 = @(Get-ChildItem $src -Recurse -Filter '*.java' | Select-String -Pattern 'new RuntimeException')
Write-Output ("7) raw RuntimeException (target 0): " + $c7.Count)
$c7 | ForEach-Object { "   $($_.Filename):$($_.LineNumber): $($_.Line.Trim())" }

Write-Output ""
Write-Output "===== scan complete ====="
