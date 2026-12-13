# Ad Astra and Stellaris on Minecraft 26.1.2

## What GTO uses

GTO `0.6.0` pins Ad Astra `1.15.21` and Ad Astra: Rocketed `1.0.5`. Ad Astra supplies rockets 1–4, launch and return, the planet menu, orbital travel, oxygen and temperature systems, and space items and blocks. Rocketed supplies rockets 5–7. GTO's “T8 rocket” is the Space Elevator, which unlocks Barnarda C. The Rocket Assembler and Assembly Line replace standard rocket recipes. GTO provides tier-specific fuels, Heavy Duty Plates, and progression quests. [GTO pack pins](https://github.com/GregTech-Odyssey/GregTech-Odyssey/tree/45d94545865a7fe2582ccefbc0e9e3758ffde6bd/mods) · [Rocket Assembler](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/d46c29b4537aaae066daf43c05eec164ba43d5f6/src/main/java/com/gtocore/data/recipe/classified/RocketAssembler.java) · [Beyond the Stars](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/d46c29b4537aaae066daf43c05eec164ba43d5f6/src/main/java/com/gtocore/data/quest/chapter/BeyondTheStarsChapter.java)

The core also owns the satellite and probe progression, planet discovery, custom star map, GregTech space suits and oxygen distribution integration, expandable station multiblocks, station access, Space Elevator, and Dyson machinery. Ad Astra supplies the travel and environmental APIs under those features. GTO adds destination worldgen, ores and planet-specific resources, custom orbits, the Saturn Ring, and the Solar Surface. [Core space machines](https://github.com/GregTech-Odyssey/GTOCore-Main/tree/d46c29b4537aaae066daf43c05eec164ba43d5f6/src/main/java/com/gtocore/common/machine/multiblock/electric/space) · [Core dimensions](https://github.com/GregTech-Odyssey/GTOCore-Main/tree/d46c29b4537aaae066daf43c05eec164ba43d5f6/src/main/resources/data/gtocore/dimension)

GTO's planet tiers and unlocks live in GTOLib's `Dimension` and `PlanetManagement` (`unlock`, `isUnlocked`, `requiredTier`), which are private. The only references are how GTOCore calls them and GTOLib's compiled Ad Astra mixins in the GTOCore jar (`com/gtolib/mixin/adastra/`).

## Stellaris

The pack pins Stellaris `2.0.11` (2026-11-16), still the latest release on 2026-12-13, with Architectury, ExoConfig, Potentials and Sky Aesthetics `2.2.0`. [Pinned release](https://modrinth.com/project/ItTQpuBn/version/BoKAkIHJ)

What 2.0.11 has:

- One modular rocket with modules, including `RocketModule.CustomFuelModule`, which changes the fuel a rocket takes. It has no rocket tiers.
- Earth, Earth orbit and the Moon. Planet records are data: dimension, gravity, oxygen, temperature, parent planet and station eligibility.
- No server-side travel rules. `TeleportToPlanetPacket` and `SelectPlanetPacket` accept any planet, and launches cost a flat amount of fuel.

The development branch `26.1-dev` is at `2.1.0-alpha-1` (last commit 2026-12-02). Commit `b214a38` ("add planet reaching condition") adds what GTO's progression needs:

- planet records with a `requirements` list, whose types come from a registry that other mods can extend;
- a server-side check in `TeleportToPlanetPacket` that refuses a flight the rocket cannot make and says why;
- `travel.orbit` (the body a planet orbits and its distance, 100 per AU around the Sun), fuel cost by distance, and a tank module that raises capacity.

Mars returns in 2.1 (a 2026-04-07 commit removed it "will be re-added in 2.1"; the 26.1-dev branch has it with basic terrain). No branch, issue or roadmap mentions Venus, Mercury or Glacio. [Stellaris source](https://github.com/st0x0ef/stellaris-2.0)

## Decisions

- **Rocket tiers follow Stellaris** (user decision, 2026-12-13): GTO's tiers 1–7 become rocket modules on Stellaris's rocket, and each destination requires its tier through planet requirements. Wait for 2.1 for the requirement registry and the server-side check instead of adding mixins to 2.0.11. Check that the autopilot path (`SelectPlanetPacket`) is covered.
- **Destinations go in an independent add-on, Stellaris: Far Orbits** (`mods/far-orbits`, mod ID `far_orbits`, [repository](https://github.com/ajtn123/Stellaris-Far-Orbits)). It depends on Stellaris only. It holds what is world content: dimensions, terrain, planet blocks, skies and Stellaris planet records. It may be released on its own later.
- **Everything that needs GregTech stays in core**, with Stellaris as an optional integration: the tier modules and fuels, the requirement types for GTO's discovery and unlocks, ore veins and bedrock fluids on each planet, the space machines and space conditions, suits and oxygen, recipes, research and quests. Core refers to Far Orbits' dimensions by ID only.
- **Far Orbits is LGPL-3.0.** It is converted from GTOCore `3121e23`, the LGPL repository. Content that only GTOCore-Main has (PolyForm Noncommercial), such as the Saturn Ring and the Solar Surface, is written fresh rather than copied. Textures are Stellaris's (MIT), recoloured: Ad Astra's art is reserved and GTO's is noncommercial.
- **Order:** GTO's destinations first, then Glacio, then Venus and Mercury if Stellaris has not added them by then. Use Stellaris's Mars.

## Far Orbits

Done:

- Ceres, Ganymede, Io, Enceladus, Titan, Pluto and Barnarda C, each with an orbit, converted from GTOCore's 1.20.1 data by `scripts/port_gto_worlds.py`. GTO's terrain is vanilla's overworld router; 26.1.2's required `preliminary_surface_level` is rebuilt the way vanilla builds it. Dimension flags became environment attributes, so water still evaporates on every surface except Barnarda C.
- Their 13 blocks: six stones, five regoliths and ash, and Barnarda C's log and leaves, with GTO's properties.
- Stellaris planet records in the 2.0.11 format. Gravity and temperatures are published values; Barnarda C's are chosen for gameplay. Orbits copy Stellaris's Earth orbit. No destination has oxygen.
- Sky Aesthetics configs with GTO's sky colours and the Sun scaled by distance.
- Checks: the GameTest `far_orbits:data` checks the data and samples each surface's terrain noise. `./gradlew runServer -Pverify` generates every destination on a dedicated server and checks terrain, surface blocks, bedrock, water evaporation and the planet records.

Not done:

- `travel` and `requirements` in the planet records, when the pack moves to Stellaris 2.1.
- The Saturn Ring and the Solar Surface with its orbit, written fresh.
- Glacio, then Venus and Mercury.
- Sky objects (planets in the sky) and planet bar textures.
- Core still registers its own copies of the planet blocks (`GTOBlocks`). They move to Far Orbits' IDs when core's Stellaris integration starts.
- Nothing has been flown to yet: rocket travel, landing and return in the pack are untested.

## Core work left

In order:

1. Rebuild GTOLib's `Dimension` and `PlanetManagement` in core: tiers, unlocks and their client sync.
2. Tier rocket modules and GTO's seven fuels, and requirement types for tiers and unlocks, against Stellaris 2.1.
3. Ore veins and bedrock fluids on the new planets.
4. The space environment check (`ISpacePredicateMachine`) and the 16 station machines, the Space Elevator family, probes, satellites and Dyson machines. The vacuum and gravity conditions read Stellaris's planet records.
5. Suits, oxygen and temperature on Stellaris's suit modules and oxygen system.
6. Recipes that use Ad Astra and Rocketed items (about 24 files), research scanning, the star map, the tech tree's space nodes, and later the quests.

Blockers: GTOLib's planet rules must be reverse-engineered; Stellaris 2.1 is unreleased; GTO's textures await GTO's answer. The GameTest server only creates its preset's dimensions, so world checks need a dedicated server.

## Verification

The pinned JAR loaded the existing staged pack's antenna and recipe. A separate dedicated server with the exact Stellaris JAR and its staged dependencies loaded a synthetic orbit from a GTOCEuM datapack. The fixture resolved the external dimension through Stellaris and checked its configured gravity, vacuum, station setting, and oxygen behavior. Far Orbits' destinations pass its own checks on a dedicated server with Stellaris 2.0.11.

The source snapshots are `local/ad-astra-reference` and `local/stellaris-reference`. The first fixture and its server log are under `local/stellaris-verification/`.
