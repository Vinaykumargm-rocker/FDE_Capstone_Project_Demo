# Publishes the current branch to the GitHub repository named in the git-ignored .env file.
# .env keys: GITHUB_USERNAME, GITHUB_PAT (fine-grained token with Contents: read/write), GITHUB_REPO_URL (https://github.com/<user>/<repo>.git)
# The token is sent in a one-off HTTP header for this single push. It is never written to .git/config, the remote URL,
# the console or any file.
param([string]$Branch)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { throw '.env not found (needs GITHUB_USERNAME, GITHUB_PAT, GITHUB_REPO_URL).' }
$cfg = @{}
Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([A-Z_]+)\s*=\s*(.*)$') { $cfg[$Matches[1]] = $Matches[2].Trim().Trim('"').Trim("'") }
}
foreach ($k in 'GITHUB_USERNAME', 'GITHUB_PAT', 'GITHUB_REPO_URL') {
    if (-not $cfg[$k]) { throw "$k is missing in .env" }
}
$url = $cfg['GITHUB_REPO_URL']
if ($url -notmatch '^https://github\.com/[^/@\s]+/[^/@\s]+?(\.git)?/?$') {
    throw 'GITHUB_REPO_URL must look like https://github.com/<user>/<repo>.git (no credentials in it).'
}

& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'prepush-check.ps1')
if ($LASTEXITCODE -ne 0) { throw 'pre-push check failed; nothing was pushed.' }

if (-not $Branch) { $Branch = (& git branch --show-current).Trim() }
if (& git remote | Where-Object { $_ -eq 'origin' }) { & git remote set-url origin $url } else { & git remote add origin $url }

$basic = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("$($cfg['GITHUB_USERNAME']):$($cfg['GITHUB_PAT'])"))
Write-Host "Pushing branch '$Branch' to $url ..."
& git -c "http.extraheader=Authorization: Basic $basic" push -u origin $Branch
if ($LASTEXITCODE -ne 0) { throw "git push failed ($LASTEXITCODE)" }
Write-Host "Pushed. Remote branch: $url (branch $Branch)" -ForegroundColor Green
