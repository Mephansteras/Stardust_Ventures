<#
.SYNOPSIS
    Two-way sync of the Stardust Ventures mod between the git-versioned copy and
    the live in-game install. Newest file wins; brand-new files in either copy
    are propagated to the other. Never deletes anything.

.DESCRIPTION
    For every file under both roots (minus the excluded IDE/build/VCS clutter):
      - exists in only one copy            -> copied to the other
      - exists in both, one is newer       -> newer overwrites older
      - same timestamp, different contents -> reported as a CONFLICT, left alone
      - same timestamp, same size          -> already in sync, skipped

    Timestamps are preserved on copy, so re-running right after a sync is a no-op.

.PARAMETER DryRun
    Show what would happen without copying anything.

.PARAMETER RepoMod
    The git-versioned mod folder (the nested "Stardust Ventures", not the repo root).

.PARAMETER GameMod
    The live in-game mod folder.

.EXAMPLE
    .\sync_mod.ps1
    .\sync_mod.ps1 -DryRun
#>
param(
    [string]$RepoMod = "C:\Games\Starsector\modding\Stardust_Ventures\Stardust Ventures",
    [string]$GameMod = "C:\Games\Starsector\mods\Stardust Ventures",
    [switch]$DryRun
)

$ErrorActionPreference = 'Stop'

# Directories and file patterns that are NOT mod content. Edit freely.
$ExcludeDirs  = @('.git', '.idea', '.run', '.vs', '.vscode', 'out', '.varve')
$ExcludeFiles = @('*.iml', 'Thumbs.db', 'desktop.ini', '.DS_Store', '*.tmp', '*.bak', '*~', '.~lock.*#')

# Files whose timestamps differ by less than this (seconds) are treated as equal.
$TimeToleranceSeconds = 2

function Get-FileMap {
    # Returns a case-insensitive hashtable of  relativePath -> FileInfo  for $Root,
    # pruning excluded directories so we never descend into .git/out/etc.
    param([string]$Root, [string[]]$ExcludeDirs, [string[]]$ExcludeFiles)

    $rootFull = (Resolve-Path -LiteralPath $Root).Path.TrimEnd('\')
    $map = @{}   # @{} is case-insensitive in PowerShell, which matches Windows paths
    $stack = New-Object System.Collections.Stack
    $stack.Push($rootFull)

    while ($stack.Count -gt 0) {
        $dir = $stack.Pop()
        foreach ($item in Get-ChildItem -LiteralPath $dir -Force) {
            if ($item.PSIsContainer) {
                if ($ExcludeDirs -notcontains $item.Name) { $stack.Push($item.FullName) }
                continue
            }
            $skip = $false
            foreach ($pat in $ExcludeFiles) { if ($item.Name -like $pat) { $skip = $true; break } }
            if ($skip) { continue }
            $rel = $item.FullName.Substring($rootFull.Length + 1)
            $map[$rel] = $item
        }
    }
    return $map
}

function Copy-One {
    param([System.IO.FileInfo]$Src, [string]$DestRoot, [string]$Rel)
    $dest = Join-Path $DestRoot $Rel
    $destDir = [System.IO.Path]::GetDirectoryName($dest)
    if (-not (Test-Path -LiteralPath $destDir)) {
        New-Item -ItemType Directory -Path $destDir -Force | Out-Null
    }
    Copy-Item -LiteralPath $Src.FullName -Destination $dest -Force  # preserves LastWriteTime
}

# --- Validate roots ---------------------------------------------------------
foreach ($p in @($RepoMod, $GameMod)) {
    if (-not (Test-Path -LiteralPath $p)) {
        Write-Host "ERROR: path not found: $p" -ForegroundColor Red
        exit 1
    }
}

Write-Host ""
Write-Host "Stardust Ventures mod sync" -ForegroundColor Cyan
Write-Host "  git  : $RepoMod"
Write-Host "  game : $GameMod"
if ($DryRun) { Write-Host "  MODE : DRY RUN (no files will be changed)" -ForegroundColor Yellow }
Write-Host ""

$repoFull = (Resolve-Path -LiteralPath $RepoMod).Path.TrimEnd('\')
$gameFull = (Resolve-Path -LiteralPath $GameMod).Path.TrimEnd('\')

$repoMap = Get-FileMap -Root $repoFull -ExcludeDirs $ExcludeDirs -ExcludeFiles $ExcludeFiles
$gameMap = Get-FileMap -Root $gameFull -ExcludeDirs $ExcludeDirs -ExcludeFiles $ExcludeFiles

# Union of all relative paths, case-insensitive.
$allRel = New-Object 'System.Collections.Generic.HashSet[string]' ([System.StringComparer]::OrdinalIgnoreCase)
foreach ($k in $repoMap.Keys) { [void]$allRel.Add($k) }
foreach ($k in $gameMap.Keys) { [void]$allRel.Add($k) }

$toGame = 0; $toRepo = 0; $conflicts = 0; $inSync = 0

foreach ($rel in ($allRel | Sort-Object)) {
    $inRepo = $repoMap.ContainsKey($rel)
    $inGame = $gameMap.ContainsKey($rel)

    if ($inRepo -and -not $inGame) {
        Write-Host ("  + git -> game   $rel") -ForegroundColor Green
        if (-not $DryRun) { Copy-One -Src $repoMap[$rel] -DestRoot $gameFull -Rel $rel }
        $toGame++
    }
    elseif ($inGame -and -not $inRepo) {
        Write-Host ("  + game -> git   $rel") -ForegroundColor Green
        if (-not $DryRun) { Copy-One -Src $gameMap[$rel] -DestRoot $repoFull -Rel $rel }
        $toRepo++
    }
    else {
        $r = $repoMap[$rel]
        $g = $gameMap[$rel]
        $delta = ($r.LastWriteTimeUtc - $g.LastWriteTimeUtc).TotalSeconds

        if ($delta -gt $TimeToleranceSeconds) {
            Write-Host ("    git -> game   $rel") -ForegroundColor White
            if (-not $DryRun) { Copy-One -Src $r -DestRoot $gameFull -Rel $rel }
            $toGame++
        }
        elseif ($delta -lt -$TimeToleranceSeconds) {
            Write-Host ("    game -> git   $rel") -ForegroundColor White
            if (-not $DryRun) { Copy-One -Src $g -DestRoot $repoFull -Rel $rel }
            $toRepo++
        }
        elseif ($r.Length -ne $g.Length) {
            # Same time but different size: can't tell which is right, leave both.
            Write-Host ("  ! CONFLICT (same time, diff size)  $rel") -ForegroundColor Red
            $conflicts++
        }
        else {
            $inSync++
        }
    }
}

Write-Host ""
Write-Host "Done." -ForegroundColor Cyan
Write-Host ("  git  -> game : {0}" -f $toGame)
Write-Host ("  game -> git  : {0}" -f $toRepo)
Write-Host ("  already synced: {0}" -f $inSync)
if ($conflicts -gt 0) {
    Write-Host ("  conflicts    : {0}  (resolve by hand, then re-run)" -f $conflicts) -ForegroundColor Red
}
if ($DryRun) { Write-Host "  (dry run - nothing was actually copied)" -ForegroundColor Yellow }
Write-Host ""
