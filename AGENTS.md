# AGENTS

- Read [status](docs/STATUS.md) first. In each fresh PowerShell session, dot-source `. .\local\dev-env.ps1` from the repository root before running `.\dev.ps1 status` or other development commands.
- If `local\dev-env.ps1` is missing, create it using [development setup](docs/DEVELOPMENT.md#setup) and the installed JDK 25 and uv/Python paths on this machine. Keep environment changes session-only and machine-specific settings in the ignored `local/` directory. Leave secrets out.
- Open [architecture](docs/ARCHITECTURE.md), [porting](docs/PORTING.md) or [development](docs/DEVELOPMENT.md) as needed.
- Preserve gameplay on Minecraft 26.1.2 and NeoForge. Exact behavior and UI parity are optional. Backward compatibility and migration work can wait until the pack is finished. Use the forks’ `-gto` branches for pack-specific internals instead of mixins in core. Ars Meteorites and Far Orbits are pack-specific on their regular branches. Keep shared content in core, addons or data packs.
- Fix generated content in its converter. Run focused GameTests during iteration and verify the full pack for integration changes. Use Conventional Commits.
- Write every `.json5` file as normal JSON: double-quoted keys and strings, no comments and no trailing commas. Keep the `.json5` extension, which the FTB mods need. `check-tools` enforces this.
- Write the pack's own texts, quests included, as YAML in `localization/mit/<language>/` and GTOCore's wording in `localization/gto/<language>/`. Leave out quotes unless YAML needs them. Convert the texts with `.\dev.ps1 port-lang` and never edit the converted files by hand. See [localization](localization/README.md).
- Follow the [licensing rules](docs/LICENSING.md). Preserve per-file licenses and attributions. Resolve clear requirements directly and report unclear terms or blockers.
