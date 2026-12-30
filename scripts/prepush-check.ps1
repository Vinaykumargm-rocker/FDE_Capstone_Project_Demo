# Audits the repository before it is published. Prints PASS / WARN / FAIL lines and exits 1 on any FAIL.
# It never prints secret values.
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$script:failed = $false
function Pass($m) { Write-Host "PASS  $m" -ForegroundColor Green }
function Warn($m) { Write-Host "WARN  $m" -ForegroundColor Yellow }
function Fail($m) { Write-Host "FAIL  $m" -ForegroundColor Red; $script:failed = $true }
function Invoke-Git { & git.exe @args 2>$null }

if (-not (Test-Path '.git')) { Fail 'not a git repository'; exit 1 }
Pass "branch: $(Invoke-Git branch --show-current)"

# 1. Things that must be ignored by git
$mustIgnore = '.env', '.env.local', 'local.properties', 'target/classes/App.class', 'frontend/node_modules/x',
    'frontend/dist/index.html', 'app.log', '.idea/workspace.xml', '.vscode/settings.json'
foreach ($p in $mustIgnore) {
    Invoke-Git check-ignore -q -- $p
    if ($LASTEXITCODE -eq 0) { Pass ".gitignore covers $p" } else { Fail ".gitignore does NOT cover $p" }
}

# 2. Nothing unwanted is tracked
$tracked = @(Invoke-Git ls-files)
$bad = '(^|/)\.env(\.|$)', 'local\.properties$', '\.(pem|key|jks|p12|pfx)$', '(^|/)target/', 'node_modules/',
    '(^|/)frontend/dist/', '\.log$', '\.(class|jar)$', '(^|/)\.idea/', '(^|/)\.vscode/'
$hits = $tracked | Where-Object { $f = $_; $bad | Where-Object { $f -match $_ } }
if ($hits) { Fail "tracked files that should not be: $($hits -join ', ')" } else { Pass "no unwanted tracked files ($($tracked.Count) tracked)" }
$big = $tracked | Where-Object { (Test-Path $_) -and (Get-Item $_).Length -gt 1MB }
if ($big) { Warn "tracked files over 1 MB: $($big -join ', ')" } else { Pass 'no tracked file over 1 MB' }
$untracked = @(Invoke-Git ls-files --others --exclude-standard)
if ($untracked) { Warn "untracked, not ignored (will not be pushed until added): $($untracked -join ', ')" } else { Pass 'no stray untracked files' }
if (Invoke-Git status --porcelain) { Warn 'uncommitted changes (they will not be pushed)' } else { Pass 'working tree clean' }

# 3. No secrets anywhere in history (patterns, plus the real token from .env if present)
$revs = @(Invoke-Git rev-list --all)
$patterns = 'github_pat_[A-Za-z0-9_]{20,}', 'gh[pousr]_[A-Za-z0-9]{30,}', '-----BEGIN [A-Z ]*PRIVATE KEY-----', 'AKIA[0-9A-Z]{16}'
foreach ($pat in $patterns) {
    $found = & git grep -I -l -E $pat @revs 2>$null
    if ($found) { Fail "secret-like pattern '$pat' found in history" } else { Pass "no match for $pat" }
}
$envFile = Join-Path $root '.env'
if (Test-Path $envFile) {
    $line = Get-Content $envFile | Where-Object { $_ -match '^\s*GITHUB_PAT\s*=' } | Select-Object -First 1
    $token = if ($line) { ($line -replace '^\s*GITHUB_PAT\s*=\s*', '').Trim().Trim('"').Trim("'") } else { '' }
    if ($token.Length -ge 8) {
        $found = & git grep -I -l -F -e $token @revs 2>$null
        $inTree = Get-ChildItem -Recurse -File -Force -ErrorAction SilentlyContinue |
            Where-Object { $_.FullName -notmatch '\\(\.git|node_modules|target)\\' -and $_.Name -ne '.env' } |
            Select-String -SimpleMatch -Pattern $token -List -ErrorAction SilentlyContinue
        if ($found -or $inTree) { Fail 'the GITHUB_PAT from .env appears in history or in another file' } else { Pass 'the .env token is not in history or other files' }
    }
}

# 4. Remote has no credentials
$remote = Invoke-Git remote get-url origin
if ($remote) {
    if ($remote -match '://[^/@]+@') { Fail 'origin URL contains credentials' } else { Pass "origin: $remote" }
} else { Warn 'no origin remote yet (push-to-github.ps1 adds it)' }

# 5. Deliverables
foreach ($f in 'README.md', 'AI_USAGE.md', 'AGENTS.md', 'docs/openapi.yaml', '.github/workflows/ci.yml', '.bob/settings.json') {
    if (Test-Path $f) { Pass "present: $f" } else { Fail "missing: $f" }
}

if ($script:failed) { Write-Host "`nPRE-PUSH CHECK FAILED" -ForegroundColor Red; exit 1 }
Write-Host "`nPRE-PUSH CHECK PASSED" -ForegroundColor Green
