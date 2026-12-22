<#
.SYNOPSIS
    更新内置的 phone.dat 号段归属地数据。

.DESCRIPTION
    从上游下载最新的 phone.dat，校验文件结构后覆盖 app/src/main/assets/phone.dat，
    同时刷新上游许可文本，并同步 THIRD_PARTY_NOTICES.md 与 README.md 里的版本说明。

    脚本只做结构校验（头部、索引区长度、号段升序与记录偏移抽样）。
    完整校验由单元测试 PhoneDatValidateTest 完成，提交前请运行：
        ./gradlew :app:testDebugUnitTest
    如果数据内容变了，还要复查 PhoneDatTest 与 IntegrationTest 里与具体归属地相关的断言。

.PARAMETER CheckOnly
    只下载和校验，不修改仓库里的任何文件。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File tools/update-phonedata.ps1

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File tools/update-phonedata.ps1 -CheckOnly
#>
[CmdletBinding()]
param(
    [string]$Url = 'https://raw.githubusercontent.com/xluohome/phonedata/master/phone.dat',
    [string]$LicenseUrl = 'https://raw.githubusercontent.com/xluohome/phonedata/master/LICENSE',
    [switch]$CheckOnly
)

$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

function Test-PhoneDat {
    param([byte[]]$Bytes)

    if ($Bytes.Length -le 8) {
        return [pscustomobject]@{ Ok = $false; Error = '文件太小，不是 phone.dat' }
    }
    $version = [System.Text.Encoding]::ASCII.GetString($Bytes, 0, 4)
    if ($version -notmatch '^\d{4}$') {
        return [pscustomobject]@{ Ok = $false; Error = "版本号不是 4 位数字：$version" }
    }

    # 假定小端字节序（x86/x64/ARM 均为小端），与文件格式一致
    $firstIndexOffset = [BitConverter]::ToInt32($Bytes, 4)
    if ($firstIndexOffset -lt 8 -or $firstIndexOffset -gt $Bytes.Length) {
        return [pscustomobject]@{ Ok = $false; Error = "索引区偏移超出文件范围：$firstIndexOffset" }
    }
    $indexBytes = $Bytes.Length - $firstIndexOffset
    if ($indexBytes % 9 -ne 0) {
        return [pscustomobject]@{ Ok = $false; Error = '索引区长度不是 9 的整数倍' }
    }
    $indexCount = [int]($indexBytes / 9)
    if ($indexCount -lt 100000) {
        return [pscustomobject]@{ Ok = $false; Error = "号段记录过少：$indexCount" }
    }

    # 抽样检查号段升序与记录偏移；全量校验交给单元测试
    $step = [Math]::Max(1, [int]($indexCount / 200))
    $previous = -1
    for ($i = 0; $i -lt $indexCount; $i += $step) {
        $offset = $firstIndexOffset + $i * 9
        $prefix = [BitConverter]::ToInt32($Bytes, $offset)
        $recordOffset = [BitConverter]::ToInt32($Bytes, $offset + 4)
        if ($prefix -lt $previous) {
            return [pscustomobject]@{ Ok = $false; Error = '索引区未按号段升序排列' }
        }
        if ($recordOffset -lt 8 -or $recordOffset -ge $firstIndexOffset) {
            return [pscustomobject]@{ Ok = $false; Error = "记录偏移越界：$recordOffset" }
        }
        $previous = $prefix
    }

    return [pscustomobject]@{ Ok = $true; Version = $version; IndexCount = $indexCount }
}

function Format-VersionMonth {
    param([string]$Version)
    return '20' + $Version.Substring(0, 2) + ' 年 ' + $Version.Substring(2, 2) + ' 月'
}

function Update-Doc {
    param(
        [string]$Path,
        [string]$Pattern,
        [string]$Replacement
    )
    if (-not (Test-Path $Path)) {
        Write-Warning "找不到 $Path，跳过"
        return
    }
    $text = [System.IO.File]::ReadAllText($Path)
    if (-not [regex]::IsMatch($text, $Pattern)) {
        Write-Warning "$Path 里找不到需要更新的文本（模式：$Pattern），请手动检查"
        return
    }
    $updated = [regex]::Replace($text, $Pattern, $Replacement)
    [System.IO.File]::WriteAllText($Path, $updated, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "已更新 $Path"
}

$root = Split-Path -Parent $PSScriptRoot
$assetPath = Join-Path $root 'app/src/main/assets/phone.dat'
$licensePath = Join-Path $root 'third_party/phonedata/LICENSE'
$tempFile = Join-Path ([System.IO.Path]::GetTempPath()) ('phone.dat.' + [Guid]::NewGuid().ToString('N'))

try {
    Write-Host "下载 $Url"
    Invoke-WebRequest -Uri $Url -OutFile $tempFile -UseBasicParsing -TimeoutSec 300

    $bytes = [System.IO.File]::ReadAllBytes($tempFile)
    $info = Test-PhoneDat -Bytes $bytes
    if (-not $info.Ok) {
        throw "下载的文件不是可用的 phone.dat：$($info.Error)"
    }

    $sha = (Get-FileHash -Path $tempFile -Algorithm SHA256).Hash.ToLowerInvariant()
    Write-Host ("版本 {0}，号段记录 {1} 条，SHA-256 {2}" -f $info.Version, $info.IndexCount, $sha)

    if ($CheckOnly) {
        Write-Host '仅检查模式，未修改仓库文件'
        return
    }

    Copy-Item -Path $tempFile -Destination $assetPath -Force
    Write-Host "已更新 $assetPath"

    try {
        Invoke-WebRequest -Uri $LicenseUrl -OutFile $licensePath -UseBasicParsing -TimeoutSec 120
        Write-Host "已更新 $licensePath"
    } catch {
        Write-Warning "上游许可文件下载失败，保留原有文件：$($_.Exception.Message)"
    }

    $countText = $info.IndexCount.ToString('N0', [Globalization.CultureInfo]::InvariantCulture)
    $noticesPath = Join-Path $root 'THIRD_PARTY_NOTICES.md'
    $noticesPattern = '版本 \d{4}，[\d,]+ 条'
    $noticesReplacement = "版本 {0}，{1} 条" -f $info.Version, $countText
    Update-Doc -Path $noticesPath -Pattern $noticesPattern -Replacement $noticesReplacement

    $readmePath = Join-Path $root 'README.md'
    $readmePattern = '当前数据版本 \d{4}（\d{4} 年 \d{2} 月）'
    $readmeReplacement = "当前数据版本 {0}（{1}）" -f $info.Version, (Format-VersionMonth $info.Version)
    Update-Doc -Path $readmePath -Pattern $readmePattern -Replacement $readmeReplacement

    Write-Host '完成。提交前请运行 ./gradlew :app:testDebugUnitTest，并复查与具体归属地相关的断言。'
}
finally {
    if (Test-Path $tempFile) {
        [System.IO.File]::Delete($tempFile)
    }
}
