param(
    [string]$LogPath = "",
    [string]$CrashDirectory = "",
    [string]$SourceArtifact = "",
    [string]$DeployedArtifact = ""
)

$ErrorActionPreference = "Stop"
if (-not $LogPath -or -not $CrashDirectory) {
    $minecraftRoot = Get-ChildItem -LiteralPath "D:\Game\mc" -Directory |
        Where-Object {
            Test-Path -LiteralPath (Join-Path $_.FullName `
                    ".minecraft\versions\1.21.1-neoforge\1.21.1-neoforge.json")
        } |
        Select-Object -First 1 -ExpandProperty FullName
    if (-not $minecraftRoot) {
        throw "Minecraft test root was not found."
    }
    $versionRoot = Join-Path $minecraftRoot `
        ".minecraft\versions\1.21.1-neoforge"
    if (-not $LogPath) {
        $LogPath = Join-Path $versionRoot "logs\latest.log"
    }
    if (-not $CrashDirectory) {
        $CrashDirectory = Join-Path $versionRoot "crash-reports"
    }
}
$logText = if (Test-Path -LiteralPath $LogPath) {
    Get-Content -LiteralPath $LogPath -Raw
} else {
    ""
}
$logStart = if (Test-Path -LiteralPath $LogPath) {
    (Get-Item -LiteralPath $LogPath).CreationTime
} else {
    [DateTime]::MinValue
}
$crashText = ""
if (Test-Path -LiteralPath $CrashDirectory -PathType Container) {
    $latestCrash = Get-ChildItem -LiteralPath $CrashDirectory -File |
        Where-Object { $_.LastWriteTime -ge $logStart } |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 5
    foreach ($crash in $latestCrash) {
        $crashText += "`n" + (Get-Content -LiteralPath $crash.FullName -Raw)
    }
}
$combined = $logText + "`n" + $crashText

$ownedClassFailures = @()
$ownedClassFailures += [regex]::Matches($combined,
        'NoClassDefFoundError:\s+com/tk/gun/[^\s]+') |
    ForEach-Object Value
$ownedClassFailures += [regex]::Matches($combined,
        'ClassNotFoundException:\s+com\.tk\.gun\.[^\s]+') |
    ForEach-Object Value
$serverTickFailures = @([regex]::Matches($combined,
        'Exception in server tick loop|Ticking (?:block entity|entity)') |
    ForEach-Object Value)
$optionalMixinNoise = @([regex]::Matches($combined,
        'Error loading class: (?:net/combat_roll|com/github/exopandora/shouldersurfing)') |
    ForEach-Object Value)

$artifactOk = $null
if ($SourceArtifact -and $DeployedArtifact) {
    & (Join-Path $PSScriptRoot "verify-artifact.ps1") `
            -SourceArtifact $SourceArtifact `
            -DeployedArtifact $DeployedArtifact | Out-Null
    $artifactOk = $true
}

$report = [ordered]@{
    log = $LogPath
    crashDirectory = $CrashDirectory
    artifactMatched = $artifactOk
    modClassFailures = $ownedClassFailures.Count
    serverTickFailures = $serverTickFailures.Count
    optionalMixinNoise = $optionalMixinNoise.Count
    healthy = $ownedClassFailures.Count -eq 0 -and
            $serverTickFailures.Count -eq 0
}
$report | ConvertTo-Json -Depth 4

if (-not $report.healthy) {
    throw "Runtime health check found mod-owned class-loading or server-tick failures."
}
