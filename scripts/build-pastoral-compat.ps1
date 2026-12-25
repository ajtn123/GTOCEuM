# SPDX-License-Identifier: MIT
param(
    [string] $OutputPath = (Join-Path $PSScriptRoot '../local/dev/pastoral-compat.zip')
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
$source = Join-Path $PSScriptRoot '../resources/pastoral-compat'
if (!(Test-Path -LiteralPath "$source/pack.mcmeta" -PathType Leaf)) {
    throw 'Missing Pastoral Compat. Run git submodule update --init resources/pastoral-compat.'
}
$source = (Resolve-Path -LiteralPath $source).Path
# The PNGs are committed. Staging needs neither Node nor a copy of Pastoral.
[string[]] $paths = @('pack.mcmeta', 'pack.png', 'LICENSE', 'NOTICE.md') + @(
    foreach ($file in Get-ChildItem -LiteralPath "$source/assets" -Recurse -File) {
        if ($file.Extension -in '.json', '.png', '.mcmeta') {
            $file.FullName.Substring($source.Length + 1).Replace('\', '/')
        }
    }
)
if ($paths.Count -eq 4) { throw 'Pastoral Compat has no assets.' }
[Array]::Sort($paths, [StringComparer]::Ordinal)
$target = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputPath)
[IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($target)) | Out-Null
$pending = "$target.$([guid]::NewGuid().ToString('N')).partial"
try {
    $zip = [IO.Compression.ZipFile]::Open($pending, [IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($path in $paths) {
            $level = if ($path.EndsWith('.png')) { 'NoCompression' } else { 'Optimal' }
            $entry = $zip.CreateEntry($path, [IO.Compression.CompressionLevel]$level)
            $entry.LastWriteTime = [DateTimeOffset]::new(2000, 1, 1, 0, 0, 0, [TimeSpan]::Zero)
            $bytes = [IO.File]::ReadAllBytes((Join-Path $source $path))
            $stream = $entry.Open()
            try {
                $stream.Write($bytes, 0, $bytes.Length)
            } finally {
                $stream.Dispose()
            }
        }
    } finally {
        $zip.Dispose()
    }
    Move-Item -LiteralPath $pending -Destination $target -Force
} finally {
    if (Test-Path -LiteralPath $pending) { Remove-Item -LiteralPath $pending }
}
