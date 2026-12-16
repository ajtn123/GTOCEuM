param(
    [string] $PackDirectory = (Join-Path $PSScriptRoot '../pack'),
    # Build the local fork mods listed in local-mods.json before staging them.
    [switch] $BuildLocalMods,
    # Use the 26.1-dev NeoForge build in an isolated run directory.
    [switch] $StellarisDev,
    # Stage only the pinned mods.
    [switch] $SkipLocalMods
)

$ErrorActionPreference = 'Stop'
$workspace = Split-Path -Parent $PSScriptRoot
$pack = (Resolve-Path -LiteralPath $PackDirectory).Path
$manifest = Get-Content -LiteralPath (Join-Path $pack 'pack.toml') -Raw
$indexHash = (Get-FileHash -LiteralPath (Join-Path $pack 'index.toml') -Algorithm SHA256).Hash.ToLowerInvariant()
if ($manifest -cnotmatch ('(?m)^hash = "' + $indexHash + '"\r?$')) {
    throw 'Pack index hash does not match pack.toml. Run packwiz refresh first.'
}

$runRoot = Join-Path $workspace "local/pack-runs/$indexHash"
if ($StellarisDev) {
    if ($SkipLocalMods) { throw 'StellarisDev requires local mods.' }
    $runRoot += '-stellaris-dev'
}
$cache = (New-Item -ItemType Directory -Force (Join-Path $workspace 'local/pack-downloads')).FullName
$index = Get-Content -LiteralPath (Join-Path $pack 'index.toml') -Raw
# Only copy paths discovered under the pack's config tree. Check both missing and unindexed files.
$configRoot = Join-Path $pack 'config'
$configHashes = @{}
foreach ($entry in [regex]::Matches($index, '(?m)^file = "(config/[^"\\]+)"\r?\nhash = "([0-9a-f]{64})"\r?$')) {
    $configHashes.Add($entry.Groups[1].Value, $entry.Groups[2].Value)
}
$configFiles = @(
    if (Test-Path -LiteralPath $configRoot -PathType Container) {
        foreach ($file in Get-ChildItem -LiteralPath $configRoot -Recurse -File -Force) {
            $relative = [IO.Path]::GetRelativePath($pack, $file.FullName).Replace('\', '/')
            $hash = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
            if ($configHashes[$relative] -cne $hash) {
                throw "Unindexed or modified pack file $relative. Run packwiz refresh first."
            }
            $configHashes.Remove($relative)
            $relative
        }
    }
)
if ($configHashes.Count) { throw "Missing indexed config files: $($configHashes.Keys -join ', ')" }
$options = Join-Path $pack 'options.txt'
$optionsEntry = [regex]::Match($index, '(?m)^file = "options\.txt"\r?\nhash = "([0-9a-f]{64})"\r?$')
if ($optionsEntry.Success -or (Test-Path -LiteralPath $options)) {
    if (!$optionsEntry.Success -or (Get-FileHash -LiteralPath $options -Algorithm SHA256).Hash -ne $optionsEntry.Groups[1].Value) {
        throw 'Unindexed or modified options.txt. Run packwiz refresh first.'
    }
}
$modEntries = [regex]::Matches($index, '(?m)^file = "((?:mods|resourcepacks)/[^"/\\]+\.pw\.toml)"\r?\nhash = "([0-9a-f]{64})"\r?\nmetafile = true')
$mods = foreach ($entry in $modEntries) {
    $entryPath = Join-Path $pack $entry.Groups[1].Value
    $entryHash = (Get-FileHash -LiteralPath $entryPath -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($entryHash -cne $entry.Groups[2].Value) { throw "Pack index hash mismatch for $entryPath" }
    $metadata = Get-Content -LiteralPath $entryPath -Raw
    $folder = $entry.Groups[1].Value.Split('/')[0]
    $extension = if ($folder -eq 'mods') { 'jar' } else { 'zip' }
    $name = [regex]::Match($metadata, ('(?m)^filename = "([^"\r\n/\\]+\.' + $extension + ')"')).Groups[1].Value
    $side = [regex]::Match($metadata, '(?m)^side = "(client|server|both)"').Groups[1].Value
    $format = [regex]::Match($metadata, '(?m)^hash-format = "(sha1|sha256|sha512)"').Groups[1].Value
    $hash = [regex]::Match($metadata, '(?m)^hash = "([0-9a-f]+)"').Groups[1].Value
    $url = [regex]::Match($metadata, '(?m)^url = "(https://[^"\r\n]+)"').Groups[1].Value
    if (-not $name -or -not $side -or -not $format -or -not $hash) {
        throw "Incomplete download metadata in $entryPath"
    }
    if (-not $url -and $metadata -match '(?m)^mode = "metadata:curseforge"') {
        $fileId = [regex]::Match($metadata, '(?m)^file-id = (\d+)').Groups[1].Value
        if ($fileId.Length -lt 4) { throw "Invalid CurseForge file ID in $entryPath" }
        $cdnFolder = $fileId.Substring(0, $fileId.Length - 3)
        $subfolder = [int]$fileId.Substring($fileId.Length - 3)
        $url = "https://edge.forgecdn.net/files/$cdnFolder/$subfolder/$([uri]::EscapeDataString($name))"
    }
    if (-not $url) { throw "Missing HTTPS download URL in $entryPath" }
    if ($folder -eq 'resourcepacks' -and $side -ne 'client') { throw "Expected a client resource pack in $entryPath" }
    [pscustomobject]@{ Folder = $folder; Name = $name; Side = $side; Format = $format; Hash = $hash; Url = $url; Metafile = Split-Path -Leaf $entryPath }
}
foreach ($folder in 'mods', 'resourcepacks') {
    if (@($mods | Where-Object Folder -eq $folder).Count -ne @(Get-ChildItem (Join-Path $pack $folder) -Filter '*.pw.toml' -File -ErrorAction SilentlyContinue).Count) {
        throw "A $folder metafile is missing from the index. Run packwiz refresh first."
    }
}
$duplicates = $mods | Group-Object Name | Where-Object Count -gt 1
if ($duplicates) { throw "Duplicate mod filenames: $($duplicates.Name -join ', ')" }

# Fork mods built from the submodules under mods/. packwiz cannot pin a local file, so they are listed in
# local-mods.json and copied from their build output. A fork may replace an indexed mod on the same sides.
$localSpecs = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'local-mods.json') -Raw | ConvertFrom-Json
if ($StellarisDev) {
    $localSpecs += [pscustomobject]@{
        name = 'Stellaris 2.1 development build'
        project = 'local/stellaris-reference'
        task = ':neoforge:shadowJar'
        jar = 'neoforge/build/libs/stellaris-26.1.2-neoforge-2.1*.jar'
        side = 'both'
        replaces = 'stellaris.pw.toml'
    }
}
$localMods = @()
$replacedPins = @{}
if (-not $SkipLocalMods) {
    foreach ($localMod in $localSpecs) {
        if ($localMod.replaces) {
            $pin = $mods | Where-Object Metafile -eq $localMod.replaces
            if ($pin) {
                if ($pin.Side -ne $localMod.side) {
                    throw "$($localMod.name): replacement $($localMod.replaces) must be indexed for the same side."
                }
                $replacedPins.Add($pin.Metafile, $pin)
            }
        }
        $project = Join-Path $workspace $localMod.project
        if (-not (Test-Path -LiteralPath (Join-Path $project 'gradlew.bat') -PathType Leaf)) {
            throw "$($localMod.name): $($localMod.project) is not checked out. Run git submodule update --init $($localMod.project)."
        }
        if ($BuildLocalMods) {
            & (Join-Path $project 'gradlew.bat') -p $project $localMod.task
            if ($LASTEXITCODE -ne 0) { throw "$($localMod.name): the $($localMod.task) task failed" }
        }
        $pattern = Join-Path $project $localMod.jar
        $jars = @(Get-ChildItem -Path $pattern -File -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -notmatch '-(sources|javadoc|raw)\.jar$' })
        if ($jars.Count -ne 1) {
            throw "$($localMod.name): expected one JAR at $pattern, found $($jars.Count). Build it, or pass -BuildLocalMods."
        }
        $localMods += [pscustomobject]@{ Side = $localMod.side; Path = $jars[0].FullName }
    }
}

