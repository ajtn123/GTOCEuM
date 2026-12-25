# GTOCEuM

> [!IMPORTANT]
> Currently Under Construction

GTOCEuM is an open-source port of GregTech Odyssey gameplay to Minecraft **26.1.2** on NeoForge **26.1.2.130**. The development core uses standard NeoForge mod loading. The development pack pins compatible upstream mods for integration testing.

See [default mod integrations](docs/mod-integration.md) for the bundled features and [optional mod compatibility](docs/mod-compatibility.md) for removed mods and planned add-on tests.

## Development

Start with [project status](docs/STATUS.md), [architecture](docs/ARCHITECTURE.md), [development commands](docs/DEVELOPMENT.md) and the [porting lookup](docs/PORTING.md). Run `.\dev.ps1 status` for current counts and `.\dev.ps1 check-tools` for offline checks.

Install a 64-bit JDK 25. On Windows, `dev.ps1` checks `JAVA_HOME`, `PATH`, and common JDK installation directories. Gradle uses the shared `~/.gradle` cache by default.

```powershell
.\dev.ps1 build
.\dev.ps1 runGameTestServer
.\dev.ps1 runData
.\dev.ps1 runClient
```

After initializing the submodules, use `.\dev.ps1 build` for the first build of all nine projects. After that, `.\dev.ps1` without arguments builds only core.

On macOS or Linux, set `JAVA_HOME` and run the same tasks with `./gradlew` from `core/`. Build output goes to `core/build/libs/`. Each development run has its own directory under `core/run/`. The headless GameTest writes `core/run/gameTestServer/gametest-report.xml`.

Run `.\dev.ps1 build` to publish ModularUI, GregTech Modern, AE2 and Ars Nouveau to the workspace’s `local/maven` and build core. Pack runs load the staged mods. Staging skips sources and Javadoc JARs. See [AE2 gameplay and controls](docs/core-ae.md).

The first build downloads and recompiles Minecraft. If NeoForm reports a write error while compiling `package-info.java` in a sandboxed Windows shell, run the build from a regular PowerShell session.

## Play and package

From PowerShell 7 with JDK 25 and Python 3.11+, run `git submodule update --init --recursive` once. These commands refresh the required local builds automatically.

| Command | Result |
| --- | --- |
| `.\dev.ps1 play` | Launch the full pack in `local/play-modern/client/` |
| `.\dev.ps1 play --fresh` | Launch a separate clean profile, keeping previous saves |
| `.\dev.ps1 pack` | Build `pack.mrpack` for Prism Launcher → Add Instance → Import |
| `.\dev.ps1 pack --full` | Build `pack-full.zip` with all client files for manual extraction |
| `.\dev.ps1 pack --server` | Build `pack-server.zip` for a dedicated server |

See [profiles and archive contents](docs/DEVELOPMENT.md#play-and-package) before sharing a build.

Fresh clients enable [Pastoral Compat](resources/pastoral-compat/README.md) above [Pastoral](https://modrinth.com/resourcepack/pastoral). Existing profiles keep their selections. Build the [standalone terrain pack](docs/rendering.md#pastoral-compat) with `./scripts/build-pastoral-compat.ps1`.

## Pack smoke test

In PowerShell 7, `stage-pack.ps1` checks pack and download hashes, then installs the pinned mods and [pack configuration](docs/CONFIGURATION.md) into separate client and server development profiles under `local/pack-runs/`. It also stages local builds of GregTech Modern, Ars Nouveau GTO Edition, Applied Energistics 2 GTO Edition, Better P2P, Ars Meteorites and Stellaris Far Orbits. Clients also receive [CozyUI Modern](mods/cozyui-modern/README.md), [Pastoral](https://modrinth.com/resourcepack/pastoral) and [Photon](https://modrinth.com/shader/photon-shader). The AE2 fork replaces the upstream AE2 pin in these profiles. Pass `-BuildLocalMods` to build the forks. It uses the workspace runtime build, which publishes ModularUI before GregTech and builds the staged JARs using each fork’s wrapper. Pass `-SkipLocalMods` to stage only the pinned mods, including upstream AE2.

```powershell
$runRoot = .\scripts\stage-pack.ps1
.\dev.ps1 runGameTestServer runData "-Pgame_run_root=$runRoot"
```

## Licensing & Credits

* GTOCEuM by aoi
  - [![License](https://img.shields.io/badge/License-MIT-blue.svg?style=flat-square)](LICENSE)
* Gameplay, data and texts ported from [GTOCore](https://github.com/GregTech-Odyssey/GTOCore-Main) by GregTech Odyssey and contributors, for noncommercial use only
  - [![License](https://img.shields.io/badge/License-PolyForm%20Noncommercial%201.0.0-blue.svg?style=flat-square)](LICENSES/PolyForm-Noncommercial-1.0.0.txt)
  - [![License](https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-blue.svg?style=flat-square)](LICENSES/CC-BY-NC-SA-4.0.txt)
* The forks and add-ons under `mods/` and [Pastoral Compat](resources/pastoral-compat/README.md) have their own licenses, and so do the mods that the pack downloads.

The [notices](NOTICE.md) say which file has which license. The [licensing rules](docs/LICENSING.md) say what may be added and published.

## Workspace

- `core/` builds GTOCEuM Core, the port of GTOCore's gameplay, and its GameTests. [GTOCore port](docs/core-port.md)
- `localization/` holds the texts of everything this repository builds as YAML, sorted by license and language, and the language files that scripts write from them. [Localization](localization/README.md)
- `pack/resourcepacks/` and `pack/shaderpacks/` pin the client ZIPs. The procedural chest theme lives in `mods/cozyui-modern/`.
- `pack/` contains the packwiz manifest and the file index. Run `packwiz list` and `packwiz refresh` from that directory. On the current Windows workspace the CLI is also available as `..\local\tools\packwiz.exe` from `pack/`. [packwiz installation](https://packwiz.infra.link/installation/)
- `mods/` holds dependency forks as they enter development, and add-ons that may be released on their own, such as Stellaris: Far Orbits (`mods/stellaris-far-orbits`), which adds GTO's destinations to Stellaris.
- Git ignores `local/`, which holds port plans, workstation tools and reference checkouts under `local/original/`.
