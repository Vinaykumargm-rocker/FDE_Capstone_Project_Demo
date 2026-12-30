# Opens a pull request from a branch into a base branch on the GitHub repository named in the git-ignored .env.
#   -Head   branch to merge (default: current branch; it must already be pushed)
#   -Base   target branch (default: main)
#   -Title / -BodyFile   PR title and a Markdown file with the description
#   -CreateBase   if the base branch does not exist on GitHub, create it at the first commit of this repo
# The token is only used in memory for the API call and a one-off git header. It is never printed or stored.
param(
    [string]$Head,
    [string]$Base = 'main',
    [string]$Title = 'Book Worm API and UI',
    [string]$BodyFile,
    [switch]$CreateBase
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$cfg = @{}
Get-Content (Join-Path $root '.env') | ForEach-Object {
    if ($_ -match '^\s*([A-Z_]+)\s*=\s*(.*)$') { $cfg[$Matches[1]] = $Matches[2].Trim().Trim('"').Trim("'") }
}
if ($cfg['GITHUB_REPO_URL'] -notmatch '^https://github\.com/([^/@\s]+)/([^/@\s]+?)(\.git)?/?$') { throw 'GITHUB_REPO_URL in .env is not a plain https://github.com/<user>/<repo> URL.' }
$owner = $Matches[1]; $repo = $Matches[2]
if (-not $Head) { $Head = (& git branch --show-current).Trim() }
$basic = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("$($cfg['GITHUB_USERNAME']):$($cfg['GITHUB_PAT'])"))
$remoteUrl = "https://github.com/$owner/$repo.git"

$heads = & git -c "http.extraheader=Authorization: Basic $basic" ls-remote --heads $remoteUrl 2>$null
$names = @($heads | ForEach-Object { ($_ -split "`t")[1] -replace '^refs/heads/', '' })
Write-Host "Branches on GitHub: $(if ($names) { $names -join ', ' } else { '(none)' })"
if ($names -notcontains $Head) { throw "Head branch '$Head' is not on GitHub; push it first." }

if ($names -notcontains $Base) {
    if (-not $CreateBase) { Write-Host "Base branch '$Base' does not exist on GitHub. Re-run with -CreateBase to create it at the first commit."; exit 3 }
    $first = (& git rev-list --max-parents=0 $Head | Select-Object -Last 1).Trim()
    Write-Host "Creating '$Base' at the first commit $($first.Substring(0,7)) ..."
    & git -c "http.extraheader=Authorization: Basic $basic" push $remoteUrl "${first}:refs/heads/$Base"
    if ($LASTEXITCODE -ne 0) { throw 'could not create the base branch' }
}

$body = if ($BodyFile) { [IO.File]::ReadAllText((Resolve-Path $BodyFile)) } else { '' }
$payload = @{ title = $Title; head = $Head; base = $Base; body = $body } | ConvertTo-Json
$headers = @{ Authorization = "Bearer $($cfg['GITHUB_PAT'])"; Accept = 'application/vnd.github+json'; 'User-Agent' = 'bookworm-script' }
try {
    $pr = Invoke-RestMethod -Method Post -Uri "https://api.github.com/repos/$owner/$repo/pulls" -Headers $headers -Body $payload -ContentType 'application/json'
    Write-Host "Pull request #$($pr.number): $($pr.html_url)" -ForegroundColor Green
} catch {
    $detail = $_.ErrorDetails.Message
    throw "GitHub refused the pull request: $detail"
}
