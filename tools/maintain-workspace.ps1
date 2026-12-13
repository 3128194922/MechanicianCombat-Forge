param(
    [int]$KeepBackups = 10,
    [int]$KeepBuildHistory = 10,
    [switch]$WhatIfOnly
)

$ErrorActionPreference = "Stop"
$keep = [Math]::Max(1, $KeepBackups)
$buildHistoryKeep = [Math]::Max(1, $KeepBuildHistory)
$workspaceRoot = "D:\codex\mod"
$testRoot = Get-ChildItem -LiteralPath "D:\Game\mc" -Directory |
    Where-Object {
        Test-Path -LiteralPath (Join-Path $_.FullName `
                ".minecraft\versions\1.21.1-neoforge\1.21.1-neoforge.json")
    } |
    Select-Object -First 1 -ExpandProperty FullName
if (-not $testRoot) {
    throw "Minecraft test root was not found."
}
$neoForgeVersion = Join-Path $testRoot `
    ".minecraft\versions\1.21.1-neoforge"
$fabricVersion = Join-Path $testRoot `
    ".minecraft\versions\1.21.1-Fabric 0.18.2"

$backupRoots = @(
    (Join-Path $neoForgeVersion "mods\.mod-backups"),
    (Join-Path $fabricVersion "mods\.mod-backups"),
    (Join-Path $testRoot "mod-backups"),
    "D:\codex\mod\rebuild\backups"
)

$cacheTargets = @(
    (Join-Path $neoForgeVersion "dynamic-resource-pack-cache"),
    (Join-Path $neoForgeVersion "dynamic-data-pack-cache"),
    (Join-Path $neoForgeVersion ".mixin.out"),
    "D:\codex\mod\rebuild\build\bb5_nsis_outer",
    "D:\codex\mod\rebuild\neoforge-port\build\classes",
    "D:\codex\mod\rebuild\neoforge-port\build\package-stage",
    "D:\codex\mod\rebuild\neoforge-port\build\package-classes",
    "D:\codex\mod\rebuild\neoforge-port\build\classes-yarn.jar",
    "D:\codex\mod\rebuild\neoforge-port\build\classes-mojmap.jar",
    "D:\codex\mod\rebuild\neoforge-port\build\classes-neoforge.jar"
)

function Resolve-SafePath([string]$path, [string]$requiredRoot) {
    $full = [IO.Path]::GetFullPath($path)
    $root = [IO.Path]::GetFullPath($requiredRoot)
    if (-not $full.StartsWith(
            $root.TrimEnd('\') + '\',
            [StringComparison]::OrdinalIgnoreCase)) {
        throw "Unsafe cleanup path: $full"
    }
    return $full
}

function Remove-SafeTarget([string]$path, [string]$displayName) {
    if (-not (Test-Path -LiteralPath $path)) {
        return
    }
    if ($WhatIfOnly) {
        Write-Host "Would remove: $displayName"
        return
    }
    Remove-Item -LiteralPath $path -Recurse -Force
    Write-Host "Removed: $displayName"
}

$removedBackupEntries = 0
$removedBackupBytes = 0L

foreach ($root in $backupRoots) {
    if (-not (Test-Path -LiteralPath $root -PathType Container)) {
        continue
    }
    $requiredRoot = if ($root.StartsWith(
            $testRoot, [StringComparison]::OrdinalIgnoreCase)) {
        $testRoot
    } else {
        $workspaceRoot
    }
    $rootFull = Resolve-SafePath $root $requiredRoot
    $entries = Get-ChildItem -LiteralPath $rootFull -Force |
        Sort-Object LastWriteTime, Name -Descending
    $remove = @($entries | Select-Object -Skip $keep)

    Write-Host ("[{0}] entries={1}, keep={2}, remove={3}" -f
        $rootFull, $entries.Count, [Math]::Min($keep, $entries.Count),
        $remove.Count)

    foreach ($entry in $remove) {
        $entryFull = Resolve-SafePath $entry.FullName $rootFull
        $size = if ($entry.PSIsContainer) {
            [long](Get-ChildItem -LiteralPath $entryFull -Recurse -Force -File `
                    -ErrorAction SilentlyContinue |
                Measure-Object -Property Length -Sum).Sum
        } else {
            [long]$entry.Length
        }
        Remove-SafeTarget $entryFull $entryFull
        $removedBackupEntries++
        $removedBackupBytes += $size
    }
}

foreach ($target in $cacheTargets) {
    $requiredRoot = if ($target.StartsWith(
            $testRoot, [StringComparison]::OrdinalIgnoreCase)) {
        $testRoot
    } else {
        $workspaceRoot
    }
    $full = Resolve-SafePath $target $requiredRoot
    Remove-SafeTarget $full $full
}

$buildHistoryRoot = Resolve-SafePath `
    "D:\codex\mod\rebuild" $workspaceRoot
$buildDirs = @(Get-ChildItem -LiteralPath $buildHistoryRoot `
        -Directory -Force |
    Where-Object { $_.Name -match '^build-r\d+(?:-|$)' } |
    Sort-Object LastWriteTime, Name -Descending)
$removeBuildDirs = @($buildDirs | Select-Object -Skip $buildHistoryKeep)
$removedBuildEntries = 0
$removedBuildBytes = 0L
foreach ($dir in $removeBuildDirs) {
    $full = Resolve-SafePath $dir.FullName $buildHistoryRoot
    $size = [long](Get-ChildItem -LiteralPath $full -Recurse -Force -File `
            -ErrorAction SilentlyContinue |
        Measure-Object -Property Length -Sum).Sum
    Remove-SafeTarget $full $full
    $removedBuildEntries++
    $removedBuildBytes += $size
}

$distRoot = Resolve-SafePath `
    (Join-Path $buildHistoryRoot "dist") $workspaceRoot
if (Test-Path -LiteralPath $distRoot) {
    $distJars = @(Get-ChildItem -LiteralPath $distRoot -File -Force |
        Where-Object {
            $_.Extension -eq ".jar" -and
            $_.Name -match '^MechanicianCombat-.*r\d+.*\.jar$'
        } |
        Sort-Object LastWriteTime, Name -Descending)
    $removeDistJars = @($distJars | Select-Object -Skip $buildHistoryKeep)
    foreach ($jarFile in $removeDistJars) {
        $full = Resolve-SafePath $jarFile.FullName $distRoot
        Remove-SafeTarget $full $full
        $removedBuildEntries++
        $removedBuildBytes += [long]$jarFile.Length
    }
}

Write-Host ("Backup entries removed: {0}; estimated bytes: {1:N1} MB" -f
    $removedBackupEntries, ($removedBackupBytes / 1MB))
Write-Host ("Build-history entries removed: {0}; estimated bytes: {1:N1} MB" -f
    $removedBuildEntries, ($removedBuildBytes / 1MB))
Write-Host "Default retention policy: $keep versions per managed backup root."
Write-Host "Default build-history retention: $buildHistoryKeep entries per history set."
