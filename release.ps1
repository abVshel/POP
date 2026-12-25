[CmdletBinding()]
param(
    [ValidateSet("patch", "minor", "major")]
    [string]$Bump = "patch"
)

$ErrorActionPreference = "Stop"

function Invoke-Git {
    param([Parameter(Mandatory = $true)][string[]]$Arguments)
    & git @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Perintah 'git $($Arguments -join ' ')' gagal dengan exit code $LASTEXITCODE."
    }
}

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $repoRoot

# 1. Pastikan working tree bersih sebelum rilis
$dirty = & git status --porcelain
if ($LASTEXITCODE -ne 0) {
    throw "Gagal memeriksa status Git."
}
if (-not [string]::IsNullOrWhiteSpace(($dirty -join "`n"))) {
    Write-Error "Working tree belum bersih. Commit atau stash perubahan Anda terlebih dahulu sebelum menjalankan release.ps1."
    exit 1
}

# 2. Baca VERSION_CODE dan VERSION_NAME dari version.properties
$versionFile = Join-Path $repoRoot "version.properties"
if (-not (Test-Path $versionFile)) {
    throw "File version.properties tidak ditemukan di $repoRoot."
}

$rawLines = Get-Content -Path $versionFile
$versionCode = $null
$versionName = $null

foreach ($line in $rawLines) {
    if ($line -match '^\s*VERSION_CODE\s*=\s*(\d+)\s*$') {
        $versionCode = [int]$Matches[1]
    } elseif ($line -match '^\s*VERSION_NAME\s*=\s*(\d+)\.(\d+)\.(\d+)\s*$') {
        $versionName = "$($Matches[1]).$($Matches[2]).$($Matches[3])"
        $major = [int]$Matches[1]
        $minor = [int]$Matches[2]
        $patch = [int]$Matches[3]
    }
}

if ($null -eq $versionCode -or $null -eq $versionName) {
    throw "Format version.properties tidak valid. Pastikan berisi VERSION_CODE=<angka> dan VERSION_NAME=<major>.<minor>.<patch>."
}

# 3. Hitung versi baru
$newVersionCode = $versionCode + 1
switch ($Bump) {
    "major" {
        $major += 1
        $minor = 0
        $patch = 0
    }
    "minor" {
        $minor += 1
        $patch = 0
    }
    "patch" {
        $patch += 1
    }
}
$newVersionName = "$major.$minor.$patch"
$newTag = "v$newVersionName"

# Pastikan tag belum ada
& git rev-parse -q --verify "refs/tags/$newTag" *> $null
if ($LASTEXITCODE -eq 0) {
    Write-Error "Tag '$newTag' sudah ada di repository."
    exit 1
}

Write-Host "Bumping POP version ($Bump):" -ForegroundColor Cyan
Write-Host "  VERSION_CODE: $versionCode -> $newVersionCode"
Write-Host "  VERSION_NAME: $versionName -> $newVersionName"

# 4. Simpan kembali ke version.properties (UTF-8 tanpa BOM)
$newContent = "VERSION_CODE=$newVersionCode`nVERSION_NAME=$newVersionName`n"
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($versionFile, $newContent, $utf8NoBom)

# 5. Commit, tag, dan push ke origin
Invoke-Git @("add", "version.properties")
Invoke-Git @("commit", "-m", "chore(release): bump version to $newVersionName")
Invoke-Git @("tag", $newTag)
Invoke-Git @("push", "origin", "main")
Invoke-Git @("push", "origin", $newTag)

Write-Host "Rilis $newTag (VERSION_CODE=$newVersionCode) berhasil di-push ke origin!" -ForegroundColor Green
