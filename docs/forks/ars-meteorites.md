# Ars Meteorites

`mods/ars-meteorites` is Ars Meteorites 1.2.0 (`9e8daee4`) for Minecraft 26.1.2. A ritual on Ars Nouveau's brazier calls a meteorite for Source.

## The port

| Area | Behavior |
| --- | --- |
| Source | Each shell of blocks appears after it is paid. The brazier saves the progress, also with Source from a relay. |
| Dark Rift | Clears the ground over several ticks and leaves the brazier and protected blocks. |
| Recipes | Built-in ones, data packs in `data/<namespace>/meteorite_recipes/` and those registered by code. A reload replaces only those from data packs. |
| JEI | The server sends the recipes on login and reload. |

## In the pack

[Settings](../pack/configuration.md#ars-meteorites) turn off the built-in recipes. Core has GTO's 22 plain and 26 layered palettes, and the fork adds obsidian, so 49 load.

Without a special item, the ritual uses [stone](../../core/src/main/resources/data/gtoceum_core/meteorite_recipes/stone.json) with iron and gold ore. The item that selects a palette is used up. Source Gems make the meteorite larger, from a radius of 5 up to 50.

Mineralogy's [`MeteoriteFeature`](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/MeteoriteFeature.java) uses these palettes on Saturn Ring. Meteorites appear in one in four chunks with a radius of 3 to 8. [Core](../../core/src/main/java/dev/gtoceum/core/api/space/SpaceDeposits.java) looks up the active Ars Meteorites palettes at placement time.

`.\dev.ps1 port-meteorites` converts the palettes from GTOCore. Run it after a full `verify-pack`, because it needs the pack's registries. The nuke's slot takes industrial TNT, the Mars ice shard's packed ice, and Saturn's palette is chosen by blocks of Far Orbits. The [balance page](../progression/balance.md#meteorites) says what can be had early.

## Building

`.\dev.ps1 build` builds it after Ars Nouveau. Alone, `.\gradlew.bat build` finds the JAR of the neighboring fork, or takes another with `-Pars_nouveau_jar=<path>`.
