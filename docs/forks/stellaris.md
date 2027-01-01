# Stellaris and Far Orbits

[Stellaris](https://github.com/st0x0ef/stellaris-2.0) supplies rockets, planets and oxygen in place of GTO's Ad Astra and Ad Astra: Rocketed. The pack uses the released 2.0.12 without a fork. `mods/stellaris-far-orbits` is our add-on with the other worlds, and core has everything that needs GregTech. [Space](../core/space.md) describes the result for players.

## Who has what

| Part | Contents |
| --- | --- |
| Stellaris | The rocket and its modules, Earth, Earth orbit, the Moon, Mars, planet records, oxygen, gravity |
| Far Orbits | Twelve destinations, eleven orbits, terrain, blocks, skies and planet records. It requires Stellaris, Terralith and Lithostitched on both sides. |
| GregTech Mineralogy | GT8 ore blocks, veins, Moon Cheese, special deposits, lakes, reservoirs and atmospheric collection. |
| GregTech Chemistry | GT material fluids, buckets, display names and industrial processing. |
| Core | Drives, fuels and their tiers, surveys, travel rules, suits, space machines, recipes and research. Core activates the pack's ore profiles. |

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
- **Oil lakes** keep their original placement rules and use GT8 oil. Mineralogy replaces the lake features and disables the pumpjack's separate roll in the pack. GT8 rigs extract from Mineralogy's bedrock reservoirs.
- **Oxygen** goes directly from a GT electrolyzer into life support. Chemistry also redirects hydrogen, oil, diesel, fuel and both lunar fluids, including native loot and tags. It removes duplicate processing and pumpjack recipes. The eight drive fuel requirements still belong to Core.
- Its development branch prepares 2.1 with server checks and fuel by distance. Compare them with core's rules when it is out.

## Far Orbits

| Worlds | Source |
| --- | --- |
| Ceres, Ganymede, Io, Enceladus, Titan, Pluto, Barnarda C, each with an orbit | GTOCore `3121e23`, converted by `scripts/port_gto_worlds.py` |
| Saturn Ring (no orbit), Solar Surface with its orbit | GTOCore-Main, by the same script |
| Glacio, Venus, Mercury, each with an orbit | Ad Astra 1.15.21's MIT data, by `scripts/port_ad_astra_worlds.py`. Its mobs, structures and own ores are left out. |

- **Values:** real bodies have published gravity and temperatures. Glacio and Barnarda C keep Ad Astra's and GTO's, and only these two have breathable air. The values of Saturn Ring and the Solar Surface are our own, because GTO's are in the private GTOLib. Water evaporates everywhere except on Barnarda C and Glacio. Orbits have no gravity.
- **Terrain:** GTO's worlds use vanilla's Overworld shape. The value 26.1 needs for it (`preliminary_surface_level`) is built as in vanilla.
- **Far Orbits** adds 24 blocks with recolored Stellaris textures, including Barnarda C logs, leaves, saplings and planks. The Sky Stone is Far Orbits' own, and the Sun's sea is lava.
- **[Viridia](../core/space.md#viridia)** is the name of Barnarda C in the modpack. Far Orbits supplies all eight biomes, the surface rules and the local oak trees. Core assigns water yields, changes the display names and adds the wood's building forms.
- **Skies:** `node scripts/draw_skies.mjs` draws 14 bodies and 12 altitude bars. `--check` compares them.
- **Mineralogy** loads its [planetary veins](../core/ores.md#planetary-pack), special deposits and Moon Cheese together when Core, Stellaris and Far Orbits are all installed. Far Orbits alone registers no ores, cheese or ore placements.

Nine globe textures and `barnard_star.png` of GTO are recolored from Ad Astra, so they cannot be used.

## Building and tests

`.\dev.ps1 build` includes Far Orbits. In `mods/stellaris-far-orbits`:

- `.\gradlew.bat runGameTestServer` checks the data and samples each terrain. It also checks Barnarda C's eight biomes, structure exclusion and local trees without Core.
- `python scripts/make_textures.py <stellaris.jar>` rebuilds the block textures, skies and altitude bars. Use the pinned Stellaris release, Pillow, JDK 25 and Node.js 22.2 or newer.
- `.\gradlew.bat runServer -Pverify` makes every world and checks shape, blocks, water and planet records.

`.\dev.ps1 verify-space` and `verify-flight` test [with core](../DEVELOPMENT.md#tests).
