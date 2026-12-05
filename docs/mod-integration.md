# NeoForge 26.1.2 mod integration

The reference pack is GregTech Odyssey at `45d9454`. This pass used Minecraft 26.1.2, NeoForge 26.1.2.130, and Java 25. The target is fresh-world gameplay.

## Native baseline

Commit `2fc2671` pins 85 JARs from 78 original projects and 7 newly required dependencies. The content and library group loaded first. The full native group then passed the NeoForge server-side GameTest and client-side data initialization with 85 client JARs and 73 server JARs. Each pin has a publisher file ID and an exact 26.1.2 NeoForge tag. The AE2 add-ons use upstream AE2 and GuideME beta builds. GTO-specific AE2 behavior remains in the port backlog.

Optimization mods are excluded. Original client-only entries are staged on the client. The current development pack uses the GTOCEuM bootstrap core.

## Retained replacement trials

The development manifest adds 15 candidates and 2 newly required dependencies to the native baseline. This gives 102 client JARs and 87 server JARs. The selected files passed the server-side GameTest and client-side data initialization. A graphical launch before adding NaNny initialized graphics and resources and exited cleanly. Original-pack behavior still needs the checks below.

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

## Candidates held outside the default manifest

| Candidate | Trial result |
| --- | --- |
| Stellaris 2.0.11 | Loaded and registered the antenna recipe when Sky Aesthetics 2.2.0 was present on both sides. Modrinth marks Sky Aesthetics client-side, while Stellaris declares it required on the server. Ad Astra rocket tiers, oxygen, and progression still require an integration decision. |
| Rechiseled 1.2.6 | Loaded and registered the chisel recipe. Xtones' decorative catalog and progression still need a mapping. |
| Build A Spell 1.0.3 | Loaded and registered its worn wand. GTO's Ars Nouveau spell, Source, ritual, and automation content remains open. |
| Spice of Life Onion 1.5.6 | Loaded and registered its food book. Its variety rewards leave the original repeated-food penalty unresolved. |
| World of Silence 1.5.0 | Loaded with the content group. Its JAR supplies a log-based recipe under the vanilla crafting-table ID. The runtime check confirmed that the four-plank recipe still worked in the trial profile. Deeper and Darker's Echo gear and progression remain unresolved. |
| Iris as an Oculus substitute | Deferred with optimization mods. The proposed configuration requires Sodium. |

## Open integration issues

- The loaded When Dungeons Arise build reports missing tag references and skipped advancements.
- Factory Blocks reports two skipped Chipped workbench recipes. No 26.1.2 NeoForge Chipped artifact was verified for the trial.
- The logs report an Apothic Enchanting loot modifier parse error and an invalid Mixin refmap. Both are open despite the successful startup.
- Client resource loading reports missing models for Botania's optional Sophisticated Storage integration and invalid powered-device models from Shrink.
- Book and Quill with a lectern and the vanilla movement gamerule are candidates for Useful Clipboard and Too Fast. Note sharing and high-speed travel still need player tests.
- Full GTO progression, replacement behavior, and multiplayer compatibility remain later integration checks.

Run `scripts/stage-pack.ps1` and `dev.ps1 runGameTestServer runData` as described in the [setup guide](../README.md). Set `-Ppack_smoke_nanny=true` to exercise NaNny's event handlers, or `-Ppack_smoke_vanilla_crafting_table=true` to exercise the vanilla crafting-table recipe. The GameTest also accepts comma-separated `-Ppack_smoke_items` and `-Ppack_smoke_recipes` expectations for the staged pack.
