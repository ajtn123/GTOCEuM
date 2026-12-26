# SPDX-License-Identifier: MIT
# Runs scripts/dev.py with the Python and the packages that it needs. `.\dev.ps1 --help` lists the commands.
if (-not (Get-Command uv -ErrorAction SilentlyContinue)) {
    throw 'Install uv first: winget install astral-sh.uv'
}
& uv run --quiet --script "$PSScriptRoot/scripts/dev.py" @args
exit $LASTEXITCODE
