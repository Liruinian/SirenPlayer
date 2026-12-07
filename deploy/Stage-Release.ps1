param(
    [Parameter(Mandatory=$true)] [string] $ApkPath,
    [Parameter(Mandatory=$true)] [string] $Notes,
    [string] $NotesEn = $Notes,
    [string] $Origin = 'https://siren.orionarm.asia',
    [string] $Out = (Join-Path $PSScriptRoot 'out')
)
$ErrorActionPreference = 'Stop'
$Origin = $Origin.TrimEnd('/')
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$buildTools = Join-Path $sdk 'build-tools\34.0.0'
$apk = Get-Item -LiteralPath $ApkPath
& (Join-Path $buildTools 'apksigner.bat') verify $apk.FullName
if ($LASTEXITCODE -ne 0) { throw 'APK signature verification failed' }
Push-Location $apk.DirectoryName
try { $metadata = & (Join-Path $buildTools 'aapt.exe') dump badging $apk.Name }
finally { Pop-Location }
if ($LASTEXITCODE -ne 0) { throw 'Unable to read APK metadata' }
$package = $metadata | Where-Object { $_ -like 'package:*' } | Select-Object -First 1
if ($package -notmatch "name='com\.siren\.offline' versionCode='([0-9]+)' versionName='([0-9.]+)'") {
    throw 'Unexpected APK package or version'
}
$code = [long]$Matches[1]
$version = $Matches[2]
$minSdk = $metadata | Where-Object { $_ -like 'sdkVersion:*' } | Select-Object -First 1
if ($minSdk -notmatch "sdkVersion:'([0-9]+)'") { throw 'APK minimum SDK missing' }
$minimum = [int]$Matches[1]
$hash = (Get-FileHash -LiteralPath $apk.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
$releaseDir = Join-Path $Out 'releases'
New-Item -ItemType Directory -Path $releaseDir -Force | Out-Null
$name = "siren-$code.apk"
$destination = Join-Path $releaseDir $name
if (Test-Path -LiteralPath $destination) {
    $existing = (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($existing -ne $hash) { throw "Version $code already exists with different bytes" }
} else {
    Copy-Item -LiteralPath $apk.FullName -Destination $destination
}
$config = [ordered]@{
    schema = 1
    packageName = 'com.siren.offline'
    versionCode = $code
    versionName = $version
    minSdk = $minimum
    apkUrl = "$Origin/releases/$name"
    size = $apk.Length
    sha256 = $hash
    notes = $Notes
    notesEn = $NotesEn
}
$utf8 = [Text.UTF8Encoding]::new($false)
$outDir = (Resolve-Path -LiteralPath $Out).Path
[IO.File]::WriteAllText((Join-Path $outDir 'update.json'), ($config | ConvertTo-Json), $utf8)
[IO.File]::WriteAllText((Join-Path $outDir 'SHA256SUMS.txt'), "$hash  $name`n", $utf8)
Get-Item -LiteralPath $destination,(Join-Path $outDir 'update.json'),(Join-Path $outDir 'SHA256SUMS.txt')
