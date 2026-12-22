<#
.SYNOPSIS
    重新生成美国号码归属数据 app/src/main/assets/us_regions.txt。

.DESCRIPTION
    两个数据源：
      1. NANPA NPA 数据库（https://reports.nanpa.com/public/npa_report.csv）
         提供 区号 -> 州 / 华盛顿特区。只取美国在用的地理区号；
         波多黎各、关岛、美属维尔京、美属萨摩亚、北马里亚纳在 libphonenumber 里是独立地区，
         运行时不会按美国号码处理，这里也一并排除。
      2. libphonenumber 地理数据（resources/geocoding/en/1.txt，Apache-2.0）
         提供 区号 / 区号+交换局前 1~3 位 -> 城市。上游按层级给出最细的已知位置：
         整个区号、区号+交换局前一位、前两位、整个交换局（NPA-NXX）。
         运行时从最具体的层级开始找城市，都没有就只按区号判断到州。

    输出格式（UTF-8，无 BOM）：
      A|<区号>|<州代码>
      C|<区号>[<交换局前 1~3 位>]|<城市>
      # 开头的行是注释。

.PARAMETER CheckOnly
    只下载和统计，不改仓库里的文件。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File tools/update-us-data.ps1 -CheckOnly
#>
[CmdletBinding()]
param(
    [string]$NanpaUrl = 'https://reports.nanpa.com/public/npa_report.csv',
    [string]$GeocodingUrl = 'https://raw.githubusercontent.com/google/libphonenumber/master/resources/geocoding/en/1.txt',
    [switch]$CheckOnly
)

$ErrorActionPreference = 'Stop'

function Invoke-Download {
    param([string]$Url, [string]$OutFile)

    try {
        Invoke-WebRequest -Uri $Url -OutFile $OutFile -UseBasicParsing -TimeoutSec 300
    } catch {
        # 有些机器上 .NET 的 TLS 握手会被拒绝，退回 Windows 自带的 curl.exe。
        & curl.exe -sSL --ssl-no-revoke --max-time 300 -A 'Mozilla/5.0' -o $OutFile $Url
        if ($LASTEXITCODE -ne 0) { throw "下载失败：$Url" }
    }
}

$root = Split-Path -Parent $PSScriptRoot
$assetPath = Join-Path $root 'app/src/main/assets/us_regions.txt'
$tempDir = Join-Path ([System.IO.Path]::GetTempPath()) ('callguard-us-' + [Guid]::NewGuid().ToString('N'))
$nanpaFile = Join-Path $tempDir 'npa_report.csv'
$geoFile = Join-Path $tempDir 'geocoding-1.txt'

try {
    New-Item -ItemType Directory -Path $tempDir -Force | Out-Null

    Write-Host "下载 $NanpaUrl"
    Invoke-Download -Url $NanpaUrl -OutFile $nanpaFile
    Write-Host "下载 $GeocodingUrl"
    Invoke-Download -Url $GeocodingUrl -OutFile $geoFile

    # 第一行是 "File Date,..."，第二行才是表头。
    $lines = Get-Content $nanpaFile
    if ($lines.Count -lt 2) { throw 'NANPA 文件内容不完整' }
    $fileDate = ($lines[0] -split ',')[1]
    $rows = $lines[1..($lines.Count - 1)] | ConvertFrom-Csv

    $excluded = @('PR', 'GU', 'VI', 'AS', 'CNMI')
    $areaState = @{}
    foreach ($row in $rows) {
        if ($row.COUNTRY -eq 'US' -and $row.USE -eq 'G' -and $row.IN_SERVICE -eq 'Y' -and
            ($excluded -notcontains $row.LOCATION)) {
            $areaState[$row.NPA_ID] = $row.LOCATION
        }
    }
    if ($areaState.Count -lt 300) { throw "美国地理区号数量异常：$($areaState.Count)" }

    # 3~6 位前缀 -> 城市：键越长越具体（6 位就是完整的区号+交换局）。
    $prefixCity = @{}
    $skipped = 0
    foreach ($line in (Get-Content $geoFile)) {
        if ($line -notmatch '^1(\d{3,6})\|(.*)$') { continue }
        $key = $Matches[1]
        $value = $Matches[2].Trim()
        $npa = $key.Substring(0, 3)
        if (-not $areaState.ContainsKey($npa)) { continue }
        $city = $null
        if ($value -match '^(.*),\s*([A-Z]{2})$') {
            # 城市后缀的州代码必须和 NANPA 一致，不一致的条目直接丢掉。
            if ($Matches[2] -eq $areaState[$npa]) { $city = $Matches[1].Trim() }
        } elseif ($value -eq 'Washington D.C.' -and $areaState[$npa] -eq 'DC') {
            $city = 'Washington'
        }
        # 只写州名的条目不产生城市记录：更粗的层级若有城市，运行时仍然可以兜底。
        if (-not $city) { $skipped++; continue }
        $prefixCity[$key] = $city
    }

    $cities = New-Object 'System.Collections.Generic.HashSet[string]'
    foreach ($key in $prefixCity.Keys) {
        [void]$cities.Add($areaState[$key.Substring(0, 3)] + '|' + $prefixCity[$key])
    }
    $states = ($areaState.Values | Sort-Object -Unique)
    $exchangeCount = ($prefixCity.Keys | Where-Object { $_.Length -eq 6 }).Count
    $areaCityCount = ($prefixCity.Keys | Where-Object { $_.Length -eq 3 }).Count

    $summary = "NANPA 文件日期 {0}；区号 {1} 个，覆盖 {2} 个州 / 特区；城市前缀 {3} 条（交换局级 {4}，区号级 {5}），城市 {6} 个；只到州级的条目 {7} 条" -f $fileDate, $areaState.Count, $states.Count, $prefixCity.Count, $exchangeCount, $areaCityCount, $cities.Count, $skipped
    Write-Host $summary

    if ($CheckOnly) {
        Write-Host '仅检查模式，未修改仓库文件'
        return
    }

    $out = New-Object 'System.Collections.Generic.List[string]'
    $out.Add('# CallGuard 美国号码归属数据（由 tools/update-us-data.ps1 生成，请勿手改）')
    $out.Add("# 区号 -> 州：NANPA NPA 数据库，文件日期 $fileDate")
    $out.Add('# 区号 / 区号+交换局前 1~3 位 -> 城市：libphonenumber geocoding（Apache-2.0），键越长越具体')
    $out.Add('# 格式：A|<区号>|<州代码>；C|<区号>[<交换局前 1~3 位>]|<城市>')
    foreach ($npa in ($areaState.Keys | Sort-Object)) {
        $out.Add("A|$npa|$($areaState[$npa])")
    }
    foreach ($key in ($prefixCity.Keys | Sort-Object)) {
        $out.Add("C|$key|$($prefixCity[$key])")
    }
    $text = ($out -join [char]10) + [char]10
    [System.IO.File]::WriteAllText($assetPath, $text, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "已写入 $assetPath（$($out.Count) 行）"
}
finally {
    if (Test-Path $tempDir) {
        [System.IO.File]::Delete($nanpaFile)
        [System.IO.File]::Delete($geoFile)
        [System.IO.Directory]::Delete($tempDir)
    }
}
