# AGENTS

- Read [status](docs/STATUS.md) first. In each fresh shell, load the local environment from the repository root before running development commands.
  - On Linux, run `source local/dev-env.sh` in Bash, then `uv run scripts/dev.py status`. Use `uv run scripts/dev.py` for other `.\dev.ps1` commands too.
  - In PowerShell, dot-source `. .\local\dev-env.ps1`, then run `.\dev.ps1 status`.
- If the script for your shell is missing, create it using [development setup](docs/DEVELOPMENT.md#setup) and the installed JDK 25 and uv/Python paths on this machine. Keep environment changes session-only and machine-specific settings in the ignored `local/` directory. Leave secrets out.
- Open [architecture](docs/ARCHITECTURE.md), [porting](docs/PORTING.md) or [development](docs/DEVELOPMENT.md) as needed.
- Preserve gameplay on Minecraft 26.1.2 and NeoForge. Exact behavior and UI parity are optional. Until the first public release, do not add save migrations, old registry aliases or fallback readers for past builds in Core or mods. Preserve current saves, normal reloads and recovery after interruptions. See [porting](docs/PORTING.md#decisions). Use the forks’ `-gto` branches for pack-specific internals instead of mixins in core. Ars Meteorites and Far Orbits are pack-specific on their regular branches. Keep shared content in core, addons or data packs.
- Fix generated content in its converter. Run focused GameTests during iteration and verify the full pack for integration changes. Use Conventional Commits.
- Write every `.json5` file as normal JSON: double-quoted keys and strings, no comments and no trailing commas. Keep the `.json5` extension, which the FTB mods need. `check-tools` enforces this.
- Write our own texts as YAML in `localization/mit/<language>/`: core's, the quests' and, in `mods/<mod ID>.yaml`, those that we add to a mod in `mods/`. GTOCore's wording goes into `localization/gto/<language>/`. Leave out quotes unless YAML needs them, and write numbers as plain digits. Convert the texts with `.\dev.ps1 port-lang` and never edit the converted files by hand. See [localization](localization/README.md).
- Follow the [licensing rules](docs/LICENSING.md). Preserve per-file licenses and attributions. Resolve clear requirements directly and report unclear terms or blockers.
