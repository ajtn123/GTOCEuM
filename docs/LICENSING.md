# Licensing

Rules for adding files and publishing builds. The [notices](../NOTICE.md) say which file has which license and who made it. Every fork and add-on has a `NOTICE.md` of its own.

## Adding a file

- **Your own work** is MIT in this repository. In a fork or add-on it has that project's license, also the texts that `port-lang` copies there.
- **Source files** start with an SPDX header. `check-tools` requires one in core's Java files.
- **Files ported from GTOCore** keep GTOCore's license. The header names the source file and revision, GTO's Required Notice, the license and the changes. [Example](../core/src/main/java/dev/gtoceum/core/api/machine/part/IRadiationHatch.java)
- **Files without comments**, such as JSON, need a row in the notices that covers their folder.
- **Texts** go into the folder of their license under [localization](../localization/README.md#licensing).
- **Different licenses** stay in separate files.
- **GPL code** cannot go into core or a mod whose code core uses, such as the GregTech, AE2 and Ars Nouveau forks. The GPL forbids the noncommercial limit of core's files. LGPL code is fine.
- **A new source** needs its license text in `LICENSES/`, named by its SPDX ID, its author in `NOTICE.md` and its license in the `license` field of core's `neoforge.mods.toml`.

## Sources

[GTO's license statement](https://github.com/GregTech-Odyssey/GregTech-Odyssey/blob/bbd00a8187b0922cccb82b4bf1b86bed5e249fdc/README.md#license) covers everything by GregTech Odyssey here. It was last read at `bbd00a8` of November 17, 2026.

| Source | License | Use |
| --- | --- | --- |
| GTOCore-Main, current code | PolyForm Noncommercial 1.0.0 since `be76b59c` (October 20, 2026) | Core and Far Orbits. Keep the noncommercial terms out of LGPL and GPL forks. |
| GTOCore-Main, [public code at `4c4e354d`](https://github.com/GregTech-Odyssey/GTOCore-Main/tree/4c4e354d2287be04f1f9ebe92234f104ac60ba3c/src/main/java/com/gtocore) | LGPL-3.0 | Mineralogy's materials, hosts, redistributed veins, planetary features, reservoirs and atmospheres. [Chemistry](../mods/gregtech-chemistry/NOTICE.md) adapts chemical definitions, equipment, Java plant layouts, processing and reactions from `com.gtocore` Java at this revision. |
| GTOCore-Main, textures, models, texts and other assets | CC BY-NC-SA 4.0 | The same, and the quest book's [catalogs](pack/quests.md#catalogs), which use its tooltips. Texts and data written in its code follow both licenses. Some textures come from Darkpuppey's Modded Overhauls and Astral Sorcery with permission given only to GTO. GTO does not list the files, so none of its textures are used. |
| GTOCore's quests: `com/gtocore/data/quest/`, `textures/quest/`, `textures/gui/quest_icons.png`, `ui/questbook.json`, `gtocore.quest.*` | All Rights Reserved | None |
| GTOCore's monitor system, `com.gtocore.common.machine.monitor` | All Rights Reserved | None |
| GTOLib, and the mod selection, configuration and scripts of GTO's modpack | All Rights Reserved | None. Rebuild behavior from how GTOCore uses GTOLib. |
| GTO-Translations | CC BY-NC-SA 4.0 | Core, in a folder of its own under `localization/` |
| GTOCore `3121e23`, the older public repository | LGPL-3.0 | Far Orbits, except third-party art |
| GTO's forks of GregTech, AE2, Ars Nouveau and other mods | That of the original mod | Our fork of the same mod |
| GTOUtils, GTORenders | PolyForm Noncommercial 1.0.0 | Core |
| FastCollection, RecipeSearch, Ad Astra: Rocketed | None given, so All Rights Reserved | None |
| Ars Nouveau | LGPL-3.0 up to `9f77918` | The fork. [Later versions reserve their art and code.](forks/ars-nouveau.md#asset-terms) |
| Stellaris | MIT | Core, Far Orbits and Mineralogy’s five lake definitions |
| Ad Astra | MIT for code, `resources/data/`, shaders and build scripts. All Rights Reserved for everything else. | The MIT part |

Referring to another mod's blocks, items, models or textures by ID copies nothing and is always possible.

Chemistry uses the earlier LGPL Java sources for plant definitions. The pack's external `.mbs` files
and the newer flotation extension stay in Core. The [Chemistry notice](../mods/gregtech-chemistry/NOTICE.md)
credits GT8's base recipes and models and aoi's original equipment and fluid artwork.

## JARs and archives

Every JAR that this workspace builds contains

- `META-INF/NOTICE.md` with the authors, the licenses, GTOCEuM's changes and the address of the source, and
- the text of each license in the `license` field of its `neoforge.mods.toml`, as `META-INF/LICENSES/<SPDX ID>.txt` without `-only` or `-or-later`. LGPL-3.0 also needs the text of GPL-3.0. A text that names its author has the project behind the ID, such as `MIT-Stellaris.txt`.

`.\dev.ps1 build` and `pack` check this, also for JARs inside of JARs. `pack` writes a `NOTICE.md` into each archive. It lists our JARs with their licenses and the commits they were built from, and names the quest texts that are not under the MIT License.

## Publishing

- Publish only `pack.mrpack`. The launcher downloads the pinned mods from Modrinth and CurseForge. `pack-full.zip` and `pack-server.zip` contain these mods, many of which do not allow that, so keep them for yourself.
- Publish for free. GTO allows noncommercial use only.
- Push the commits of all submodules first. The GPL and LGPL require the source of each published JAR, and the archive's notice links to these commits.
- Do not suggest that GregTech Odyssey made or endorses the pack.

## Open points

- GTO does not say which of its files contain [code from five other projects](../NOTICE.md#third-party-code-in-gtocore).
