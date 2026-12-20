# Default pack integrations

GTOCEuM targets Minecraft 26.1.2 and NeoForge 26.1.2.130. The default development profiles stage 123 client JARs and 97 server JARs. Core loads separately in development.

| Looking for | Reference |
| --- | --- |
| Installed mods, versions and dependents | [Client lookup](dependency-forest.md#client-lookup) · [Server lookup](dependency-forest.md#server-lookup) |
| Exact downloads, hashes and sides | [Pack index](../pack/index.toml) · [Packwiz pins](../pack/mods/) · [Local builds](../scripts/local-mods.json) |
| Mods players might add to the finished pack | [Optional mod compatibility](mod-compatibility.md) |
| Gameplay differences from GregTech Odyssey | [Upstream integration audit](upstream-integrations.md) · [Fork revisions](UPSTREAM.md) |
| Settings, defaults and reasons | [Configuration](CONFIGURATION.md) |

## Local builds and forks

| Project | How the pack uses it |
| --- | --- |
| [GTOCEuM Core](core-port.md) and [Lib](../lib/README.md) | Core implements pack gameplay as a GregTech add-on. Lib provides shared utilities and synchronization. The private GTOLib dependency is replaced through public APIs and observable behavior. |
| [GregTech Modern](forks/gregtech-modern-gto.md) | The GTO fork supplies machines, materials and pack-specific behavior. It bundles [ModularUI](forks/modularui.md) for machine screens. |
| [Applied Energistics 2](forks/applied-energistics-2.md) | The GTO build replaces the [upstream packwiz pin](../pack/mods/applied-energistics-2.pw.toml) during staging. See [AE2 gameplay](core-ae.md) for storage, crafting, power and wireless access. |
| [Better P2P](forks/better-p2p.md) | Combine an AE2 Memory Card and Network Tool to make the Advanced Memory Card for linking and naming tunnels. |
| [Ars Meteorites](forks/ars-meteorites.md) | The Conjure Meteorites ritual uses the pack's stone palette or the add-on's obsidian formula. |
| [ExtendedAE](../pack/mods/ex-pattern-provider.pw.toml) | The pack uses the published mod. Core handles provider returns and crafting lock release. See [AE2 add-on differences](ae-addons.md). |
| [Ars Nouveau](forks/ars-nouveau-gto.md) | The GTO fork includes large Source jars and optional AE2 Source storage. |
| [Stellaris](../pack/mods/stellaris.pw.toml) and [Far Orbits](forks/stellaris.md) | Replace Ad Astra and Rocketed. Far Orbits adds destinations. Core supplies [surveys, rocket drives and station progression](core-port.md#space-progression). |

See [development commands](DEVELOPMENT.md) for rebuilding and staging.

## Published replacements

| Upstream feature | Default choice | Integration notes |
| --- | --- | --- |
| Botania, Extrabotany and MythicBotany | [Botania Revived](../pack/mods/botania-revived.pw.toml), [Extra Botany Revived](../pack/mods/extra-botany-revived.pw.toml), [Masterful Botany](../pack/mods/masterful-botany.pw.toml) | Keep all three while reviewing mana progression, Gaia encounters, rituals and Alfheim. See [Botania decisions](forks/botania.md). |
| Farmer's Delight | [Farmer's Delight Neoforged](../pack/mods/farmers-delight-neoforged.pw.toml) | The [onion recipe](upstream-integrations.md#mining-and-cutting) works on the board. A pot heated by magma cooks and serves rice before and after a data reload. |
| Deeper and Darker | [World of Silence](../pack/mods/world-of-silence.pw.toml) | The server checks both [progression recipes](#world-of-silence), Sculk Flint and Steel and the disabled Dimension Changer. Two missing spawn egg models now use textures supplied by the mod. |
| EMI | [JEI](../pack/mods/jei.pw.toml) | The [integration audit](upstream-integrations.md) covers GregTech recipes, research, nanite modules, survey chips, quest pages and AE2 transfers. |
| MoreMoreLang | [Bilingual Tooltips](../pack/mods/bilingual-tooltips.pw.toml) | Secondary translations support nested names, AE2 and research searches, fluid tooltips and visible Jade titles. |
| Item Filters | [FTB Filter System](../pack/mods/ftb-filter-system.pw.toml) | The [quest fixture](quest-integration.md) tests a gated exchange. The smart filter test combines an exact item and a tag and verifies both matches and exclusions through an FTB item task. |
| Advanced Backups | [FTB Backups 3](../pack/mods/ftb-backups-3.pw.toml) | The dedicated [restore check](DEVELOPMENT.md) loads a scheduled archive into a separate server and verifies the Quantum Bridge, factory inventories, stored EU, Dyson state, quest timers and undelivered rewards. |
| AdvancementNoMore | [Advancement Disable](../pack/mods/advancementdisable.pw.toml) | A disposable test blocks one namespace while keeping a similarly named namespace and a control advancement. Player defaults are unchanged. |
| Armor Points ++ | [Overflowing Bars](../pack/mods/overflowing-bars.pw.toml) | The two survival HUD captures show stacked health, armor and absorption with 16 toughness. |
| NaN Health Fixer | [NaNny](../pack/mods/nanny.pw.toml) | A scoped [FML override](../pack/config/fml.toml) corrects its version range. GameTests cover NaN damage, healing and absorption. |
| Oculus | [Iris](../pack/mods/iris.pw.toml) and [Sodium](../pack/mods/sodium.pw.toml) | The [shader check](rendering.md) covers GT machines and ME monitor items. With shaders active, core supplies the overlay sampler required by Iris 1.11.4. |
| Open Loader | [Global Packs](../pack/mods/globalpacks.pw.toml) | The login fixture loads a required client resource, a required data pack tag and advancement rules from the instance directories. |
| Spice of Life Classic | [Spice of Life Onion](../pack/mods/spice-of-life-onion.pw.toml) | The food check uses ten distinct foods. Carrot grants a health bonus and retains its history through death. Onion resets its history. See the [food settings](CONFIGURATION.md). |
| Xtones Reworked | [Rechiseled](../pack/mods/rechiseled.pw.toml) | See [building and decoration](#building-and-decoration). |

## Built-in alternatives

| Upstream mod | Current behavior |
| --- | --- |
| [Useful Clipboard](https://www.curseforge.com/minecraft/mc-mods/useful-clipboard) | Two players shared a Book and Quill on a lectern across a dedicated-server restart. |
| Too Fast | A dedicated test rejected a 40-block movement update at the default setting and accepted it with `/gamerule minecraft:player_movement_check false`. This [world rule](https://minecraft.wiki/w/Gamerule) affects every player, including elytra flight. The test did not change pack defaults. |
| Fix Experience Bug | Client and server XP agreed across Nether and Moon travel, anvil use, reconnect and restart. |
| Model Gap Fix | [Minecraft fixed MC-73186](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-11). Client checks covered GT, AE2 and Ars models at multiple angles. |

The early persistence tests excluded GT and the first dedicated checks excluded Ars Nouveau and Ars Meteorites. Use the full release profile when repeating those tests.

## Optimization

The [dependency forest](dependency-forest.md) gives exact builds and sides. See [optional performance mods](mod-compatibility.md#performance-and-rendering) before changing the renderer or chunk system.

| Area | Included projects |
| --- | --- |
| Startup, memory and game logic | ModernFix, FerriteCore, Lithium, AI Improvements, Clumps and Structure Layout Optimizer |
| Recipe lookup | FastWorkbench, FastFurnace and FastSuite |
| Client rendering and HUD | Sodium, ImmediatelyFast, Entity Culling, More Culling, BadOptimizations, Gnetum and Dynamic FPS |
| Profiling | spark |

## Client controls

| Mod | Side | Behavior |
| --- | --- | --- |
| [Sound Control & Manager 1.2](../pack/mods/soundcontrolmanager.pw.toml) | Client | Search recent sounds, preview them and adjust individual volumes. The default O shortcut overlaps with Iris and Sky Aesthetics. Keep the NeoForge pin. CurseForge file 8161803 contains the Fabric build. |
| [Toast Control 10.0.0](../pack/mods/toast-control.pw.toml) | Client | The generated client config suppresses advancement, recipe and tutorial popups by default and allows system toasts. Requires Placebo. |
| [Particle Muter 1.0.1](../pack/mods/particle-muter.pw.toml) | Client | Filter particles by type or mod. The inventory button is hidden by default. Open **Mods → Particle Muter → Config**, or bind **Open Particle Muter** under **Controls → Key Binds → Miscellaneous** and use it in-world. |
| [BetterF3 18.0.2](../pack/mods/betterf3.pw.toml) | Client | Customize the debug display. Shares Cloth Config with Sound Control. |

[Invisible Armor Model 84.0](../pack/resourcepacks/invisible-armor-model.pw.toml) is installed on clients but disabled by default. Enable it above other packs in **Options → Resource Packs** to hide most vanilla worn armor on your client, including armor on other players and mobs. It leaves inventory icons, armor stats, elytra, and turtle shells alone. Modded armor with separate equipment definitions is unaffected. The Modrinth export links to fixyldev’s original download; the upstream archive is all rights reserved and should not be redistributed in a full bundle without permission.

Crafting Tweaks handles the crafting grid. On supported screens, rotate the outside slots, balance ingredient counts, Shift-click Balance to spread a stack, or clear the grid to inventory. Right-click the output for a full stack. Compression requires a crafting grid and an available recipe. GregTech removes some manual compression recipes.

Mouse Tweaks handles repeated right-drag placement, collection of matching stacks by left-dragging with an item, and wheel transfers. Scroll down to send items from the hovered stack or up to pull matching items into it.

Inventory Essentials handles inventory movement. Ctrl-click transfers one item, Ctrl+Shift-click moves matching stacks, and Shift-drag moves stacks under the cursor. Space with left click moves the whole inventory from an occupied slot. Space with right click moves one of each. The mod also refills depleted blocks and replaces broken tools from inventory.

The pack disables Mouse Tweaks’ empty-hand left drag. Inventory Tweaks’ sort and quick-stack buttons are hidden. Fresh profiles leave Inventory Essentials’ sort key unbound so Inventory Tweaks Refoxed handles middle-click with its configured exclusions. Existing profiles keep their key bindings. If both sort actions fire, unbind **Sort Inventory** under **Inventory Essentials** in Controls.

[Upstream integration audit](upstream-integrations.md) covers the slot protections and other gameplay hooks.

FlickerFix keeps finite Night Vision at full brightness until the final second and then fades it out. It does not change the effect duration or general rendering behavior.

## Building and decoration

Effortless Building supplies survival building modes, including walls, slopes, domes, mirrors, arrays, replacement and undo/redo. Defaults allow 2,000 blocks per operation, 64 per axis and 32 blocks of reach. Its AE2 integration can restock materials through a wireless terminal.

Rechiseled handles decorative variants. [Rechiseled: Applied Energistics 2 1.0.1](../pack/mods/rechiseled-applied-energistics-2.pw.toml) adds certus quartz, fluix and sky stone designs. Its Chiseling Pattern Encoder creates patterns for AE2 autocrafting. The reload test crafts the encoder and resolves a block from each family. Check the connected texture preview when changing Fusion or Rechiseled.

## World of Silence

The Otherside adds nine biome definitions, sculk mobs and equipment. Clear sculk veins from the ancient city portal and light it with Sculk Flint and Steel. Its recipe uses four sculk blocks, four sculk shriekers and flint and steel.

- The [Resonarium starter](../core/src/main/java/dev/gtoceum/core/common/recipe/ResonariumSeed.java) autoclaves 16 Resonant Quartz (`world_of_silence:resonant_quarz`), 16 Echo Shard Dust and 1,000 mB of Transcending Matter into one gem. Later upgrades feed Resonarium plasma production.
- [Soul Crystal crystallization](../core/src/main/java/dev/gtoceum/core/data/recipe/classified/Crystallization.java) uses Echo Grass and a reusable Soul-Touched Sculkshelf. Exquisite Soul Crystals feed the Celenegil recipe.

Removing World of Silence from the stable test pack dropped the ported recipe count from 6,826 to 6,824. The supply audit could no longer reach the Eye of Harmony even with a Gaia soul supplied. Replace both inputs and rerun the audit before removing this mod. Core removes the Dimension Changer crafting recipe at load and reload because the item offers direct End travel without the End Remastered portal check. The item stays registered and Sculk Flint and Steel remains craftable.

## Pack fixes

### Client localization

| Source | Pack-side change |
| --- | --- |
| Apothic Attributes 3.1.0 | Supply English and Chinese text for the missing `apothic_attributes.subtitle.dodge` sound caption. |
| OpenBlocks Elevator 1.16.4 | Close the JSON object in the two malformed bundled locales, Czech and British English, as they are read. Both translations loaded in the full client. [Current NeoForge 26.1.2 release](https://www.curseforge.com/minecraft/mc-mods/openblocks-elevator/files/9738049) |
| Bilingual Tooltips 1.0.1 | Read translation files as JSON objects so repeated keys behave like Minecraft's loader. The full client recovered a JEI Chinese tooltip from a previously skipped file. [Current NeoForge 26.1.2 release](https://modrinth.com/mod/bilingual-tooltips/version/zr31Fk2l) |
| Minecraft 26.1.2 | Skip the two missing legacy aliases for the profiling prompt and lava-source gamerule during client reload. Existing translations for the current keys are preserved. |

### Data loading

GTOCEuM Core upgrades these files as they are read, so no third-party files are copied. `LegacyDataFixes` handles legacy loot modifier lists, and `RecipeFixes` handles recipes through NeoForge's `ModifyRecipeJsonsEvent`. The pack smoke test checks them.

| Source | Pack-side change |
| --- | --- |
| Factory Blocks 1.4.2 | Its two Chipped workbench recipes load only when Chipped is installed. Chipped is not in the pack. |
| Apothic Enchanting 2.1.0 | NeoForge 26.1 loads every file in `loot_modifiers` as a modifier, so the old `neoforge:global_loot_modifiers` list file is skipped. Apothic's `warden_tendril` modifier loads from its own file either way. |

### Runtime

| Source | Pack-side change |
| --- | --- |
| NeoForge 26.1.2.130 | `HolderSetNamedMixin` synchronizes tag listener registration and dispatch. Parallel loading of GT ore and bedrock vein biome tags previously caused intermittent `ArrayIndexOutOfBoundsException` failures. |

## Open integration checks

| Area | Finding or remaining check |
| --- | --- |
| Botania | Client item definitions fail to parse, without visible effect. Botania's optional Sophisticated Storage chests and barrels reference Sophisticated Storage's model types, and those items are not registered without that mod, which is not in the pack. |
| Mixin refmaps | The "could not be read" warnings are harmless, because 26.1 runs with Mojang names and nothing is remapped. The single "Invalid REFMAP JSON" error comes from AE2 Toggleable View Cell, whose Mixin config names an empty refmap. It does not come from Apothic. |
| CreativeCore | The initial style lookup can run before the client resource manager exposes `creativecore:gui/default_style.json`. The bundled library catches the missing resource and registers its built-in GUI style. |
| FTB Library entity icons | FTB Library logs missing icon settings for Ars Nouveau, Botania and its add-ons, Stellaris and World of Silence mobs only in development mode, then falls back to its default icon. Players do not see these messages. |
| Endgame rendering | The [build-time artwork](rendering.md) supplies native animations for all 33 upstream model overrides plus reusable material halos. Bespoke multiblock renders and individual sprites can still be refined. |
| Pack gameplay | Follow [project status](STATUS.md) for survival progression and multiplayer checks. Record optional player add-ons in [mod compatibility](mod-compatibility.md). |

Run `./dev.ps1 verify-pack` to stage the default pack and check reloads. After it finishes, run `./dev.ps1 verify-logins` for two clients, JEI and reconnect. See [verification instructions](DEVELOPMENT.md#verify-gameplay).
