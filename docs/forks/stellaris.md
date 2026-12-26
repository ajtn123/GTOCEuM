# Stellaris and Far Orbits

[Stellaris](https://github.com/st0x0ef/stellaris-2.0) supplies rockets, planets and oxygen in place of GTO's Ad Astra and Ad Astra: Rocketed. The pack uses the released 2.0.12 without a fork. `mods/stellaris-far-orbits` is our add-on with the other worlds, and core has everything that needs GregTech. [Space](../core/space.md) describes the result for players.

## Who has what

| Part | Contents |
| --- | --- |
| Stellaris | The rocket and its modules, Earth, Earth orbit, the Moon, Mars, planet records, oxygen, gravity |
| Far Orbits | Twelve worlds with orbits, terrain, blocks, skies and planet records. It only needs Stellaris and may be released on its own. |
| Core | Drives, fuels and their tiers, surveys and travel rules, ores and fluids, suits, space machines, recipes, research. It refers to Far Orbits by ID only. |

## Decisions

- **Rocket tiers are Stellaris modules.** GTO's tiers 1 to 7 are drives in the one rocket. Core checks the tier on the server when a player picks a world and again before arrival, which covers the autopilot.
- **One Stellaris version.** Everything builds on the pinned release.
- **Mars comes from Stellaris.** The other worlds are GTO's, plus Glacio, Venus and Mercury from Ad Astra.
- **Licenses in Far Orbits:** its own work is LGPL-3.0. Files under other licenses may be added if those allow redistribution. Each keeps its license and is listed in the [notice](../../mods/stellaris-far-orbits/NOTICE.md). GTO's files make it noncommercial as a whole. [Sources](../LICENSING.md#sources)

## Stellaris 2.0.12

- Planet records are data: dimension, gravity, oxygen, temperature, station, place on the screen and `required_modules`. The last one lists module IDs and cannot say "this drive or a better one", so the tiers do not use it.
- The server accepts any world and charges the same fuel for each. Core adds the checks and the fuels.
- **Shield Module:** Stellaris wants one for Mars, and it only comes from chests of rare moon spheres. Core's [Mars record](../../core/src/main/resources/space/stellaris/data/stellaris/planets/mars.json) leaves it out.
- **Blender renderer:** the release forgets its model layer on NeoForge, so every resource reload fails and Minecraft drops the resource packs. `CoreClientEvents` registers it. Remove that when a release has the fix.
- **Oil lakes** appear in the Overworld, about one in 300 chunks. The pack does not need them.
- Its development branch prepares 2.1 with server checks and fuel by distance. Compare them with core's rules when it is out.

## Far Orbits

| Worlds | Source |
| --- | --- |
| Ceres, Ganymede, Io, Enceladus, Titan, Pluto, Barnarda C, each with an orbit | GTOCore `3121e23`, converted by `scripts/port_gto_worlds.py` |
| Saturn Ring (no orbit), Solar Surface with its orbit | GTOCore-Main, by the same script |
| Glacio, Venus, Mercury, each with an orbit | Ad Astra 1.15.21's MIT data, by `scripts/port_ad_astra_worlds.py`. Its mobs, structures and own ores are left out. |

- **Values:** real bodies have published gravity and temperatures. Glacio and Barnarda C keep Ad Astra's and GTO's, and only these two have breathable air. The values of Saturn Ring and the Solar Surface are our own, because GTO's are in the private GTOLib. Water evaporates everywhere except on Barnarda C and Glacio. Orbits have no gravity.
- **Terrain:** GTO's worlds use vanilla's Overworld shape. The value 26.1 needs for it (`preliminary_surface_level`) is built as in vanilla.
- **Blocks:** 32, with recolored Stellaris textures. [Pastoral Compat](../pack/rendering.md#pastoral-compat) has others. The Sky Stone is Far Orbits' own, and the Sun's sea is lava.
- **Skies:** `node scripts/draw_skies.mjs` draws 14 bodies and 12 altitude bars. `--check` compares them.
- **Added by core:** ore veins instead of the plain ores, Tartarite under the Sun's lava, Moon Cheese on the Moon and the meteorites of Saturn Ring. Moon Cheese can also replace moon sand, which is most of the ground at its height.

Nine globe textures and `barnard_star.png` of GTO are recolored from Ad Astra, so they cannot be used.

## Building and tests

`.\dev.ps1 build` includes Far Orbits. In `mods/stellaris-far-orbits`:

- `.\gradlew.bat runGameTestServer` checks the data and samples each terrain.
- `.\gradlew.bat runServer -Pverify` makes every world and checks shape, blocks, ores, water and planet records.

`.\dev.ps1 verify-space` and `verify-flight` test [with core](../DEVELOPMENT.md#tests).