$activePins = $mods | Where-Object { -not $replacedPins.ContainsKey($_.Metafile) }
$failures = $activePins | ForEach-Object -Parallel {
    $mod = $_
    $target = Join-Path $using:cache $mod.Hash
    try {
        if (-not (Test-Path -LiteralPath $target)) {
            $pending = "$target.$([guid]::NewGuid().ToString('N')).partial"
            Invoke-WebRequest -Uri $mod.Url -OutFile $pending -TimeoutSec 60
            if ((Get-FileHash -LiteralPath $pending -Algorithm $mod.Format).Hash -ne $mod.Hash) {
                throw 'Downloaded file hash mismatch'
            }
            Move-Item -LiteralPath $pending -Destination $target -Force
        }
        if ((Get-FileHash -LiteralPath $target -Algorithm $mod.Format).Hash -ne $mod.Hash) {
            throw 'Cached file hash mismatch'
        }
    } catch {
        "$($mod.Name) ($($mod.Url)): $($_.Exception.Message)"
    }
} -ThrottleLimit 8
if ($failures) { throw ($failures -join [Environment]::NewLine) }

# Package authored resource packs from their working trees, including local artwork edits.
# Keep Git, development tools and unrelated local files out of the client distribution.
$localResources = @()
if (-not $SkipLocalMods) {
    foreach ($name in @('cozyui-sequent')) {
        $source = Join-Path $workspace "resources/$name"
        if (!(Test-Path -LiteralPath "$source/pack.mcmeta" -PathType Leaf)) {
            throw "Missing resources/$name. Run git submodule update --init resources/$name."
        }
        $zip = Join-Path $runRoot "$name.zip"
        [IO.Directory]::CreateDirectory($runRoot) | Out-Null
        $stream = [IO.File]::Create($zip)
        try {
            $archive = [IO.Compression.ZipArchive]::new($stream, [IO.Compression.ZipArchiveMode]::Create)
            try {
                $files = @(Get-ChildItem -Path "$source/*" -Include pack.mcmeta,pack.png,README.md,LICENSE*.txt,NOTICE*.txt -File)
                $files += Get-ChildItem -LiteralPath "$source/assets" -File -Recurse
                foreach ($file in $files | Sort-Object FullName) {
                    $path = [IO.Path]::GetRelativePath($source, $file.FullName).Replace('\', '/')
                    [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $file.FullName, $path) | Out-Null
                }
            } finally { $archive.Dispose() }
        } finally { $stream.Dispose() }
        $localResources += $zip
    }
}

foreach ($run in @('client', 'data', 'server', 'gameTestServer')) {
    $side = if ($run -in @('client', 'data')) { 'client' } else { 'server' }
    $destination = (New-Item -ItemType Directory -Force (Join-Path $runRoot "$run/mods")).FullName
    # Reusing a run directory may leave old fork builds or the pin that a fork replaces.
    foreach ($localMod in $localSpecs) {
        $pattern = Join-Path $destination (Split-Path -Leaf $localMod.jar)
        Get-ChildItem -Path $pattern -File | ForEach-Object { Remove-Item -LiteralPath $_.FullName }
    }
    foreach ($pin in $replacedPins.Values) {
        $jar = Join-Path $destination $pin.Name
        if (Test-Path -LiteralPath $jar -PathType Leaf) { Remove-Item -LiteralPath $jar }
    }
    foreach ($mod in ($activePins | Where-Object Side -in @('both', $side))) {
        $target = Join-Path $runRoot "$run/$($mod.Folder)/$($mod.Name)"
        [IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($target)) | Out-Null
        Copy-Item -LiteralPath (Join-Path $cache $mod.Hash) -Destination $target
    }
    foreach ($localMod in ($localMods | Where-Object Side -in @('both', $side))) {
        Copy-Item -LiteralPath $localMod.Path -Destination $destination
    }
    if ($side -eq 'client' -and $localResources.Count) {
        $packDir = [IO.Directory]::CreateDirectory((Join-Path $runRoot "$run/resourcepacks"))
        Copy-Item -LiteralPath $localResources -Destination $packDir.FullName -Force
    }
    if ($run -eq 'client' -and $optionsEntry.Success) {
        $playerOptions = Join-Path $runRoot 'client/options.txt'
        if (!(Test-Path -LiteralPath $playerOptions)) {
            Copy-Item -LiteralPath $options -Destination $playerOptions
        }
    }
    foreach ($relative in $configFiles) {
        $target = Join-Path $runRoot "$run/$relative"
        [IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($target)) | Out-Null
        Copy-Item -LiteralPath (Join-Path $pack $relative) -Destination $target
    }
}
Write-Output $runRoot
