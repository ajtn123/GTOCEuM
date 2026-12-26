# GTOCEuM

> [!IMPORTANT]
> Currently Under Construction

GTOCEuM is an open-source port of GregTech Odyssey gameplay to Minecraft **26.1.2** on NeoForge **26.1.2.130**. The development core uses standard NeoForge mod loading. The development pack pins compatible upstream mods for integration testing.

See the [status](docs/STATUS.md) for what works, the [mods](docs/pack/mods.md) of the pack and the rest of the [documentation](docs/README.md).

## Development

Install a 64-bit JDK 25 and [uv](https://docs.astral.sh/uv/), which gets the right Python by itself. In PowerShell 7, run

```powershell
git submodule update --init --recursive
.\dev.ps1 build
```

The first build downloads and recompiles Minecraft. On macOS and Linux, use `uv run scripts/dev.py <command>` in place of `.\dev.ps1 <command>`.

| Command | Result |
| --- | --- |
| `.\dev.ps1 build` | Build and test core and all mods |
| `.\dev.ps1 play` | Launch the full pack in `local/play-modern/client/` |
| `.\dev.ps1 play --fresh` | Launch a separate clean profile, keeping previous saves |
| `.\dev.ps1 pack` | Build `pack.mrpack` for Prism Launcher → Add Instance → Import |
| `.\dev.ps1 pack --full` | Build `pack-full.zip` with all client files for manual extraction |
| `.\dev.ps1 pack --server` | Build `pack-server.zip` for a dedicated server |
| `.\dev.ps1 check-tools` | Check scripts, texts, licenses and docs without Java |
| `.\dev.ps1 verify-core` | Run core's GameTests |
| `.\dev.ps1 verify-pack` | Run the GameTests in the full pack |

`.\dev.ps1 --help` lists the others. [Development](docs/DEVELOPMENT.md) explains them, and which archives [may be shared](docs/LICENSING.md#publishing). Start with the [architecture](docs/ARCHITECTURE.md) and the [porting guide](docs/PORTING.md) to work on the port.

## Licensing & Credits

* GTOCEuM by aoi
  - [![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
* Gameplay, data and texts ported from [GTOCore](https://github.com/GregTech-Odyssey/GTOCore-Main) by GregTech Odyssey and contributors, for noncommercial use only
  - [![License](https://img.shields.io/badge/License-PolyForm%20Noncommercial%201.0.0-blue.svg)](LICENSES/PolyForm-Noncommercial-1.0.0.txt)
  - [![License](https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-blue.svg)](LICENSES/CC-BY-NC-SA-4.0.txt)
* The forks and add-ons under `mods/` and [Pastoral Compat](resources/pastoral-compat/README.md) have their own licenses, and so do the mods that the pack downloads.

The [notices](NOTICE.md) say which file has which license. The [licensing rules](docs/LICENSING.md) say what may be added and published.

## Workspace

- `core/` builds GTOCEuM Core, the port of GTOCore's gameplay, and its GameTests.
- `mods/` holds forks of dependencies and add-ons that may be released on their own, such as [Stellaris: Far Orbits](docs/forks/stellaris.md).
- `resources/` holds [Pastoral Compat](resources/pastoral-compat/README.md), the textures for the pack's mods.
- `pack/` is the packwiz pack with its settings and quests.
- `localization/` holds the [texts](localization/README.md) by license and language.
- `scripts/` holds the commands behind `dev.ps1`.
- `local/` is ignored by Git. Test runs, logs and reference checkouts are there.
