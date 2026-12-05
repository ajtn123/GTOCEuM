# NeoForge 26.1.2 mod integration

The reference pack is GregTech Odyssey at `45d9454`. This pass used Minecraft 26.1.2, NeoForge 26.1.2.130, and Java 25. The target is fresh-world gameplay.

## Native baseline

Commit `2fc2671` pins 85 JARs from 78 original projects and 7 newly required dependencies. The content and library group loaded first. The full native group then passed the NeoForge server-side GameTest and client-side data initialization with 85 client JARs and 73 server JARs. Each pin has a publisher file ID and an exact 26.1.2 NeoForge tag. The AE2 add-ons use upstream AE2 and GuideME beta builds. GTO-specific AE2 behavior remains in the port backlog.

The development pack stages client-only mods on the client. Sodium is the scoped exception to the optimization exclusion because Iris requires it. The current development pack uses the GTOCEuM bootstrap core.

### Regular upstream versions for GTO forks

Checked CurseForge and Modrinth for regular upstream artifacts tagged Minecraft 26.1.2 and NeoForge on December 4, 2026. The three matching upstream artifacts already appear in the development lock.

| Upstream mod | 26.1.2 development pack selection |
| --- | --- |
| Applied Energistics 2 | Regular AE2 26.1.14-beta. [Publisher file](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2/files/9676909) |
| ExtendedAE | Regular ExtendedAE 1.1.1. [Publisher file](https://www.curseforge.com/minecraft/mc-mods/ex-pattern-provider/files/9746796) |
| Building Gadgets | Regular Building Gadgets 2 26.1.2.4. [Publisher file](https://www.curseforge.com/minecraft/mc-mods/building-gadgets/files/9964568) |
| GregTech CEu Modern | A compatible upstream artifact is still pending. The upstream NeoForge files target 1.21.x. [Publisher files](https://modrinth.com/mod/gregtechceu-modern/versions) |
| Botania | Botania Revived remains the selected base. No matching release was found on the official Botania project. [Official Botania files](https://www.curseforge.com/minecraft/mc-mods/botania/files/all) |
| Ars Nouveau | Build A Spell remains the selected replacement. The official NeoForge release line targets 1.21.x. [Publisher files](https://www.curseforge.com/minecraft/mc-mods/ars-nouveau/files/all) |
| EMI | JEI remains the selected recipe viewer. The official NeoForge release line targets 1.21.1. [Publisher files](https://modrinth.com/mod/emi/versions) |

## Retained replacement trials

The development manifest adds 21 replacement candidates and 10 newly required dependencies to the native baseline. This gives 116 client JARs and 98 server JARs. The combined pack passed the server-side GameTest and client-side data initialization. The graphical client initialized resources with Iris and Sodium and exited cleanly. Original-pack behavior still needs the checks below.

| Original use | Candidate in the development pack | Result and remaining checks |
| --- | --- | --- |
| Botania GTO Edition, MythicBotany, Extrabotany Reburn | Botania Revived 2.0.2, Masterful Botany 1.0.3, Extra Botany Revived 1.0.4 | Alfheim and aerialite items and recipes registered together. Verify the GTO mana, altar, Gaia, and progression integrations. |
| Farmer's Delight | Farmer's Delight Neoforged 1.3.4 (3) | Cooking pot item and recipe registered. Verify cutting, cooking, and pack recipe integration. |
| Torchmaster | Magnum Torch 26.1.0 | Diamond torch item and recipe registered. Verify configured spawn ranges and account for other Torchmaster features. |
| Construction Wand | Construction Wands Revived 4.0.2 | `constructionwand:infinity_wand` and `constructionwand:core_angel` still resolve. The Infinity Wand recipe registered. Test placement, undo, and the GTO AE2 supply adapter. |
| Item Filters | FTB Filter System 26.1.2.3 | The smart filter registered with FTB Quests in the same runtime. Convert legacy filter definitions and test actual quest turn-ins. |
| NaN Health Fixer | NaNny 1.0.1 | Loaded with a narrowly scoped [NeoForge override](../pack/config/fml.toml) for the typo in its Minecraft dependency range. A GameTest verified that it cancels NaN damage and healing, clears absorption after invalid damage, and allows ordinary healing events. |
| Armor Points ++ | Overflowing Bars 26.1.0 | Client distribution initialized. Verify stacked health, armor, toughness, and absorption. |
| Advanced Backups | FTB Backups 3 26.1.2.3 | Loaded. Verify a scheduled backup and restore using a disposable world. |
| AdvancementNoMore | Advancement Disable 1.1.2 | Loaded. Test namespace policy with the converted progression. |
| Open Loader | Global Packs 26.1.0 | Loaded. Convert the upstream data and resource pack layout and test reload order. |
| MoreMoreLang | Bilingual Tooltips 1.0.1 | Client distribution initialized. Compare item, fluid, and Jade tooltip coverage. |
| Yeetus Experimentus | Hide Experimental Warning 1.3 | Client distribution initialized. Verify world creation and loading dialogs. |
| EMI recipe viewing | Just Enough Items 29.54.0.123 | Client distribution initialized. GTO recipe categories and transfer still need their own checks. |

## Accepted replacements in the default manifest

| Original mod | Accepted replacement | Verification and follow-up |
| --- | --- | --- |
| Ad Astra | Stellaris 2.0.11 | The antenna item and recipe registered. Sky Aesthetics 2.2.0 is staged on both sides because Stellaris requires it on the server. Verify launch, return, oxygen, and the extra Rocketed progression. |
| Xtones Reworked | Rechiseled 1.2.6 | The chisel item and recipe registered. Map the decorative variants and recipe references still used by the pack. |
| Ars Nouveau GTO Edition | Build A Spell 1.0.3 | The worn wand item and recipe registered. Inventory the original spell, Source, ritual, and automation features that need targeted integrations. |
| Spice of Life Classic | Spice of Life Onion 1.5.6 | The food book item and recipe registered. The accepted mod rewards food variety. |
| Deeper and Darker | World of Silence 1.5.0 | The architect crystal item and recipe registered. The four-plank crafting-table recipe still worked in this profile. Map Echo gear and dimension-dependent progression to the accepted content. |
| Oculus | Iris 1.11.4 and Sodium 0.9.2 | Both initialized on the client distribution. Verify shader packs and GTO renderer behavior in-game. |

## Better P2P source port

The Better P2P submodule targets Minecraft 26.1.2 with the pack's AE2 26.1.14-beta and Kotlin for Forge 6.5.0. Its GameTest verifies tunnel discovery, linking, renaming, linked-group type changes, unlinking, and Advanced Memory Card crafting and data. The packaged JAR passed the pack GameTest and client-side data initialization. In a fresh single-player world with the full pack, the card opened from the held item, selected the clicked AE2 tunnel, linked two tunnels over NeoForge networking, and retained the selection when resized. [Better P2P fork](https://github.com/ajtn123/BetterP2P/tree/26.1.2)

For local integration, initialize the submodule with `git submodule update --init mods/betterp2p`, then run `./gradlew build` from the submodule with JDK 25 (`gradlew.bat build` on Windows). After staging the pack, copy `mods/betterp2p/build/libs/betterp2p-1.5.3+mc26.1.2.jar` into the `mods/` directories of the development profiles you want to run.

## Remaining mods requiring source work

| Project | Required result |
| --- | --- |
| GTOCore and GTOLib | Port or implement the gameplay registrations, machine rules, recipes, quests, and integrations that form GTO progression. |
| GregTech Modern GTO | Bring up the materials, power tiers, machines, hatches, recipe processing, and multiblocks on 26.1.2. |
| DataSyncLib | Port state codecs, synchronization, and persistence used by machines and menus. |
| GTOUtils | Restore per-level indexes and queries used by the gameplay core. |
| GTORenders | Restore required halos, particles, effects, and related rendering hooks. |
| Applied Energistics 2 GTO Edition | Carry over the GTO blocking, pattern dispatch, parallel crafting, and storage behavior onto the upstream AE2 base. |
| Botania GTO Edition | Carry over GTO-specific mana, recipes, and progression onto the accepted Botania stack. |
| Farmer's Respite | Restore kettle brewing and tea and coffee progression on Farmer's Delight Neoforged. |
| Ars Meteorites | Restore meteorite summoning, resource cost, loot, and recipe behavior against the selected magic stack. |

Ad Astra: Rocketed's extra rocket tiers still need a Stellaris adapter. ExtendedAE, Render Blender, Botarium, Event Wrapper, and Duplicationless need a check of their remaining consumers before choosing separate ports. The accepted bases now own their gameplay integrations.

## Open integration issues

- The loaded When Dungeons Arise build reports missing tag references and skipped advancements.
- Factory Blocks reports two skipped Chipped workbench recipes. No 26.1.2 NeoForge Chipped artifact was verified for the trial.
- The logs report an Apothic Enchanting loot modifier parse error and an invalid Mixin refmap. Both are open despite the successful startup.
- Client resource loading reports missing models for Botania's optional Sophisticated Storage integration and invalid powered-device models from Shrink.
- The client entity-icon loader reports missing icon settings for several Stellaris and World of Silence mobs.
- Book and Quill with a lectern and the vanilla movement gamerule are candidates for Useful Clipboard and Too Fast. Note sharing and high-speed travel still need player tests.
- Full GTO progression, replacement behavior, and multiplayer compatibility remain later integration checks.

Run `scripts/stage-pack.ps1` and `dev.ps1 runGameTestServer runData` as described in the [setup guide](../README.md). Set `-Ppack_smoke_nanny=true` to exercise NaNny's event handlers, or `-Ppack_smoke_vanilla_crafting_table=true` to exercise the vanilla crafting-table recipe. The GameTest also accepts comma-separated `-Ppack_smoke_items` and `-Ppack_smoke_recipes` expectations for the staged pack.
