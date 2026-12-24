# Ad Astra and Stellaris on Minecraft 26.1.2

## What GTO uses

GTO `0.6.0` pins Ad Astra `1.15.21` and Ad Astra: Rocketed `1.0.5`. Ad Astra supplies rockets 1–4, launch and return, the planet menu, orbital travel, oxygen and temperature systems, and space items and blocks. Rocketed supplies rockets 5–7. GTO's “T8 rocket” is the Space Elevator, which unlocks Barnarda C. The Rocket Assembler and Assembly Line replace standard rocket recipes. GTO provides tier-specific fuels, Heavy Duty Plates, and progression quests. [GTO pack pins](https://github.com/GregTech-Odyssey/GregTech-Odyssey/tree/3105973d5829e258c7e15246f5a14d4357bd19c5/mods) · [Rocket Assembler](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/d34d140894a8a2defa3e64317cc43a0f89cb8eeb/src/main/java/com/gtocore/data/recipe/classified/RocketAssembler.java) · [Beyond the Stars](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/d34d140894a8a2defa3e64317cc43a0f89cb8eeb/src/main/java/com/gtocore/data/quest/chapter/BeyondTheStarsChapter.java)

The core also owns the satellite and probe progression, planet discovery, custom star map, GregTech space suits and oxygen distribution integration, expandable station multiblocks, station access, Space Elevator, and Dyson machinery. Ad Astra supplies the travel and environmental APIs under those features. GTO adds destination worldgen, ores and planet-specific resources, custom orbits, the Saturn Ring, and the Solar Surface. [Core space machines](https://github.com/GregTech-Odyssey/GTOCore-Main/tree/d34d140894a8a2defa3e64317cc43a0f89cb8eeb/src/main/java/com/gtocore/common/machine/multiblock/electric/space) · [Core dimensions](https://github.com/GregTech-Odyssey/GTOCore-Main/tree/d34d140894a8a2defa3e64317cc43a0f89cb8eeb/src/main/resources/data/gtocore/dimension)

GTO's planet tiers and unlocks live in GTOLib's `Dimension` and `PlanetManagement` (`unlock`, `isUnlocked`, `requiredTier`), which are private. The only references are how GTOCore calls them and GTOLib's compiled Ad Astra mixins in the GTOCore jar (`com/gtolib/mixin/adastra/`).

## Stellaris

The pack pins Stellaris `2.0.11` (2026-11-16), still the latest release on 2026-12-14, with Architectury, ExoConfig, Potentials and Sky Aesthetics `2.2.0`. [Pinned release](https://modrinth.com/project/ItTQpuBn/version/BoKAkIHJ)

What 2.0.11 has:

- One modular rocket with modules, including `RocketModule.CustomFuelModule`, which changes the fuel a rocket takes. It has no rocket tiers.
- Earth, Earth orbit and the Moon. Planet records are data: dimension, gravity, oxygen, temperature, parent planet and station eligibility.
- No server-side travel rules. `TeleportToPlanetPacket` and `SelectPlanetPacket` accept any planet, and launches cost a flat amount of fuel.

The development branch `26.1-dev` is at [`2.1.0-alpha-1` at `99a574b4`](https://github.com/st0x0ef/stellaris-2.0/tree/99a574b40a6ff1a66804af37c896bb4645298f4c) (2026-12-02). Commit `b214a38` ("add planet reaching condition") adds what GTO's progression needs:

- planet records with a `requirements` list, whose types come from a registry that other mods can extend;
- a server-side check in `TeleportToPlanetPacket` that refuses a flight the rocket cannot make and says why;
- `travel.orbit` (the body a planet orbits and its distance, 100 per AU around the Sun), fuel cost by distance, and a tank module that raises capacity.

Mars returns in 2.1 (a 2026-04-07 commit removed it "will be re-added in 2.1"; the 26.1-dev branch has it with basic terrain). No branch, issue or roadmap mentions Venus, Mercury or Glacio. [Stellaris source](https://github.com/st0x0ef/stellaris-2.0)

## Decisions

- **Rocket tiers follow Stellaris** (user decision, 2026-12-13): GTO's tiers 1–7 become rocket modules on Stellaris's rocket, and each destination requires its tier through planet requirements. Develop against the [local 2.1 build](../DEVELOPMENT.md#stellaris-development-profile) for the requirement registry and server-side checks. Check that the autopilot path (`SelectPlanetPacket`) is covered.
- **Destinations go in an independent add-on, Stellaris: Far Orbits** (`mods/stellaris-far-orbits`, mod ID `stellaris_far_orbits`, [repository](https://github.com/ajtn123/Stellaris-Far-Orbits)). It depends on Stellaris only. It holds what is world content: dimensions, terrain, planet blocks, skies and Stellaris planet records. It may be released on its own later.
- **Everything that needs GregTech stays in core**, with Stellaris as an optional integration: the tier modules and fuels, the requirement types for GTO's discovery and unlocks, ore veins and bedrock fluids on each planet, the space machines and space conditions, suits and oxygen, recipes, research and quests. Core refers to Far Orbits' dimensions by ID only.
- **Far Orbits' own work is LGPL-3.0, and it may ship files under other licenses that allow redistribution** (user decision, 2026-12-13), such as GTO's CC BY-NC-SA 4.0 assets and GTOCore-Main's PolyForm Noncommercial data. Each such file keeps its license and is listed in its `NOTICE.md`. Noncommercial files make Far Orbits noncommercial in practice. Its content comes from GTOCore `3121e23` (LGPL), GTOCore-Main `c63ceb70` (noncommercial), Ad Astra 1.15.21's data (MIT) and Stellaris (MIT). See [Licenses](#licenses).
- **Order:** GTO's destinations first, then Glacio, then Venus and Mercury if Stellaris has not added them by then. Use Stellaris's Mars.

## Far Orbits

Done:

- Ceres, Ganymede, Io, Enceladus, Titan, Pluto and Barnarda C, each with an orbit, converted from GTOCore's 1.20.1 data by `scripts/port_gto_worlds.py`. GTO's terrain is vanilla's overworld router; 26.1.2's required `preliminary_surface_level` is rebuilt the way vanilla builds it. Dimension flags became environment attributes, so water still evaporates on every surface except Barnarda C.
- The Saturn Ring (floating rock, no orbit) and the Solar Surface (a lava sea) with its orbit, from GTOCore-Main by the same script. Ad Astra's Sky Stone became Far Orbits' own block, and Blazing Pyrotheum became lava. The Saturn Ring's meteorites (Ars Meteorites types) and the Solar Surface's tartarite blobs (a GregTech ore) need other mods and are left for core.
- Glacio, Venus and Mercury, each with an orbit, from Ad Astra 1.15.21's MIT data by `scripts/port_ad_astra_worlds.py`. Their ores drop vanilla minerals and smelt like vanilla's. Ad Astra's mobs, structures, and calorite and ice shard ores need its items and art and are left out; vanilla basalt columns replace the infernal spires. Glacio keeps Ad Astra's breathable air; water evaporates on Venus and Mercury.
- 32 blocks including planetary stones, regoliths, sands and ores, Barnarda C's log and leaves, Sky Stone, Moon Cheese Ore and Cheese Block. Players can eat cheese or pack nine pieces into a block.
- Stellaris planet records in the 2.0.11 format, with planet bars. Real bodies use published gravity and day and night temperatures (user decision, 2026-12-14). The fictional Barnarda C and Glacio keep GTO's and Ad Astra's values from GTOCore `3121e23` and Ad Astra; their single temperature is the midpoint of the range, which is the average over a Stellaris day. Oxygen follows GTO: Glacio and Barnarda C have breathable air. Orbits have no gravity, as in GTO. GTOCore-Main moved these values into GTOLib, which is closed, so later changes by GTO are unknown. The Saturn Ring and the Solar Surface have no usable GTO record; their values are chosen for gameplay.
- Sky Aesthetics configs with GTO's sky colours and the Sun scaled by distance. Jupiter, Saturn and Charon appear over their moons and the Saturn Ring, and each orbit shows the body below.
- Textures recoloured from Stellaris's (MIT): blocks, ores, sky bodies and planet bars.
- Checks: the GameTest `stellaris_far_orbits:data` checks the data and samples each destination's terrain noise. `./gradlew runServer -Pverify` generates every destination on a dedicated server and checks terrain shape, surface blocks, bedrock, ores, water evaporation and the planet records.
- Renamed (user decision, 2026-12-13): folder and jar `stellaris-far-orbits`, mod ID `stellaris_far_orbits`, display name Stellaris: Far Orbits.

Not done:

- `travel` and `requirements` in the planet records, when the pack moves to Stellaris 2.1.
- GTO's own textures for the planet blocks and skies, in place of the recoloured Stellaris ones, once their provenance is settled.
- Core adds Tartarite beneath Solar Surface lava and replaces standalone ore features on Glacio, Venus and Mercury with GregTech veins. Fresh server worlds contained Tartarite in chunk `(9, 0)` on stable seed 271828 and `(0, 3)` on development seed 314159. Saturn Ring meteorites remain open.
- Both seeds generated Moon Cheese Ore and Cheese Blocks at Y 84. The Moon layer and the cheese vein share a replaceable block tag because Stellaris fills most terrain at Y 84–94 with moon sand. Ordinary material ores still require a registered stone prefix.
- Core still registers its own copies of the planet blocks (`GTOBlocks`). They move to Far Orbits' IDs when core's Stellaris integration starts.
- Inspect the Far Orbits skies, sky bodies, planet bars and textures in a client. The automated lunar trip does not cover those visuals.

## Licenses

What each source allows, for Far Orbits and core:

| Source | License | Usable | Blocked |
| --- | --- | --- | --- |
| Stellaris | MIT | Everything, including the unreleased 2.1 code | — |
| Ad Astra | Terrarium License v1: files under `resources/data/`, shaders, build scripts and source are MIT; everything else is All Rights Reserved | Code and all data: the Mars, Venus, Mercury and Glacio dimensions, biomes, noise, density functions, features, carvers, structures and their `.nbt` files, planet records, recipes, tags | Textures, models, blockstates, language files, sounds, GUI and sky art, rocket and suit art |
| Ad Astra: Rocketed | No license, so All Rights Reserved; its rockets use Ad Astra's art with Ad Astra's permission to Rocketed | Nothing; only the idea of three more tiers | Code, the tier 5–7 rocket models and textures |
| GTOCore `3121e23` | LGPL-3.0 for the whole repository | Code and data. Far Orbits' destinations come from it | Third-party art it may contain (see below) |
| GTOCore-Main code | PolyForm Noncommercial 1.0.0 with a Required Notice | Code and data in core and Far Orbits, noncommercially | — |
| GTOCore non-code assets | CC BY-NC-SA 4.0 | GTO's own textures, models and texts, with attribution and the same license | Art GTO derived from reserved sources |
| GTOCore quest data | All Rights Reserved | — | `data/quest/**`, quest textures, `questbook.json`, `gtocore.quest.*` language keys |
| GTOLib | Closed source, All Rights Reserved | Behavior, rebuilt from how GTOCore uses it | `Dimension`, `PlanetManagement`, the space machine interfaces, and its 13 Ad Astra mixins |
| GTO pack repository | All Rights Reserved | — | FTB Quests chapters, `config/openloader` language overrides, configs and scripts |
| Third-party art in GTOCore | Each its own; Darkpuppey's Modded Overhauls and Astral Sorcery are used with permission given to GTO only | — | Those files, which GTO does not list |

Image comparisons against Ad Astra, Stellaris and vanilla textures (2026-12-13):

- GTO's nine globe textures (`assets/ad_astra/textures/block/globe/`) are recolours of Ad Astra's globes on Ad Astra's layout, and `textures/environment/barnard_star.png` is a recolour of Ad Astra's sun. They are blocked, as are GTO's `ad_astra` globe and flag models.
- GTO's planet stones, regoliths and sky planet textures match nothing closely; Titan's sky texture is the nearest, at 0.66 against Ad Astra's Mars. They look like GTO's own work, but the comparison could not rule out the unlisted permission-only art. Ask GTO before shipping them, or accept that risk.

## Core work left

In order:

1. Expand [planetary verification](../core-port.md#space-progression) beyond the two tested seeds.
2. Verify the travel screen with native Far Orbits records. [Team scanning and drive requirements](../core-port.md#space-progression) use shared checks in core. The 2.1 integration adds failures to `PlanetAccess.checkRequirements` and preserves existing planet data. Standalone data-defined requirement types remain future work.
3. Check survival acquisition of satellite and elevator components. The [photovoltaic values](../core-port.md#photovoltaics) for Saturn Ring and both solar dimensions are pack defaults.
4. Exercise the 36-array Pluto grid over multiplayer unloads and reconnects. The automated run covers 400 ticks with 27 switches.
5. Check warning visibility alongside other mods’ notifications. The shared shelter fixture checks a survival occupant for damage and the translated warning after a breach in Saturn’s Ring.
6. Finish replacement ingredients. The [tech chapters](../quest-integration.md) guide players to each destination, and the star map reports team progress for rockets, the elevator and probe reception.

Rebuild GTOLib's planet rules from public call sites. The local Stellaris 2.1 alpha allows development ahead of release. GTO texture provenance remains unconfirmed. The GameTest server only creates its preset's dimensions, so full world checks need a dedicated server.

## Verification

The client uses supplied ingredients to launch the satellite, run the powered Moon scan and board the elevator both ways. It displays the warning captured from a breached shelter. The rocket fixture records both touchdowns. Still captures cannot cover every frame of a dimension change.

The [development profile](../DEVELOPMENT.md#stellaris-development-profile) loaded Stellaris 2.1.0-alpha-1 from commit `99a574b4` with Far Orbits `9c1bf53`. Far Orbits' data and terrain noise GameTest passed. The staged pack passed all 96 tests on both 2.0.11 and the alpha, retaining 6,824 and 6,827 recipe IDs respectively through reload. The dedicated pack server found natural GregTech ore and valid deposit yields on both profiles. Simulated players exercised the server transfer to the Moon and a round trip between a powered elevator and a station in Earth orbit. The dedicated checks also form the six industrial modules, run an MK1 probe, reject a blocked receiver, check lunar ore quantities and reject mining in orbit. The dedicated tests also cover orbital sail output, engineering crystals, launch accounting, Dyson sphere persistence and probe bonuses. The 2.1 check inspects native orbit parents and all mapped origin and destination pairs. Far Orbits provides 12 surface records centered on Stellaris's Sun and 11 orbital records at distance one. Moons without a parent dimension use distinct radial distances. Glacio and Barnarda C use gameplay distances of 5,000 and 6,500 units. Both profiles exercise the helmet seal and oxygen conversion.

The [survival flight check](../DEVELOPMENT.md) starts a graphical survival client. It equips a Stellaris helmet with a tier 3 oxygen module, a Nano chestplate and Quantum leggings and boots. The integrated server also builds a room beneath a clear sky in Saturn’s Ring, powers an oxygen distributor and checks the interior, the exterior and a breached roof. The fixture disables natural monster spawning and excludes arrows to isolate flight damage, grants a team scan and supplies two pads, each with a tier 1 rocket and a 2,000 mB GT Rocket Fuel cell. The rocket must return the empty cell. The client sends the launch input, waits for the countdown, ascent and destination screen, opens the star map, selects Saturn Ring and Barnarda C, closes the map and sends the lunar destination packet. It holds braking thrust until touchdown and checks health and oxygen use on the Moon. The return leg repeats the launch and descent. The test doesn't craft the equipment, click the final destination or recover the rocket from the lander. If the pilot is still waiting for the lander to spawn, the server sends the passenger list with the spawn bundle. The flight check fails on unknown-entity passenger warnings. The client advances the transition fade by elapsed time over 1.5 seconds to keep low frame rates from prolonging the dark overlay.

With Xaero's Minimap installed, the Stellaris altitude bar and marker use the edge opposite the minimap's horizontal anchor. They stay at the left when the map is anchored to the right. The flight check records four flight screenshots and two star map views for visual review.

Stellaris `2.1.0-alpha-1` registers a blender renderer without its NeoForge model layer. This caused Minecraft to drop selected resource packs on startup. Core registers the missing layer only for this alpha. Recheck the workaround on the next Stellaris update.

The pinned JAR loaded the existing staged pack's antenna and recipe. A separate dedicated server with the exact Stellaris JAR and its staged dependencies loaded a synthetic orbit from a GTOCEuM datapack. The fixture resolved the external dimension through Stellaris and checked its configured gravity, vacuum, station setting, and oxygen behavior. Far Orbits' destinations pass its own checks on a dedicated server with Stellaris 2.0.11.

The source snapshots are `local/ad-astra-reference` and `local/stellaris-reference`. The first fixture and its server log are under `local/stellaris-verification/`.
