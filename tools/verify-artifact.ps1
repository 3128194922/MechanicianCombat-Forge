param(
    [Parameter(Mandatory = $true)]
    [string]$SourceArtifact,
    [Parameter(Mandatory = $true)]
    [string]$DeployedArtifact
)

$ErrorActionPreference = "Stop"
$source = (Resolve-Path -LiteralPath $SourceArtifact).Path
$deployed = (Resolve-Path -LiteralPath $DeployedArtifact).Path
$jarTool = "C:\Program Files\Java\jdk-21\bin\jar.exe"

if (-not (Test-Path -LiteralPath $jarTool -PathType Leaf)) {
    throw "jar tool not found: $jarTool"
}

function Get-ArtifactInfo([string]$path) {
    $entries = @(& $jarTool tf $path)
    if ($LASTEXITCODE -ne 0) {
        throw "Unable to read jar entries: $path"
    }
    [pscustomobject]@{
        Path = $path
        Length = (Get-Item -LiteralPath $path).Length
        Sha256 = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
        Entries = $entries.Count
        Classes = @($entries | Where-Object { $_ -like "*.class" }).Count
        NestedClasses = @($entries | Where-Object { $_ -like "*`$*.class" }).Count
    }
}

$sourceInfo = Get-ArtifactInfo $source
$deployedInfo = Get-ArtifactInfo $deployed
$matches = $sourceInfo.Sha256 -eq $deployedInfo.Sha256 -and
        $sourceInfo.Entries -eq $deployedInfo.Entries -and
        $sourceInfo.Classes -eq $deployedInfo.Classes

[pscustomobject]@{
    Matches = $matches
    Source = $sourceInfo
    Deployed = $deployedInfo
} | ConvertTo-Json -Depth 5

if (-not $matches) {
    throw "Deployed artifact does not match the verified build output."
}
