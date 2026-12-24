$ErrorActionPreference = 'Stop'

function Find-ProjectPython {
    # App execution aliases can exist but fail to launch inside the Windows sandbox.
    $roots = @("$HOME\AppData\Local\Python", "$HOME\AppData\Local\Programs\Python", "$env:ProgramFiles")
    $candidates = @($env:GTO_PYTHON, "$env:VIRTUAL_ENV\Scripts\python.exe")
    $candidates += Get-Command python, python3 -All -CommandType Application -ErrorAction SilentlyContinue |
        Where-Object Source -NotLike '*\Microsoft\WindowsApps\*' | Select-Object -ExpandProperty Source
    foreach ($root in $roots) {
        $candidates += Get-ChildItem -LiteralPath $root -Directory -Filter 'python*' -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending | ForEach-Object { Join-Path $_.FullName 'python.exe' }
    }
    $candidates += Get-Command python, py -CommandType Application -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty Source
    foreach ($candidate in ($candidates | Select-Object -Unique)) {
        if (!$candidate -or !(Test-Path -LiteralPath $candidate -PathType Leaf)) { continue }
        try {
            & $candidate -I -B -c 'import sys; sys.exit(sys.version_info < (3, 11))' 2>$null
            if ($LASTEXITCODE -eq 0) { return $candidate }
        } catch { continue }
    }
    throw 'Python 3.11+ is required for project helpers. Set GTO_PYTHON to python.exe.'
}

$quick = @('status', 'port-diff', 'refs', 'diagnose', 'check-tools', 'audit-factory', 'audit-balance', 'port-lang')
$workflows = @('play', 'pack', 'build', 'build-all', 'build-runtime', 'verify-core', 'verify-pack', 'verify-space', 'verify-flight', 'verify-effects', 'verify-logins', 'port-recipes', 'port-machines', 'port-all')
$command = $args[0]
# Keep Gradle's build task available when it is combined with explicit Gradle arguments.
if ($command -eq 'build' -and $args.Count -gt 1) { $command = $null }
if ($command -in ($quick + $workflows)) {
    $python = Find-ProjectPython
    $helper = Join-Path $PSScriptRoot 'scripts/dev/workflow.py'
    if ($command -in $quick) {
        & $python -B -X utf8 $helper @args
        exit $LASTEXITCODE
    }
}

$candidates = @($env:JAVA_HOME)
$java = Get-Command java -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
if ($java) {
    $candidates += Split-Path -Parent (Split-Path -Parent $java.Source)
}

$jdkDirectories = @(
    (Join-Path $env:ProgramFiles 'Microsoft'),
    (Join-Path $env:ProgramFiles 'Eclipse Adoptium'),
    (Join-Path $env:ProgramFiles 'Java')
)
foreach ($directory in $jdkDirectories) {
    if (Test-Path -LiteralPath $directory -PathType Container) {
        $candidates += Get-ChildItem -LiteralPath $directory -Directory -Filter 'jdk-25*' |
            Sort-Object Name -Descending | Select-Object -ExpandProperty FullName
    }
}

$jdk = $candidates | Where-Object {
    $_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin/javac.exe') -PathType Leaf) -and
    (Test-Path -LiteralPath (Join-Path $_ 'release') -PathType Leaf) -and
    (Select-String -LiteralPath (Join-Path $_ 'release') -Pattern '^JAVA_VERSION="25(?:[."+-])' -Quiet)
} | Select-Object -First 1
if (-not $jdk) {
    throw 'JDK 25 is required. Set JAVA_HOME to a JDK 25 installation.'
}

$previousJavaHome = $env:JAVA_HOME
try {
    $env:JAVA_HOME = $jdk
    if ($command -in $workflows) {
        & $python -B -X utf8 $helper @args
        exit $LASTEXITCODE
    }
    $tasks = @($args)
    if ($tasks.Count -eq 0) {
        $tasks = @('build')
    }
    & (Join-Path $PSScriptRoot 'core/gradlew.bat') -p (Join-Path $PSScriptRoot 'core') @tasks
    exit $LASTEXITCODE
} finally {
    $env:JAVA_HOME = $previousJavaHome
}
