# Local release approval only. The original private key stays in Android Studio.
[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$Apk,
    [switch]$Publish,
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Notes = "WorldStream TV worldwide IPTV catalog and adaptive live playback. Existing Telegram integration, favorites and updates retained."
)
$ErrorActionPreference = "Stop"
$repo = "isaacdurord-cyber/WorldStream-Catalog-Updater"
$expectedCert = "abea9d5f598cd148398f313aaee74cc8a83c90206fbf506ac622efaac9401273"
if (-not $Sdk) { $Sdk = Join-Path $env:LOCALAPPDATA "Android\Sdk" }
$tools = Join-Path $Sdk "build-tools\34.0.0"
$signer = Join-Path $tools "apksigner.bat"
$aapt = Join-Path $tools "aapt.exe"
if (!(Test-Path -LiteralPath $signer) -or !(Test-Path -LiteralPath $aapt)) {
    throw "Install Android SDK Build Tools 34.0.0 in Android Studio, or provide -Sdk."
}
$apkPath = (Resolve-Path -LiteralPath $Apk).Path
if ([IO.Path]::GetExtension($apkPath) -ne ".apk") { throw "Select a signed APK." }
$cert = (& $signer verify --print-certs $apkPath | Out-String)
if ($LASTEXITCODE -ne 0) { throw "APK signature verification failed." }
if ($cert -notmatch "Signer #1 certificate SHA-256 digest:\s*([a-fA-F0-9]{64})" -or $Matches[1].ToLowerInvariant() -ne $expectedCert) {
    throw "The APK does not match the original WorldStream production signing certificate. Do not publish or uninstall the existing app."
}
$badging = (& $aapt dump badging $apkPath | Out-String)
if ($LASTEXITCODE -ne 0 -or $badging -notmatch "package: name='com\.worldstream\.tv' versionCode='([0-9]+)' versionName='([0-9]+\.[0-9]+\.[0-9]+)'") {
    throw "Not a production WorldStream APK."
}
$code = [int]$Matches[1]
$version = $Matches[2]
$gradle = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot "app\build.gradle")
if ($gradle -notmatch "versionCode\s+$code\b" -or $gradle -notmatch ("versionName\s+'" + [regex]::Escape($version) + "'")) {
    throw "APK version does not match the local source."
}
$sha = (Get-FileHash -LiteralPath $apkPath -Algorithm SHA256).Hash.ToLowerInvariant()
Write-Host "Verified WorldStream $version ($code), original signing certificate and SHA-256 $sha"
if (!$Publish) { Write-Host "No changes made. Add -Publish after testing and merging source to main."; exit 0 }
if (!(Get-Command gh -ErrorAction SilentlyContinue)) { throw "Install GitHub CLI and run gh auth login locally." }
function Invoke-GhJson([string[]]$Params) {
    $out = & gh @Params
    if ($LASTEXITCODE -ne 0) { throw "GitHub request failed. No further steps attempted." }
    return ($out | Out-String | ConvertFrom-Json)
}
$remoteGradle = Invoke-GhJson @("api", "repos/$repo/contents/android-tv/app/build.gradle?ref=main")
$remoteText = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($remoteGradle.content))
if (($gradle.Trim() -replace "\r\n", "`n") -ne ($remoteText.Trim() -replace "\r\n", "`n")) {
    throw "Main does not contain this build.gradle. Merge the reviewed source first."
}
$approval = Invoke-GhJson @("api", "repos/$repo/contents/android-tv/approved-release.json?ref=main")
$prior = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($approval.content)) | ConvertFrom-Json
if ($code -lt [int]$prior.code -or ($code -eq [int]$prior.code -and $prior.signing -ne "github-actions")) {
    throw "The build code must exceed the current approved release or replace a pending automatic signing approval."
}
if ((Read-Host "Submit production release approval for $version ($code)? Type YES") -cne "YES") { exit 0 }
$temp = [IO.Path]::GetTempFileName()
$utf8 = New-Object Text.UTF8Encoding($false)
try {
    $encoded = [Convert]::ToBase64String([IO.File]::ReadAllBytes($apkPath))
    $blobRequest = @{content=$encoded; encoding="base64"} | ConvertTo-Json -Compress
    [IO.File]::WriteAllText($temp, $blobRequest, $utf8)
    $blob = Invoke-GhJson @("api", "--method", "POST", "repos/$repo/git/blobs", "--input", $temp)
    if ($blob.sha -notmatch "^[a-f0-9]{40}$") { throw "Invalid blob ID." }
    $metadata = @{code=$code; version=$version; blob=$blob.sha; sha256=$sha; notes=$Notes} | ConvertTo-Json -Compress
    $request = @{message="Approve signed WorldStream TV $version"; content=[Convert]::ToBase64String($utf8.GetBytes($metadata)); sha=$approval.sha; branch="main"} | ConvertTo-Json -Compress
    [IO.File]::WriteAllText($temp, $request, $utf8)
    $result = Invoke-GhJson @("api", "--method", "PUT", "repos/$repo/contents/android-tv/approved-release.json", "--input", $temp)
    Write-Host "Approval committed. GitHub Actions still must verify and publish the release."
    Write-Host "https://github.com/$repo/actions"
} finally {
    Remove-Item -LiteralPath $temp -Force
}
