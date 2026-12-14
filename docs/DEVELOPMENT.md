# Development commands

Run these commands from the repository root in PowerShell 7 on Windows. Helpers use Python 3.11+ with the standard library. Set `GTO_PYTHON` to an interpreter path to override discovery. Gradle tasks require JDK 25. See [setup and pack prerequisites](../README.md) for local forks and packwiz.

## Inspect without starting Java

| Command after `.\dev.ps1` | Result |
| --- | --- |
| `status` | Inventory counts and leading omissions. Machine counts use generated blockstates. |
| `port-diff HEAD^` | Compare the working tree with a commit containing converter reports. Defaults to HEAD. |
| `refs` | Compare local reference checkouts with documented pins without fetching. |
| `diagnose local/dev/verify-pack.log` | Summarize tests, recipe counts, conflicts and errors with line numbers. |
| `check-tools` | Run Python tests and check converter totals, resources, research translations and Java notices. |

The first four commands accept `--json` for detail. For offline CI or Linux use `python3 -B -X utf8 scripts/dev/report.py check-tools`. This needs neither submodules nor the original sources.

## Verify gameplay

```powershell
.\dev.ps1 verify-core gto_research_branches
.\dev.ps1 verify-core
.\dev.ps1 verify-pack
```

Use a test filename without the extension from [test instances](../core/src/gameTest/resources/data/gtoceum_core/test_instance/). Both verification commands accept one test. A full core run builds the jar, checks packaged licenses and runs every test. A full pack run stages mods, runs every test and compares recipe counts before and after reload. Both check the fresh GameTest XML against the requested tests.

Use `verify-pack --build-local` after changing local mods. Use `verify-pack --reuse` only when the current index has already been staged and the jars and configuration are unchanged. The index hash alone cannot detect a rebuilt jar.

Each step overwrites its own log in `local/dev/`. Focused tests use separate logs. Read the summary first, then inspect the indicated lines. Other arguments go straight to Gradle, for example `.\dev.ps1 runClient`.

## Regenerate

Check `.\dev.ps1 refs` and the [source revision](core-port.md) first. The converters read `original/GTOCore-Main`. Save any manual work in generated directories first.

- `port-machines` regenerates machines, runs data generation and copies owned models. The copy step clears the scratch directory `core/src/generated`.
- `port-recipes` regenerates recipes and research branches.
- `port-all` runs both in that order. Run one converter workflow at a time because they share outputs.

Each workflow refreshes localization and reports changes against HEAD. Inspect `git diff --stat` and the changed omission groups. Edit the responsible converter and regenerate to correct generated output. Run `check-tools` and the relevant GameTests before committing.
