# Mods

Which mods the pack uses in place of GTO's, how core connects them, and what players should know when they add others. The [dependency lists](../generated/dependency-forest.md) name every mod of the client and the server with what it needs. See `pack/mods/` for the pins. [AE2 add-ons](ae-addons.md), [configuration](configuration.md) and [transportation](transportation.md) have pages of their own.

## Built from source

| Project | Role |
| --- | --- |
| [GTOCEuM Core](../PORTING.md) | GTO's content as an add-on for GregTech. It replaces the private GTOLib. |
| [GregTech Modern](../forks/gregtech-modern.md) | GTO fork, with [ModularUI](../forks/modularui.md) inside |
| [GregTech Chemistry](../ARCHITECTURE.md#chemistry-and-natural-fluids) | Chemical materials and equipment, reactions, industrial recipes and GT fluid integration |
| [GregTech Mineralogy](../ARCHITECTURE.md#ore-generation) | Ore blocks, veins, replacement rules, reservoirs, lakes and atmospheric resources |
| [Applied Energistics 2](../forks/applied-energistics-2.md) | GTO fork |
| [Ars Nouveau](../forks/ars-nouveau.md) | GTO fork with large jars and Source in ME networks |
| [Better P2P](../forks/better-p2p.md) | Links and names P2P tunnels |
| [Ars Meteorites](../forks/ars-meteorites.md) | Calls meteorites, with 49 palettes in use |
| [Far Orbits](../forks/stellaris.md) | More worlds for Stellaris, replacing Ad Astra Rocketed |
| [CozyUI Modern](../../mods/cozyui-modern/README.md) | Its own look for containers and the HUD, also for parts of JEI, Jade and Xaero's Minimap |
| Pastoral Compat | [Terrain, plants, ores and mineral icons](rendering.md#pastoral-compat) in the style of Pastoral |

## In place of GTO's mods

| GTO | This pack | Notes |
| --- | --- | --- |
| Ad Astra | Stellaris | [Space progression](../core/space.md) |
| Botania, Extrabotany, MythicBotany | [Botania Revived, Extra Botany Revived, Masterful Botany](../forks/botania.md) | |
| Farmer's Delight | Farmer's Delight Neoforged | Cutting an onion over obsidian has a 5% chance to turn it into crying obsidian. |
| Deeper and Darker | [World of Silence](#world-of-silence) | |
| EMI | JEI | Shows research, nanite modules, survey chips and quests |
| MoreMoreLang | Bilingual Tooltips | Core also shows both languages for nested names, fluids and Jade's titles. |
| Item Filters | FTB Filter System | |
| Advanced Backups | FTB Backups 3 | |
| AdvancementNoMore | Advancement Disable | |
| Armor Points ++ | None | Minecraft's armor bar ends at 20 points. |
| NaN Health Fixer | NaNny | [`fml.toml`](../../pack/config/fml.toml) corrects its version range. |
| Oculus | Iris and Sodium | Core adds the overlay sampler that Iris 1.11.4 needs. |
| Open Loader | Global Packs | |
| Xtones Reworked | Rechiseled, with its AE2 add-on | |
| Sophisticated Backpacks | [Portable cells](../core/portable-cells.md) | |
| Building Gadgets, Construction Wands | Effortless Building | Up to 2,000 blocks at once, also from a wireless terminal |
| Chisel, Chipped | Rechiseled | |
| Pipez, More Red, Modular Routers | GregTech, AE2 and redstone | |
| Useful Clipboard | Book and Quill on a lectern | |
| Too Fast | `/gamerule minecraft:player_movement_check false` | Affects all players and elytras. It stays on by default. |
| Fix Experience Bug, Model Gap Fix | Not needed | Minecraft fixed both. |

GTO Seal Runtime, Botarium, Duplicationless and Event Wrapper only served mods that are gone.

## What core adds to other mods

- **Inventory Essentials** skips ghost and hidden slots of GregTech's screens and the view cells of AE2's. The server checks this too. Sorting leaves the slots of GregTech's machines alone. In creative mode, the middle mouse button copies the stack under it, as in vanilla.
- **Just Enough Characters:** Pinyin search in AE2's facility list and the research tree.
- **FTB Ultimine:** Shapeless mining follows adjacent matching blocks. The start is 32 blocks for GregTech tools, 16 for tool parts and 1 for others. Mining hammers, drills on ore and the LV chainsaw on wood give four times that, electric tools twice per tier, spell books 64 to 256. The server's limit always wins. [Equipment protection](configuration.md#ftb-ultimine) keeps machines, network devices and pipes out of the selection.
- **Jade:** vacuum, heat, coil temperature, upgrades and accelerators of machines, and the power of all jobs of a cross-recipe machine. See [ME details](#me-details-in-jade).
- **Apotheosis:** the Gem Filter (eight Livingsteel foils around a steel plate) selects gems by type and purity. Breaker affixes strengthen Ultimine and refill a fluid deposit when mining ore. The Gem of the Royal Family gives ore byproducts at 15% to 40%.
- **Xaero's maps:** the [ME grid map](../core/power.md) and facility list can pin a place for you. The map key opens the normal map.
- **Open Parties and Claims:** monsters and patrols do not appear in claims. Visitors get no extra rights.
- **FTB Teams and Quests:** [quests](quests.md) follow research. Item rewards claimed while dead come after respawning.
- **Corpse, Easy Villagers:** old corpse previews are dropped before they fill memory, but the items stay.
- **End Remastered:** the Witch Eye is an Ender Eye with a Witch Pupil.

### ME details in Jade

Look at a port or array of the [power network](../core/power.md) for its size and energy, and hold the details key for the flow of the last 20 ticks. On an AE2 block of your team, the details list storage mounts and how long the network's devices take per tick. With a charged, linked wireless terminal, Jade shows the network's stock of the block or item you look at.

All of it needs ownership or the team, and permission from every access controller. The server only reads what AE2 already knows and loads no chunks.

## World of Silence

It adds the Otherside. Clear the sculk veins from the portal of an ancient city and light it with Sculk Flint and Steel (four sculk, four sculk shriekers, flint and steel).

The Eye of Harmony needs two products from the Otherside. Make [Resonarium](../../core/src/main/java/dev/gtoceum/core/common/recipe/ResonariumSeed.java) from Resonant Quartz and grow [Soul Crystals](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/CrystalReactions.java) with Echo Grass and a reusable Soul Shelf. Replace both routes before removing the mod.

Core removes the recipe of its Dimension Changer, which would lead to the End without the portal's eyes.

## Client mods

- **I18nUpdateMod:** on a Chinese operating system, it downloads the Chinese texts that other mods lack from the community project CFPAOrg and enables them as a resource pack. The mods in `mods/` bring their own, except the guide of AE2. See its [settings](configuration.md#i18nupdatemod).
- **Toast Control:** hides popups of advancements, recipes and tutorials, also while Sodium Extra's switches for them are on.
- **Sodium Extra:** adds pages to Sodium's video settings that turn off single particles, animations, sky and weather details, fog and popups. With Photon, its fog, sky, sun, moon, stars and cloud height options do nothing, because Photon draws its own.
- **Iris and Sky Aesthetics** share the key O, for the shader screen and the sky editor.
- **Invisible Armor Model:** a resource pack that hides vanilla armor, off by default. Its license does not allow redistribution, so the exports only link to it.
- **Inventory Essentials** sorts with the middle mouse button in the order of the creative menu, without the hotbar. It also moves single items, stacks and whole inventories and refills tools and blocks.

**Performance:** ModernFix, FerriteCore, Lithium, AI Improvements, Clumps, Structure Layout Optimizer, FastWorkbench, FastFurnace, FastSuite, Sodium, ImmediatelyFast, Entity Culling, More Culling, BadOptimizations, Gnetum and spark.

## Fixes for other mods

Core adjusts data and resources at load time. The [client integration pack](../../core/src/main/java/dev/gtoceum/core/client/IntegrationResources.java) uses the installed mods' own resources.

| Mod | Fix |
| --- | --- |
| NeoForge 26.1.2.130 | `HolderSetNamedMixin` makes tag listeners thread-safe. Loading GregTech's vein tags crashed now and then. |
| Apothic Enchanting 2.1.0 | An old list file in `loot_modifiers` is skipped. |
| Apothic Attributes 3.1.0 | The missing caption for the dodge sound |
| OpenBlocks Elevator 1.16.4 | Two broken language files are completed (Czech, British English). |
| Bilingual Tooltips 1.0.1 | Repeated keys in a language file no longer stop it from loading. |
| Jade and Balm | When a translation only supplies the old FML mod description key, the language loader also supplies its value to NeoForge's mod list. |
| ExtendedAE | GuideME shows GregTech's silicon ingot and block in the installed languages. Core omits the old quartz blend page because its recipes are disabled. Without AppliedE, it skips the unregistered EMC interface part's model. |
| Botania | Skip backpack and storage models when their respective Sophisticated mods are absent. Skip unregistered motor and inkwell item models when Create and Thaumaturge are absent, respectively. |
| FTB Library | [Entity icon settings](../../core/src/main/resources/assets/ftblibrary/textures/faces) select faces from existing textures and skins for 50 mobs. |
| Minecraft 26.1.2 | When the client reloads translations, [Core](../../core/src/main/java/dev/gtoceum/core/mixin/ClientLanguageMixin.java) skips a rename if its old key is absent. This applies only to the profiling prompt (`debug.profiling.start.rebindable`) and the lava source conversion rule (`gamerule.lavaSourceConversion`). |

## Known startup messages

| Log entry | Cause and effect in this pack |
| --- | --- |
| Mixin reports that a reference map could not be read | Minecraft 26.1.2 uses Mojang names at runtime. Some mods still request the old name mappings. Check any separate injection or mixin application failure. |
| `Invalid REFMAP JSON in :` followed by an empty reference map for `ae2_toggleable_view_cell.mixins.json` | AE2 Toggleable View Cell 1.0.1 returns an empty filename from `getRefMapperConfig()`. Mixin logs a parse error and continues without that map. |
| Obsolete mod metadata | NeoForge reports old `logoFile` entries during development. Global Packs still declares the deprecated `lowcodefml` loader. These entries belong to the corresponding mod jars. |
| `Error reading pack metadata, attempting fallback type` from `DynamicPackLocator.loadPacks` | LibX 7.0.8 creates pack metadata at runtime with `pack_format` alone. Minecraft 26.1.2 expects `min_format` and `max_format` for these versions and retries with its fallback reader. Check the stack for `org.moddingx.libx` before attributing a warning to LibX. |

## Adding or removing mods

The pack is not tested with other mods. These were in it once and left for the reason given:

| Mod | Why it left |
| --- | --- |
| Hide Experimental Warning | The world list should keep the hint. |
| Building Gadgets 2, Construction Wands Revived | Effortless Building. GTO's [template encoding](../forks/building-gadgets.md) is a feature of its own. |
| Chisel Reborn | Rechiseled |
| Modular Routers, More Red, Pipez | GregTech, AE2 and redstone |
| Sophisticated Backpacks and Core | Portable cells |
| Camera Mod | Extra Botany has a camera. |
| Dungeon Crawl, When Dungeons Arise | More loot than the progression allows for, such as early netherite |
| Hang Glider, Immersive Aircraft | [Travel progression](transportation.md) |
| Inventory Tweaks | Inventory Essentials sorts and refills too. |
| Magnum Torch | [Claims](configuration.md#claim-spawn-protection) stop monsters. |
| Client Tweaks, Crafting Tweaks, Dynamic FPS, Extreme Sound Muffler, FindMe, Measurements, Mouse Tweaks, Overflowing Bars, Particle Muter, Shrink., Sound Control & Manager | Not needed |

- **Moonrise 1.0.3** does not start with Open Parties and Claims.
- **Sodium** stays at 0.9.2, because newer versions refuse Iris 1.11.4, the newest for 26.1.2. **Sodium Extra** stays at 0.9.5 with it, because 0.9.6 needs Sodium 0.9.4.
- **Reese's Sodium Options** is not needed, because Sodium's own settings screen has a sidebar and a search too.
- **C2ME, ScalableLux and AsyncParticles** were only prereleases that change threading.

To test a mod, copy a clean profile, add only that mod with its libraries, and try it in a new world and on a dedicated server with a reload and a restart.
