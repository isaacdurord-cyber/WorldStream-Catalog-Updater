@echo off
setlocal
set "WSFILE=%~f0"
powershell.exe -NoProfile -Command "$s=[IO.File]::ReadAllText($env:WSFILE); & ([scriptblock]::Create($s.Substring($s.LastIndexOf('# BEGIN PS'))))"
pause
exit /b
# BEGIN PS
$ErrorActionPreference='Stop'
function RunGit {
  & git @args
  if($LASTEXITCODE){throw "Git failed. Check GitHub sign-in and network."}
}
$repo='https://github.com/isaacdurord-cyber/WorldStream-Catalog-Updater'
$dir=Join-Path $env:TEMP ('ws-'+[guid]::NewGuid())
RunGit -c core.autocrlf=false clone --depth 1 -b main "$repo.git" $dir
Set-Location $dir
$zip=Join-Path ([Environment]::GetFolderPath('Desktop')) ('WorldStream-'+(RunGit rev-parse --short HEAD)+'.zip')
RunGit archive --format=zip "--output=$zip" HEAD android-tv/app/src android-tv/app/build.gradle android-tv/approved-release.json
Write-Host "Upload $zip to regular ChatGPT with this prompt:"
Write-Host 'Read the ZIP. Implement my request using only existing text files under android-tv/app/src/. Return a single JSON code block {"notes":"release summary","edits":[{"path":"android-tv/app/src/...","find":"exact unique original text","replace":"new text"}]}. Use LF, no placeholders. Versions are automatic. My request is ...'
Read-Host 'Copy the JSON code block, then press Enter here'
$data=Get-Clipboard -Raw | ConvertFrom-Json
if(!$data.edits -or !($data.notes -is [string]) -or !$data.notes.Trim()){throw 'Missing edits or notes'}
$utf=New-Object System.Text.UTF8Encoding($false,$true)
function EditText([string]$path,[string]$find,[string]$replacement){
  $file=Join-Path $dir $path
  $old=[IO.File]::ReadAllText($file,$utf).Replace("`r`n","`n")
  if(!$find -or $old.IndexOf($find,[StringComparison]::Ordinal) -lt 0 -or $old.IndexOf($find,[StringComparison]::Ordinal) -ne $old.LastIndexOf($find,[StringComparison]::Ordinal)){throw "Missing or ambiguous match in $path"}
  [IO.File]::WriteAllText($file,$old.Replace($find,$replacement),$utf)
}
$allowed=@(RunGit ls-files -- android-tv/app/src/)
foreach($e in $data.edits){
  if($e.path -isnot [string] -or $allowed -cnotcontains $e.path -or $e.path -notmatch '\.(java|kt|xml|json|txt|html|css|js)$' -or $e.find -isnot [string] -or $e.replace -isnot [string]){throw 'Unsupported edit'}
  EditText $e.path $e.find $e.replace
}
if(!(RunGit diff --name-only)){throw 'No changes'}
$approval='android-tv/approved-release.json'
$a=Get-Content $approval -Raw | ConvertFrom-Json
$v=[version]$a.version
$next="$($v.Major).$($v.Minor).$($v.Build+1)"
$code=[int]$a.code+1
$gradle='android-tv/app/build.gradle'
EditText $gradle "versionCode $($a.code)" "versionCode $code"
EditText $gradle "versionName '$v'" "versionName '$next'"
$a.code=$code
$a.version=$next
$a.notes=$data.notes
[IO.File]::WriteAllText((Join-Path $dir $approval),($a|ConvertTo-Json),$utf)
RunGit diff --check
RunGit --no-pager diff
if((Read-Host "Review above. Type PUBLISH to push $next to main and request signing") -cne 'PUBLISH'){return}
RunGit add -u -- android-tv
RunGit -c user.name=WorldStream -c user.email=worldstream@users.noreply.github.com commit -m "WorldStream TV $next"
RunGit push origin HEAD:main
Write-Host 'Pushed. Confirm signing and APK publication in Actions and Releases.'
Start-Process "$repo/actions/workflows/worldstream-tv.yml"
