# Ars Meteorites port

The `mods/ars-meteorites` submodule pins the `26.1.2` port at `435acc79`. The port uses Ars Meteorites 1.2.0 from the upstream NeoForge `1.21.1` revision `9e8daee4` and targets NeoForge 26.1.2.130 and Java 25. The original recipe data, tablet art, and direction indicator come from that revision. [Pinned source](https://github.com/wanggugu197/Ars-Meteorites/tree/9e8daee4df4f1e0e4e2446cc4b6dcec77afa346a)

## Port decisions

| Area | Behavior |
| --- | --- |
| Ritual and Source | The Ars Nouveau brazier runs both meteorite modes. A shell is placed after its Source cost is paid. The brazier owns and saves ritual progress, including when Source is drawn at a relay. |
| Meteorite placement | Use Minecraft's block update API. The Dark Rift clears terrain over successive ticks and preserves its brazier and protected blocks. Layered models select each palette at its cumulative weight boundary. |
| Recipe registration | Preserve built-in and integration palettes, the `data/<namespace>/meteorite_recipes/` format, and programmatic registration. Datapack reloads replace datapack recipes and retain programmatic registrations. |
| Recipe viewer | The server sends active recipes on join and reload for the pack's JEI integration. |

The Saturn-ring feature, GTO-specific meteorite palettes, and UHV progression belong to GTOCEuM core. The add-on preserves the `RecipeRegistry.MeteoriteType` fields and accessors used by GTOCore's feature. [GTOCore worldgen caller](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/d46c29b4537aaae066daf43c05eec164ba43d5f6/src/main/java/com/gtocore/common/worldgen/feature/MeteoriteFeature.java)

## Local build and pack check

Run `mods/ars-meteorites/gradlew.bat -p mods/ars-meteorites build` with the installed JDK 25. The local build discovers the sibling fork's Ars Nouveau JAR. Set `-Pars_nouveau_jar=<path>` to use a different 26.1.2 Ars Nouveau build.

Both default profiles include Ars Meteorites. The [pack settings](../CONFIGURATION.md#ars-meteorites) disable built-in integrations and keep data recipes enabled. With no special input the ritual uses [GTO's stone palette](../../core/src/main/resources/data/gtoceum_core/meteorite_recipes/stone.json), including GregTech iron and gold ores. Add obsidian for the bundled obsidian, basalt and blackstone mixture. Source Gems increase the radius.

The earlier isolated ritual checks used profiles under `local/meteorites-verification/pack` with Ars Nouveau GTO Edition `f33a3c902`.

The dedicated server registered the tablet recipe and loaded 23 meteorite formulas, including a fixture datapack and a fixture using GTOCore's programmatic registration path. GameTests exercised both modes. They checked an unfunded ritual waiting for Source, exact debits of 2,836 and 64 Source, the inner and outer block palettes, preserved bedrock, and the Dark Rift's brazier after terrain clearance.

The full-pack client entered a fresh world and opened the meteorite recipes in JEI. Full-pack datapack reload stopped in GregTech Modern while cloning recipes that reference the unbound `c:acidic_osmium_solution` fluid tag. GregTech `fa8ab8ef` fixed this, and the full pack's reload smoke test completes. A smaller profile with the same Meteorites, Ars Nouveau GTO, AE2, and JEI JARs completed the reload and refreshed JEI's recipe list. The port also compiled against standalone Ars Nouveau 26.1.2.
