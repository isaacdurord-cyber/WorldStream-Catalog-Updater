# Run on the Windows computer that holds the ORIGINAL production keystore.
# No signing material should be pasted into chat or committed to the repository.
[CmdletBinding()]
param(
    [string]$Keystore,
    [string]$Alias,
    [string]$Keytool,
    [string[]]$SearchRoot = @(
        "$env:USERPROFILE\Desktop", "$env:USERPROFILE\Documents",
        "$env:USERPROFILE\Downloads", "$env:USERPROFILE\source",
        "$env:USERPROFILE\.android", "$env:USERPROFILE\Projects"
    )
)
$ErrorActionPreference = "Stop"
$repo = "isaacdurord-cyber/WorldStream-Catalog-Updater"
$environment = "worldstream-signing"
$expected = "abea9d5f598cd148398f313aaee74cc8a83c90206fbf506ac622efaac9401273"
$gh = (Get-Command gh -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1).Source
if (!$gh) {
    throw "Install GitHub CLI (https://cli.github.com/), then reopen PowerShell and run this script again."
}
& $gh auth status --hostname github.com
if ($LASTEXITCODE -ne 0) {
    & $gh auth login --hostname github.com --web --git-protocol https
    if ($LASTEXITCODE -ne 0) { throw "GitHub sign-in failed." }
}
$admin = & $gh api "repos/$repo" --jq ".permissions.admin"
if ($LASTEXITCODE -ne 0 -or "$admin".Trim() -ne "true") {
    throw "Sign in to GitHub CLI as the repository owner/admin."
}
if (!$Keytool) {
    $available = Get-Command keytool -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($available) { $Keytool = $available.Source }
    elseif ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\keytool.exe")) { $Keytool = "$env:JAVA_HOME\bin\keytool.exe" }
    elseif (Test-Path "$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe") { $Keytool = "$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe" }
    else { throw "Could not find keytool. Install Android Studio or specify -Keytool with its keytool.exe path." }
}
if (!$Keystore) {
    Write-Host "Searching common project locations for non-debug keystores (this may take a minute)..."
    $candidates = @(
        foreach ($root in $SearchRoot) {
            if (Test-Path -LiteralPath $root) {
                Get-ChildItem -LiteralPath $root -Recurse -File -ErrorAction SilentlyContinue |
                    Where-Object { $_.Extension -in ".jks", ".keystore", ".p12", ".pfx" -and $_.Name -notlike "*debug*" } |
                    Select-Object -ExpandProperty FullName
            }
        }
    ) | Sort-Object -Unique
    $shown = @($candidates | Select-Object -First 40)
    for ($i=0; $i -lt $shown.Count; $i++) { Write-Host "[$($i+1)] $($shown[$i])" }
    $choice = Read-Host "Enter a number above or the full path to your original release keystore"
    if ($choice -match "^[0-9]+$" -and [int]$choice -ge 1 -and [int]$choice -le $shown.Count) {
        $Keystore = $shown[[int]$choice - 1]
    } else { $Keystore = $choice.Trim('"') }
}
$Keystore = (Resolve-Path -LiteralPath $Keystore).Path
if ([IO.Path]::GetFileName($Keystore) -eq "debug.keystore") {
    throw "This is the debug key, not the original release key."
}
function Plain([Security.SecureString]$s) {
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
function Invoke-GhJson([string[]]$Params, [string]$Body) {
    if ($Body) { $result = $Body | & $gh @Params }
    else { $result = & $gh @Params }
    if ($LASTEXITCODE -ne 0) { throw "GitHub configuration request failed. No further changes attempted." }
    if ($result) { return ($result | Out-String | ConvertFrom-Json) }
}
function Set-EnvironmentSecret([string]$Name, [string]$Value) {
    if ([string]::IsNullOrEmpty($Value)) { throw "Secret $Name must not be blank." }
    # Place the value in stdin, not arguments, files, or command history.
    $info = New-Object Diagnostics.ProcessStartInfo
    $info.FileName = $gh
    $info.Arguments = "secret set $Name --repo $repo --env $environment"
    $info.UseShellExecute = $false
    $info.RedirectStandardInput = $true
    $proc = [Diagnostics.Process]::Start($info)
    try {
        $bytes = [Text.Encoding]::UTF8.GetBytes($Value)
        try { $proc.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length) }
        finally { [Array]::Clear($bytes, 0, $bytes.Length) }
        $proc.StandardInput.Close()
        $proc.WaitForExit()
        if ($proc.ExitCode -ne 0) { throw "Failed to store $Name." }
    } finally { $proc.Dispose() }
}
$certificate = [IO.Path]::GetTempFileName()
$store = $null
$key = $null
$encoded = $null
try {
    $store = Plain (Read-Host "Production keystore password" -AsSecureString)
    if ([string]::IsNullOrEmpty($store)) { throw "Keystore password cannot be blank." }
    $env:WS_SETUP_STORE_PASSWORD = $store
    if (!$Alias) {
        & $Keytool -J-Duser.language=en -J-Duser.country=US -list -keystore $Keystore -storepass:env WS_SETUP_STORE_PASSWORD
        if ($LASTEXITCODE -ne 0) { throw "Cannot open this keystore." }
        $Alias = Read-Host "Enter the production key alias shown above"
    }
    $listing = (& $Keytool -J-Duser.language=en -J-Duser.country=US -list -v -keystore $Keystore -alias $Alias -storepass:env WS_SETUP_STORE_PASSWORD | Out-String)
    if ($LASTEXITCODE -ne 0 -or $listing -notmatch "PrivateKeyEntry") { throw "Alias is not a private signing key." }
    & $Keytool -exportcert -keystore $Keystore -alias $Alias -storepass:env WS_SETUP_STORE_PASSWORD -file $certificate
    if ($LASTEXITCODE -ne 0) { throw "Could not export the public signing certificate." }
    $actual = (Get-FileHash -LiteralPath $certificate -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actual -ne $expected) { throw "Wrong production signing identity. Nothing was uploaded. Find the original release key." }
    Write-Host "Matched the ORIGINAL WorldStream production fingerprint." -ForegroundColor Green
    $key = Plain (Read-Host "Private key password (press Enter if same as keystore password)" -AsSecureString)
    if (!$key) { $key = $store }
    $encoded = [Convert]::ToBase64String([IO.File]::ReadAllBytes($Keystore))
    if ($encoded.Length -gt 49152) { throw "Keystore is too large for a GitHub Actions secret. Do not upload it elsewhere." }
    Write-Host "The original encrypted keystore and passwords will be stored in GitHub Actions environment secrets, restricted to the main branch."
    Write-Host "Trusted workflows on main can use these credentials. Protect main and review any workflow changes; keep your original key backed up."
    if ((Read-Host "Enable automatic signing and publish the next approved update? Type YES") -cne "YES") { return }
    $endpoint = "repos/$repo/environments/$environment"
    $names = @(& $gh api "repos/$repo/environments" --paginate --jq ".environments[].name")
    if ($LASTEXITCODE -ne 0) { throw "Unable to list GitHub environments." }
    if ($names -notcontains $environment) {
        $policy = @{deployment_branch_policy=@{protected_branches=$false;custom_branch_policies=$true}} | ConvertTo-Json -Depth 4 -Compress
        $null = Invoke-GhJson -Params @("api", "--method", "PUT", $endpoint, "--input", "-") -Body $policy
    }
    $configuration = Invoke-GhJson -Params @("api", $endpoint)
    if (!$configuration.deployment_branch_policy.custom_branch_policies -or $configuration.deployment_branch_policy.protected_branches) {
        throw "Existing signing environment is not configured for explicit branch restrictions. Set it to Selected branches and tags in GitHub Settings > Environments before continuing."
    }
    $policies = Invoke-GhJson -Params @("api", "$endpoint/deployment-branch-policies?per_page=100")
    $rules = @($policies.branch_policies | Where-Object { $_ })
    if ($policies.total_count -gt $rules.Count -or @($rules | Where-Object { $_.name -ne "main" -or ($_.type -and $_.type -ne "branch") }).Count -gt 0) {
        throw "Signing environment allows other branches/tags. Remove those rules or use a dedicated main-only environment."
    }
    $createdBranchRule = $false
    if ($rules.Count -eq 0) {
        $null = Invoke-GhJson -Params @("api", "--method", "POST", "$endpoint/deployment-branch-policies", "--input", "-") -Body '{"name":"main","type":"branch"}'
        $createdBranchRule = $true
    }
    $verified = Invoke-GhJson -Params @("api", "$endpoint/deployment-branch-policies?per_page=100")
    $rules = @($verified.branch_policies | Where-Object { $_ })
    if ($verified.total_count -ne 1 -or $rules.Count -ne 1 -or $rules[0].name -ne "main" -or ($rules[0].type -and $rules[0].type -ne "branch")) {
        throw "Could not verify the main-only deployment restriction. No credentials uploaded."
    }
    if (!$createdBranchRule -and !$rules[0].type) {
        Write-Host "GitHub did not return the rule type. Check Settings > Environments > worldstream-signing and verify main is a branch (not a tag)."
        if ((Read-Host "Type BRANCH after checking the rule") -cne "BRANCH") { return }
    }
    Set-EnvironmentSecret "WS_KEYSTORE_B64" $encoded
    Set-EnvironmentSecret "WS_STORE_PASSWORD" $store
    Set-EnvironmentSecret "WS_KEY_ALIAS" $Alias
    Set-EnvironmentSecret "WS_KEY_PASSWORD" $key
    & $gh variable set WS_AUTO_SIGNING_READY --repo $repo --body true
    if ($LASTEXITCODE -ne 0) { throw "Unable to activate automatic signing." }
    & $gh workflow run worldstream-tv.yml --repo $repo --ref main
    if ($LASTEXITCODE -ne 0) { throw "Secrets saved, but workflow did not start. Use GitHub Actions > WorldStream TV > Run workflow (main)." }
    Write-Host "Automatic signing enabled. GitHub is now building the approved release." -ForegroundColor Green
    Write-Host "https://github.com/$repo/actions/workflows/worldstream-tv.yml"
} finally {
    Remove-Item Env:WS_SETUP_STORE_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item -LiteralPath $certificate -Force -ErrorAction SilentlyContinue
    $store = $null; $key = $null; $encoded = $null
}
