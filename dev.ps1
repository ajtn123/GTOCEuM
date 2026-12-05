$ErrorActionPreference = 'Stop'

$candidates = @($env:JAVA_HOME)
$java = Get-Command java -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
if ($java) {
    $candidates += Split-Path -Parent (Split-Path -Parent $java.Source)
}

$jdkDirectories = @(
    (Join-Path $env:ProgramFiles 'Microsoft'),
    (Join-Path $env:ProgramFiles 'Eclipse Adoptium'),
    (Join-Path $env:ProgramFiles 'Java'),
    (Join-Path $PSScriptRoot 'local')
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
$previousGradleHome = $env:GRADLE_USER_HOME
try {
    $env:JAVA_HOME = $jdk
    if (-not $env:GRADLE_USER_HOME) {
        $env:GRADLE_USER_HOME = Join-Path $PSScriptRoot 'local/gradle-home'
    }
    $tasks = if ($args.Count) { $args } else { @('build') }
    & (Join-Path $PSScriptRoot 'core/gradlew.bat') -p (Join-Path $PSScriptRoot 'core') @tasks
    exit $LASTEXITCODE
} finally {
    $env:JAVA_HOME = $previousJavaHome
    $env:GRADLE_USER_HOME = $previousGradleHome
}
