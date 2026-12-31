# Mod dependency forest

[Client](#client-forest) · [Client lookup](#client-lookup) · [Server](#server-forest) · [Server lookup](#server-lookup)

Read from a mod down to its required dependencies. `+` marks a bundled mod supplied by the parent JAR. `↗` means the branch was expanded earlier. Shared dependencies may appear under several parents.

Use **Required by** to check direct dependents before removal. **Optional integrations** lists installed mods that the row declares optional. Empty columns do not rule out recipe, quest or code dependencies. Minecraft, NeoForge and non-mod Java libraries are omitted.

Pack index `0109d83bf7a6`. Regenerate with `.\dev.ps1 audit-dependencies` after `.\dev.ps1 verify-pack` and `.\dev.ps1 verify-logins`.

## Client forest

125 staged JARs · 135 mod IDs including core · 80 required links · without a mod ID: `I18nUpdateMod-3.8.0-all.jar`

```text
advancementdisable
ae2_toggleable_view_cell
└── ae2
    └── guideme
ae2importexportcard
└── ae2 ↗
ae2netanalyser
├── ae2 ↗
└── glodium
ae2wtlib
├── ae2 ↗
└── + ae2wtlib_api
    └── ae2 ↗
aiimprovements
apotheosis
├── apothic_attributes
│   └── placebo
└── placebo
apothic_enchanting
├── apothic_attributes ↗
└── placebo
apothic_spawners
└── placebo
arsmeteorites
└── ars_nouveau
    ├── curios
    └── geckolib
athena
attributefix
└── prickle
badoptimizations
betterf3
└── cloth_config
betterp2p
├── ae2 ↗
└── kotlinforforge
bilingualtooltips
└── cloth_config
clienttweaks
├── balm
│   └── + kuma_api
└── + shogi_api
clumps
collective
controlling
└── searchables
corpse
cozyui_modern
└── modernui
craftingtweaks
└── balm ↗
cryonicconfig
defaultoptions
└── balm ↗
dynamic_fps
└── + dynamic_fps_common
easy_villagers
effortlessbuilding
elevatorid
endrem
entityculling
├── + transition
└── + trender
explorerscompass
extendedae
├── ae2 ↗
├── ae2wtlib_api ↗
├── glodium
└── guideme
extrabotany
├── botania
│   └── patchouli
├── curios
└── patchouli
factory_blocks
farmersdelight
fastbench
└── placebo
fastfurnace
└── placebo
fastsuite
└── placebo
ferritecore
findme
└── architectury
flickerfix
ftbbackups3
└── ftblibrary
ftbessentials
└── ftblibrary
ftbfiltersystem
└── ftblibrary
ftbquests
├── ftblibrary
└── ftbteams
    └── ftblibrary
ftbultimine
└── ftblibrary
ftbxmodcompat
└── ftblibrary
functionalstorage
└── titanium
globalpacks
gnetum
gtoceum_core
├── gregtech_chemistry
│   └── gtceu
│       └── + modularui
├── gregtech_mineralogy
│   └── gtceu ↗
└── gtceu ↗
immediatelyfast
inventoryessentials
└── balm ↗
invtweaks
iris
└── sodium
jade
jecharacters
jei
└── mezz_config
ldlib2
lithium
masterfulbotany
├── botania ↗
├── curios
├── libx
└── patchouli
merequester
└── ae2 ↗
modernfix
moreculling
└── + conditional_mixin
mousetweaks
nanny
naturescompass
no_telemetry
openpartiesandclaims
overflowingbars
└── puzzleslib
particlemuter
polylib
rechiseledae
├── ae2 ↗
├── rechiseled
│   ├── fusion
│   ├── supermartijn642configlib
│   └── supermartijn642corelib
└── supermartijn642corelib
resourcefullib
solcarrot
solonion
└── creativecore
soundcontrol
└── cloth_config
spark
stellaris_far_orbits
└── stellaris
    ├── architectury
    ├── exoconfig
    ├── potentials
    │   └── architectury
    └── sky_aesthetics
structure_layout_optimizer
└── resourcefulconfig
terralith
└── lithostitched
    └── + apollib
toastcontrol
└── placebo
toolbelt
world_of_silence
xaerominimap
└── + xaerolib
xaeroworldmap
└── xaerolib
```

## Client lookup

| Mod | ID | Required by | Optional integrations | Loaded from |
| --- | --- | --- | --- | --- |
| AdvancementDisable | `advancementdisable` | — | — | `advancementdisable-neoforge-1.1.2+26.1.2.jar` |
| AE2 Import Export Card | `ae2importexportcard` | — | `curios` | `ae2importexportcard-26.1.2-2.3.1.jar` |
| AE2 Toggleable View Cell | `ae2_toggleable_view_cell` | — | — | `AE2ToggleableViewCell-26.1-1.0.1.jar` |
| AE2NetworkAnalyzer | `ae2netanalyser` | — | — | `AE2NetworkAnalyzer-26.1-1.0.1-neoforge.jar` |
| AE2WTLib | `ae2wtlib` | — | `curios` | `ae2wtlib-26.1.4-beta.jar` |
| AE2WTLib API | `ae2wtlib_api` | `ae2wtlib`, `extendedae` | — | `ae2wtlib-26.1.4-beta.jar > de.mari_023.ae2wtlib_api-26.1.4-beta.jar` |
| AI-Improvements | `aiimprovements` | — | — | `AI-Improvements-26.1.1-0.5.4.jar` |
| Apollib | `apollib` | — | — | `lithostitched-1.8.1-neoforge-26.1.jar > apollib-1.2.0-neoforge-26.1.jar` |
| Apotheosis | `apotheosis` | — | `apothic_enchanting`, `apothic_spawners`, `patchouli` | `Apotheosis-26.1.2-9.2.0.jar` |
| Apothic Attributes | `apothic_attributes` | `apotheosis`, `apothic_enchanting` | — | `ApothicAttributes-26.1.2-3.1.0.jar` |
| Apothic Enchanting | `apothic_enchanting` | — | — | `ApothicEnchanting-26.1.2-2.1.0.jar` |
| Apothic Spawners | `apothic_spawners` | — | — | `ApothicSpawners-26.1.2-2.0.1.jar` |
| Applied Energistics 2 (GTOCEuM) | `ae2` | `ae2_toggleable_view_cell`, `ae2importexportcard`, `ae2netanalyser`, `ae2wtlib`, `ae2wtlib_api`, `betterp2p`, `extendedae`, `merequester`, `rechiseledae` | `jade`, `jei` | `appliedenergistics2-26.1.16-beta-gto.jar` |
| Architectury | `architectury` | `findme`, `potentials`, `stellaris` | — | `architectury-neoforge-20.2.21.jar` |
| Ars Meteorites | `arsmeteorites` | — | — | `arsmeteorites-26.1.2-1.2.0+mc26.1.2.jar` |
| Ars Nouveau GTO Edition | `ars_nouveau` | `arsmeteorites` | `ae2`, `patchouli` | `ars_nouveau-26.1.2-5.4.1+mc26.1.2-gto.jar` |
| Athena | `athena` | — | — | `athena-4.7.3.jar` |
| AttributeFix | `attributefix` | — | — | `AttributeFix-neoforge-MC26.1.2-26.1.2.3.jar` |
| BadOptimizations | `badoptimizations` | — | — | `BadOptimizations-3.0.2-26.1-4.jar` |
| Balm | `balm` | `clienttweaks`, `craftingtweaks`, `defaultoptions`, `inventoryessentials` | — | `balm-neoforge-26.1.2-26.1.2.16.jar` |
| Better P2P | `betterp2p` | — | — | `betterp2p-1.5.3+mc26.1.2.jar` |
| BetterF3 | `betterf3` | — | — | `BetterF3-18.0.2-NeoForge-26.1.jar` |
| Bilingual Tooltips | `bilingualtooltips` | — | — | `bilingualtooltips-26.1.2-1.0.1.jar` |
| Botania Revived | `botania` | `extrabotany`, `masterfulbotany` | `curios`, `jade`, `jei`, `sodium` | `Botania-Revived-26.1.2-3.0.10-NeoForge.jar` |
| Client Tweaks | `clienttweaks` | — | — | `clienttweaks-neoforge-26.1.2-26.1.2.9.jar` |
| Cloth Config v26.1 API | `cloth_config` | `betterf3`, `bilingualtooltips`, `soundcontrol` | — | `cloth-config-26.1.170.jar` |
| Clumps | `clumps` | — | — | `Clumps-neoforge-26.1.2-26.1.2.1.jar` |
| Collective | `collective` | — | — | `collective-26.1.2-9.8.jar` |
| conditional mixin | `conditional_mixin` | — | — | `moreculling-neoforge-26.1.2-1.7.4.jar > conditional-mixin-neoforge-0.6.3.jar` |
| Controlling | `controlling` | — | — | `Controlling-neoforge-26.1.2-26.1.2.7.jar` |
| Corpse | `corpse` | — | `jade` | `corpse-neoforge-1.1.22+26.1.2.jar` |
| CozyUI Modern | `cozyui_modern` | — | `xaerominimap` | `cozyui-modern-26.1.2-0.1.0.jar` |
| Crafting Tweaks | `craftingtweaks` | — | — | `craftingtweaks-neoforge-26.1.2-26.1.2.4.jar` |
| CreativeCore | `creativecore` | `solonion` | — | `CreativeCore_NEOFORGE_v2.14.16_mc26.1.2.jar` |
| Cryonic Config | `cryonicconfig` | — | — | `cryonicconfig-neoforge-1.0.0+mc26.1.2.jar` |
| Curios API | `curios` | `ars_nouveau`, `extrabotany`, `masterfulbotany` | — | `curios-neoforge-15.0.1+26.1.2.jar` |
| Default Options | `defaultoptions` | — | — | `defaultoptions-neoforge-26.1.2-26.1.2.2.jar` |
| Dynamic FPS | `dynamic_fps` | — | — | `dynamic-fps-3.11.7+minecraft-26.1.0-neoforge.jar` |
| Dynamic FPS Common | `dynamic_fps_common` | — | — | `dynamic-fps-3.11.7+minecraft-26.1.0-neoforge.jar > net.lostluma.dynamic-fps-3.11.7+minecraft-26.1.0-common.jar` |
| Easy Villagers | `easy_villagers` | — | `jade`, `jei` | `easy-villagers-neoforge-1.1.49+26.1.2.jar` |
| Effortless Building | `effortlessbuilding` | — | — | `effortlessbuilding-neoforge-26.1.2-4.3.jar` |
| ElevatorMod | `elevatorid` | — | — | `elevatorid-neoforge-26.1.2-1.16.4.jar` |
| End Remastered | `endrem` | — | — | `endrem-neoforge-26.1-6.2.0.jar` |
| EntityCulling | `entityculling` | — | — | `entityculling-neoforge-1.12.3-mc26.1.2.jar` |
| ExoConfig | `exoconfig` | `stellaris` | — | `ExoConfig-26.1.2-neoforge-0.3.6.jar` |
| Explorer's Compass | `explorerscompass` | — | — | `ExplorersCompass-26.1-3.3.0-neoforge.jar` |
| ExtendedAE | `extendedae` | — | `ae2wtlib`, `jei` | `ExtendedAE-26.1-1.1.3-neoforge.jar` |
| Extra Botany Revived | `extrabotany` | — | `jei` | `ExtraBotany-26.1.2-1.0.4-NeoForge.jar` |
| Factory Blocks | `factory_blocks` | — | — | `factory_blocks-neoforge-1.4.2+mc26.1.2.jar` |
| Farmer's Delight Neoforged | `farmersdelight` | — | — | `FarmersDelight-Neoforged-MC26.1.2-FD1.3.4-5.jar` |
| Fast Suite | `fastsuite` | — | — | `FastSuite-26.1.2-7.0.0.jar` |
| Fast Workbench | `fastbench` | — | — | `FastWorkbench-26.1.2-10.0.0.jar` |
| FastFurnace | `fastfurnace` | — | — | `FastFurnace-26.1.2-10.0.0.jar` |
| Ferrite Core | `ferritecore` | — | — | `ferritecore-9.0.0-neoforge.jar` |
| FindMe | `findme` | — | — | `findme-4.0.0-neoforge.jar` |
| FlickerFix | `flickerfix` | — | — | `flickerfix-26.1-7.0.0.jar` |
| FTB Backups 3 | `ftbbackups3` | — | — | `ftb-backups-3-26.1.2.4.jar` |
| FTB Essentials | `ftbessentials` | — | — | `ftb-essentials-neoforge-26.1.2.5.jar` |
| FTB Filter System | `ftbfiltersystem` | — | `jei` | `ftb-filter-system-neoforge-26.1.2.3.jar` |
| FTB Library | `ftblibrary` | `ftbbackups3`, `ftbessentials`, `ftbfiltersystem`, `ftbquests`, `ftbteams`, `ftbultimine`, `ftbxmodcompat` | `ftbxmodcompat` | `ftb-library-neoforge-26.1.2.13.jar` |
| FTB Quests | `ftbquests` | — | `ftbxmodcompat` | `ftb-quests-neoforge-26.1.2.10.jar` |
| FTB Teams | `ftbteams` | `ftbquests` | — | `ftb-teams-neoforge-26.1.2.5.jar` |
| FTB Ultimine | `ftbultimine` | — | — | `ftb-ultimine-neoforge-26.1.2.8.jar` |
| FTB XMod Compat | `ftbxmodcompat` | — | `ftbquests`, `jei` | `ftb-xmod-compat-neoforge-26.1.2.6.jar` |
| Functional Storage | `functionalstorage` | — | — | `functionalstorage-26.1.2-1.6.6.jar` |
| Fusion | `fusion` | `rechiseled` | — | `fusion-1.3.18-neoforge-mc26.1.jar` |
| GeckoLib 5 | `geckolib` | `ars_nouveau` | — | `geckolib-neoforge-26.1.2-5.5.3.jar` |
| Global Packs | `globalpacks` | — | — | `globalpacks-neoforge-26.1-26.1.0.jar` |
| Glodium | `glodium` | `ae2netanalyser`, `extendedae` | — | `Glodium-26.1-1.2-neoforge.jar` |
| Gnetum | `gnetum` | — | — | `Gnetum-4.7.0+26.1.2-neoforge.jar` |
| GregTech | `gtceu` | `gregtech_chemistry`, `gregtech_mineralogy`, `gtoceum_core` | `jade`, `jei` | `gtceu-26.1.2-8.0.0.jar` |
| GregTech Chemistry | `gregtech_chemistry` | `gtoceum_core` | — | `gregtech-chemistry-0.1.0-dev.jar` |
| GregTech Mineralogy | `gregtech_mineralogy` | `gtoceum_core` | `stellaris_far_orbits` | `gregtech-mineralogy-0.2.0-dev.jar` |
| GTOCEuM Core | `gtoceum_core` | — | `ae2`, `ae2wtlib` | `core` |
| GuideME | `guideme` | `ae2`, `extendedae` | — | `guideme-26.1.17-beta.jar` |
| ImmediatelyFast | `immediatelyfast` | — | — | `ImmediatelyFast-NeoForge-1.15.4+26.1.jar` |
| Inventory Essentials | `inventoryessentials` | — | — | `inventoryessentials-neoforge-26.1.2-26.1.2.8.jar` |
| Inventory Tweaks Refoxed | `invtweaks` | — | — | `invtweaks-26.1.2-1.4.0.jar` |
| Iris | `iris` | — | — | `iris-neoforge-1.11.4+mc26.1.2.jar` |
| Jade | `jade` | — | — | `Jade-mc26.1-NeoForge-26.1.12.jar` |
| Just Enough Characters | `jecharacters` | — | — | `jecharacters-26.1.2-neoforge-5.1.0.jar` |
| Just Enough Items | `jei` | — | — | `jei-26.1.2-neoforge-29.54.0.123.jar` |
| Kotlin For Forge | `kotlinforforge` | `betterp2p` | — | `kotlinforforge-6.6.0-all.jar > thedarkcolour.kffmod-neoforge-6.6.0.jar` |
| KumaAPI | `kuma_api` | — | — | `balm-neoforge-26.1.2-26.1.2.16.jar > kuma-api-neoforge-26.1.2.4.jar` |
| LibX | `libx` | `masterfulbotany` | — | `LibX-26.1.2-7.0.8.jar` |
| Lithium | `lithium` | — | — | `lithium-neoforge-0.24.7+mc26.1.2.jar` |
| Lithostitched | `lithostitched` | `terralith` | — | `lithostitched-1.8.1-neoforge-26.1.jar` |
| LowDragLib2 | `ldlib2` | — | `jei` | `ldlib2-neoforge-26.1-26.1.2.52.jar` |
| Masterful Botany | `masterfulbotany` | — | `jei` | `MasterfulBotany-26.1.2-1.0.3-NeoForge.jar` |
| ME Requester | `merequester` | — | `ae2wtlib` | `merequester-neoforge-26.1.2-1.5.2.jar` |
| MezzConfig | `mezz_config` | `jei` | — | `mezz_config-26.1.2-neoforge-0.7.6-standalone.jar > mezz_config-26.1.2-neoforge-0.7.6.jar` |
| Modern UI | `modernui` | `cozyui_modern` | — | `ModernUI-NeoForge-26.1.2-3.13.0.5-universal.jar` |
| ModernFix | `modernfix` | — | `jei` | `modernfix-neoforge-5.29.1+mc26.1.2.jar` |
| ModularUI | `modularui` | — | `curios`, `jei` | `gtceu-26.1.2-8.0.0.jar > modularui-mc26.1.2-3.3.1.jar` |
| More Culling | `moreculling` | — | — | `moreculling-neoforge-26.1.2-1.7.4.jar` |
| Mouse Tweaks | `mousetweaks` | — | — | `MouseTweaks-neoforge-mc26.1-2.31.jar` |
| NaNny | `nanny` | — | — | `nanny-1.0.1.jar` |
| Nature's Compass | `naturescompass` | — | — | `NaturesCompass-26.1-3.3.0-neoforge.jar` |
| No Telemetry | `no_telemetry` | — | — | `no-telemetry-1.10.0.jar` |
| Open Parties and Claims | `openpartiesandclaims` | — | — | `open-parties-and-claims-neoforge-26.1.2-0.34.1.jar` |
| Overflowing Bars | `overflowingbars` | — | — | `OverflowingBars-v26.1.0-mc26.1.x-NeoForge.jar` |
| Particle Muter | `particlemuter` | — | — | `particlemuter-mc26.1.2-1.0.1.jar` |
| Patchouli | `patchouli` | `botania`, `extrabotany`, `masterfulbotany` | — | `patchouli-neoforge-26.1-94.jar` |
| Placebo | `placebo` | `apotheosis`, `apothic_attributes`, `apothic_enchanting`, `apothic_spawners`, `fastbench`, `fastfurnace`, `fastsuite`, `toastcontrol` | — | `Placebo-26.1.2-10.0.3.jar` |
| Polylib | `polylib` | — | — | `polylib-neoforge-26.1.2-2.0.11.jar` |
| Potentials | `potentials` | `stellaris` | — | `potentials-neoforge-26.1.2-0.12.0.jar` |
| PrickleMC | `prickle` | `attributefix` | — | `PrickleMC-neoforge-MC26.1.2-26.1.2.6.jar` |
| Puzzles Lib | `puzzleslib` | `overflowingbars` | — | `puzzleslib-v26.1.16-mc26.1.x+neoforge.jar` |
| Rechiseled | `rechiseled` | `rechiseledae` | `curios` | `rechiseled-1.3.0-neoforge-mc26.1.jar` |
| Rechiseled: Applied Energistics 2 | `rechiseledae` | — | — | `rechiseledae-1.0.1-neoforge-mc26.1.jar` |
| Resourceful Lib | `resourcefullib` | — | — | `ResourcefulLib-4.0.2.jar` |
| Resourcefulconfig | `resourcefulconfig` | `structure_layout_optimizer` | — | `ResourcefulConfig-4.0.1.jar` |
| Searchables | `searchables` | `controlling` | — | `Searchables-neoforge-26.1.2-1.0.2.jar` |
| Shogi API | `shogi_api` | — | — | `clienttweaks-neoforge-26.1.2-26.1.2.9.jar > shogi-api-26.1.2.2-SNAPSHOT.jar` |
| Sky Aesthetics | `sky_aesthetics` | `stellaris` | — | `sky_aesthetics-neoforge-2.2.0.jar` |
| Sodium | `sodium` | `iris` | — | `sodium-neoforge-0.9.2+mc26.1.2.jar > net.caffeinemc.sodium-neoforge-0.9.2+mc26.1.2-mod.jar` |
| SoundControl | `soundcontrol` | — | — | `soundcontrol-1.2-26.1-neoforge.jar` |
| spark | `spark` | — | — | `spark-1.10.199-neoforge.jar` |
| Spice of Life Onion | `solonion` | — | — | `Spice of Life Onion_NEOFORGE_v1.5.6_mc26.1.2.jar` |
| Spice of Life: Carrot Edition | `solcarrot` | — | — | `solcarrot-26.1-1.19.0.jar` |
| Stellaris | `stellaris` | `stellaris_far_orbits` | `jade`, `jei` | `stellaris-26.1.2-neoforge-2.0.12.jar` |
| Stellaris: Far Orbits | `stellaris_far_orbits` | — | — | `stellaris-far-orbits-0.2.0-dev.jar` |
| Structure Layout Optimizer | `structure_layout_optimizer` | — | — | `structure_layout_optimizer-1.1.7+26.1-neoforge.jar` |
| SuperMartijn642's Config Library | `supermartijn642configlib` | `rechiseled` | — | `supermartijn642configlib-1.1.8-neoforge-mc26.1.jar` |
| SuperMartijn642's Core Lib | `supermartijn642corelib` | `rechiseled`, `rechiseledae` | — | `supermartijn642corelib-1.1.29-neoforge-mc26.1.jar` |
| Terralith | `terralith` | — | — | `Terralith_26.1_v2.6.2_Neoforge.jar` |
| Titanium | `titanium` | `functionalstorage` | — | `titanium-26.1.2-4.0.19.jar` |
| Toast Control | `toastcontrol` | — | — | `ToastControl-26.1.2-10.0.0.jar` |
| Tool Belt | `toolbelt` | — | — | `ToolBelt-26.1.2-2.9.5.jar` |
| TRansition | `transition` | — | — | `entityculling-neoforge-1.12.3-mc26.1.2.jar > TRansition-1.0.29-26.1.2-neoforge-SNAPSHOT.jar` |
| TRender | `trender` | — | — | `entityculling-neoforge-1.12.3-mc26.1.2.jar > TRender-1.0.18-26.1.2-neoforge-SNAPSHOT.jar` |
| World Of Silence | `world_of_silence` | — | — | `world_of_silence-1.8.0-neoforge-26.1.2.jar` |
| Xaero's Minimap | `xaerominimap` | — | `openpartiesandclaims`, `xaeroworldmap` | `xaerominimap-neoforge-26.1.2-26.6.2.jar` |
| Xaero's World Map | `xaeroworldmap` | — | `openpartiesandclaims`, `xaerominimap` | `xaeroworldmap-neoforge-26.1.2-1.47.2.jar` |
| XaeroLib | `xaerolib` | `xaeroworldmap` | — | `xaerominimap-neoforge-26.1.2-26.6.2.jar > xaerolib-neoforge-26.1.2-1.8.5.jar` |

## Server forest

98 staged JARs · 104 mod IDs including core · 69 required links

```text
advancementdisable
ae2_toggleable_view_cell
└── ae2
    └── guideme
ae2importexportcard
└── ae2 ↗
ae2netanalyser
├── ae2 ↗
└── glodium
ae2wtlib
├── ae2 ↗
└── + ae2wtlib_api
    └── ae2 ↗
aiimprovements
apotheosis
├── apothic_attributes
│   └── placebo
└── placebo
apothic_enchanting
├── apothic_attributes ↗
└── placebo
apothic_spawners
└── placebo
arsmeteorites
└── ars_nouveau
    ├── curios
    └── geckolib
attributefix
└── prickle
betterp2p
├── ae2 ↗
└── kotlinforforge
cloth_config
clumps
collective
corpse
craftingtweaks
└── balm
    └── + kuma_api
cryonicconfig
easy_villagers
effortlessbuilding
elevatorid
endrem
explorerscompass
extendedae
├── ae2 ↗
├── ae2wtlib_api ↗
├── glodium
└── guideme
extrabotany
├── botania
│   └── patchouli
├── curios
└── patchouli
factory_blocks
farmersdelight
fastbench
└── placebo
fastfurnace
└── placebo
fastsuite
└── placebo
ferritecore
findme
└── architectury
ftbbackups3
└── ftblibrary
ftbessentials
└── ftblibrary
ftbfiltersystem
└── ftblibrary
ftbquests
├── ftblibrary
└── ftbteams
    └── ftblibrary
ftbultimine
└── ftblibrary
ftbxmodcompat
└── ftblibrary
functionalstorage
└── titanium
globalpacks
gtoceum_core
├── gregtech_chemistry
│   └── gtceu
│       └── + modularui
├── gregtech_mineralogy
│   └── gtceu ↗
└── gtceu ↗
inventoryessentials
└── balm ↗
invtweaks
jade
jei
└── mezz_config
ldlib2
lithium
masterfulbotany
├── botania ↗
├── curios
├── libx
└── patchouli
merequester
└── ae2 ↗
modernfix
nanny
naturescompass
openpartiesandclaims
polylib
puzzleslib
rechiseledae
├── ae2 ↗
├── rechiseled
│   ├── supermartijn642configlib
│   └── supermartijn642corelib
└── supermartijn642corelib
resourcefullib
solcarrot
solonion
└── creativecore
spark
stellaris_far_orbits
└── stellaris
    ├── architectury
    ├── exoconfig
    ├── potentials
    │   └── architectury
    └── sky_aesthetics
structure_layout_optimizer
└── resourcefulconfig
terralith
└── lithostitched
    └── + apollib
toolbelt
world_of_silence
xaerominimap
xaeroworldmap
└── + xaerolib
```

## Server lookup

| Mod | ID | Required by | Optional integrations | Loaded from |
| --- | --- | --- | --- | --- |
| AdvancementDisable | `advancementdisable` | — | — | `advancementdisable-neoforge-1.1.2+26.1.2.jar` |
| AE2 Import Export Card | `ae2importexportcard` | — | `curios` | `ae2importexportcard-26.1.2-2.3.1.jar` |
| AE2 Toggleable View Cell | `ae2_toggleable_view_cell` | — | — | `AE2ToggleableViewCell-26.1-1.0.1.jar` |
| AE2NetworkAnalyzer | `ae2netanalyser` | — | — | `AE2NetworkAnalyzer-26.1-1.0.1-neoforge.jar` |
| AE2WTLib | `ae2wtlib` | — | `curios` | `ae2wtlib-26.1.4-beta.jar` |
| AE2WTLib API | `ae2wtlib_api` | `ae2wtlib`, `extendedae` | — | `ae2wtlib-26.1.4-beta.jar > de.mari_023.ae2wtlib_api-26.1.4-beta.jar` |
| AI-Improvements | `aiimprovements` | — | — | `AI-Improvements-26.1.1-0.5.4.jar` |
| Apollib | `apollib` | — | — | `lithostitched-1.8.1-neoforge-26.1.jar > apollib-1.2.0-neoforge-26.1.jar` |
| Apotheosis | `apotheosis` | — | `apothic_enchanting`, `apothic_spawners`, `patchouli` | `Apotheosis-26.1.2-9.2.0.jar` |
| Apothic Attributes | `apothic_attributes` | `apotheosis`, `apothic_enchanting` | — | `ApothicAttributes-26.1.2-3.1.0.jar` |
| Apothic Enchanting | `apothic_enchanting` | — | — | `ApothicEnchanting-26.1.2-2.1.0.jar` |
| Apothic Spawners | `apothic_spawners` | — | — | `ApothicSpawners-26.1.2-2.0.1.jar` |
| Applied Energistics 2 (GTOCEuM) | `ae2` | `ae2_toggleable_view_cell`, `ae2importexportcard`, `ae2netanalyser`, `ae2wtlib`, `ae2wtlib_api`, `betterp2p`, `extendedae`, `merequester`, `rechiseledae` | `jade`, `jei` | `appliedenergistics2-26.1.16-beta-gto.jar` |
| Architectury | `architectury` | `findme`, `potentials`, `stellaris` | — | `architectury-neoforge-20.2.21.jar` |
| Ars Meteorites | `arsmeteorites` | — | — | `arsmeteorites-26.1.2-1.2.0+mc26.1.2.jar` |
| Ars Nouveau GTO Edition | `ars_nouveau` | `arsmeteorites` | `ae2`, `patchouli` | `ars_nouveau-26.1.2-5.4.1+mc26.1.2-gto.jar` |
| AttributeFix | `attributefix` | — | — | `AttributeFix-neoforge-MC26.1.2-26.1.2.3.jar` |
| Balm | `balm` | `craftingtweaks`, `inventoryessentials` | — | `balm-neoforge-26.1.2-26.1.2.16.jar` |
| Better P2P | `betterp2p` | — | — | `betterp2p-1.5.3+mc26.1.2.jar` |
| Botania Revived | `botania` | `extrabotany`, `masterfulbotany` | `curios`, `jade` | `Botania-Revived-26.1.2-3.0.10-NeoForge.jar` |
| Cloth Config v26.1 API | `cloth_config` | — | — | `cloth-config-26.1.170.jar` |
| Clumps | `clumps` | — | — | `Clumps-neoforge-26.1.2-26.1.2.1.jar` |
| Collective | `collective` | — | — | `collective-26.1.2-9.8.jar` |
| Corpse | `corpse` | — | `jade` | `corpse-neoforge-1.1.22+26.1.2.jar` |
| Crafting Tweaks | `craftingtweaks` | — | — | `craftingtweaks-neoforge-26.1.2-26.1.2.4.jar` |
| CreativeCore | `creativecore` | `solonion` | — | `CreativeCore_NEOFORGE_v2.14.16_mc26.1.2.jar` |
| Cryonic Config | `cryonicconfig` | — | — | `cryonicconfig-neoforge-1.0.0+mc26.1.2.jar` |
| Curios API | `curios` | `ars_nouveau`, `extrabotany`, `masterfulbotany` | — | `curios-neoforge-15.0.1+26.1.2.jar` |
| Easy Villagers | `easy_villagers` | — | `jade`, `jei` | `easy-villagers-neoforge-1.1.49+26.1.2.jar` |
| Effortless Building | `effortlessbuilding` | — | — | `effortlessbuilding-neoforge-26.1.2-4.3.jar` |
| ElevatorMod | `elevatorid` | — | — | `elevatorid-neoforge-26.1.2-1.16.4.jar` |
| End Remastered | `endrem` | — | — | `endrem-neoforge-26.1-6.2.0.jar` |
| ExoConfig | `exoconfig` | `stellaris` | — | `ExoConfig-26.1.2-neoforge-0.3.6.jar` |
| Explorer's Compass | `explorerscompass` | — | — | `ExplorersCompass-26.1-3.3.0-neoforge.jar` |
| ExtendedAE | `extendedae` | — | `ae2wtlib`, `jei` | `ExtendedAE-26.1-1.1.3-neoforge.jar` |
| Extra Botany Revived | `extrabotany` | — | `jei` | `ExtraBotany-26.1.2-1.0.4-NeoForge.jar` |
| Factory Blocks | `factory_blocks` | — | — | `factory_blocks-neoforge-1.4.2+mc26.1.2.jar` |
| Farmer's Delight Neoforged | `farmersdelight` | — | — | `FarmersDelight-Neoforged-MC26.1.2-FD1.3.4-5.jar` |
| Fast Suite | `fastsuite` | — | — | `FastSuite-26.1.2-7.0.0.jar` |
| Fast Workbench | `fastbench` | — | — | `FastWorkbench-26.1.2-10.0.0.jar` |
| FastFurnace | `fastfurnace` | — | — | `FastFurnace-26.1.2-10.0.0.jar` |
| Ferrite Core | `ferritecore` | — | — | `ferritecore-9.0.0-neoforge.jar` |
| FindMe | `findme` | — | — | `findme-4.0.0-neoforge.jar` |
| FTB Backups 3 | `ftbbackups3` | — | — | `ftb-backups-3-26.1.2.4.jar` |
| FTB Essentials | `ftbessentials` | — | — | `ftb-essentials-neoforge-26.1.2.5.jar` |
| FTB Filter System | `ftbfiltersystem` | — | `jei` | `ftb-filter-system-neoforge-26.1.2.3.jar` |
| FTB Library | `ftblibrary` | `ftbbackups3`, `ftbessentials`, `ftbfiltersystem`, `ftbquests`, `ftbteams`, `ftbultimine`, `ftbxmodcompat` | `ftbxmodcompat` | `ftb-library-neoforge-26.1.2.13.jar` |
| FTB Quests | `ftbquests` | — | `ftbxmodcompat` | `ftb-quests-neoforge-26.1.2.10.jar` |
| FTB Teams | `ftbteams` | `ftbquests` | — | `ftb-teams-neoforge-26.1.2.5.jar` |
| FTB Ultimine | `ftbultimine` | — | — | `ftb-ultimine-neoforge-26.1.2.8.jar` |
| FTB XMod Compat | `ftbxmodcompat` | — | `ftbquests`, `jei` | `ftb-xmod-compat-neoforge-26.1.2.6.jar` |
| Functional Storage | `functionalstorage` | — | — | `functionalstorage-26.1.2-1.6.6.jar` |
| GeckoLib 5 | `geckolib` | `ars_nouveau` | — | `geckolib-neoforge-26.1.2-5.5.3.jar` |
| Global Packs | `globalpacks` | — | — | `globalpacks-neoforge-26.1-26.1.0.jar` |
| Glodium | `glodium` | `ae2netanalyser`, `extendedae` | — | `Glodium-26.1-1.2-neoforge.jar` |
| GregTech | `gtceu` | `gregtech_chemistry`, `gregtech_mineralogy`, `gtoceum_core` | `jade`, `jei` | `gtceu-26.1.2-8.0.0.jar` |
| GregTech Chemistry | `gregtech_chemistry` | `gtoceum_core` | — | `gregtech-chemistry-0.1.0-dev.jar` |
| GregTech Mineralogy | `gregtech_mineralogy` | `gtoceum_core` | `stellaris_far_orbits` | `gregtech-mineralogy-0.2.0-dev.jar` |
| GTOCEuM Core | `gtoceum_core` | — | `ae2`, `ae2wtlib` | `core` |
| GuideME | `guideme` | `ae2`, `extendedae` | — | `guideme-26.1.17-beta.jar` |
| Inventory Essentials | `inventoryessentials` | — | — | `inventoryessentials-neoforge-26.1.2-26.1.2.8.jar` |
| Inventory Tweaks Refoxed | `invtweaks` | — | — | `invtweaks-26.1.2-1.4.0.jar` |
| Jade | `jade` | — | — | `Jade-mc26.1-NeoForge-26.1.12.jar` |
| Just Enough Items | `jei` | — | — | `jei-26.1.2-neoforge-29.54.0.123.jar` |
| Kotlin For Forge | `kotlinforforge` | `betterp2p` | — | `kotlinforforge-6.6.0-all.jar > thedarkcolour.kffmod-neoforge-6.6.0.jar` |
| KumaAPI | `kuma_api` | — | — | `balm-neoforge-26.1.2-26.1.2.16.jar > kuma-api-neoforge-26.1.2.4.jar` |
| LibX | `libx` | `masterfulbotany` | — | `LibX-26.1.2-7.0.8.jar` |
| Lithium | `lithium` | — | — | `lithium-neoforge-0.24.7+mc26.1.2.jar` |
| Lithostitched | `lithostitched` | `terralith` | — | `lithostitched-1.8.1-neoforge-26.1.jar` |
| LowDragLib2 | `ldlib2` | — | — | `ldlib2-neoforge-26.1-26.1.2.52.jar` |
| Masterful Botany | `masterfulbotany` | — | — | `MasterfulBotany-26.1.2-1.0.3-NeoForge.jar` |
| ME Requester | `merequester` | — | `ae2wtlib` | `merequester-neoforge-26.1.2-1.5.2.jar` |
| MezzConfig | `mezz_config` | `jei` | — | `mezz_config-26.1.2-neoforge-0.7.6-standalone.jar > mezz_config-26.1.2-neoforge-0.7.6.jar` |
| ModernFix | `modernfix` | — | — | `modernfix-neoforge-5.29.1+mc26.1.2.jar` |
| ModularUI | `modularui` | — | `curios`, `jei` | `gtceu-26.1.2-8.0.0.jar > modularui-mc26.1.2-3.3.1.jar` |
| NaNny | `nanny` | — | — | `nanny-1.0.1.jar` |
| Nature's Compass | `naturescompass` | — | — | `NaturesCompass-26.1-3.3.0-neoforge.jar` |
| Open Parties and Claims | `openpartiesandclaims` | — | — | `open-parties-and-claims-neoforge-26.1.2-0.34.1.jar` |
| Patchouli | `patchouli` | `botania`, `extrabotany`, `masterfulbotany` | — | `patchouli-neoforge-26.1-94.jar` |
| Placebo | `placebo` | `apotheosis`, `apothic_attributes`, `apothic_enchanting`, `apothic_spawners`, `fastbench`, `fastfurnace`, `fastsuite` | — | `Placebo-26.1.2-10.0.3.jar` |
| Polylib | `polylib` | — | — | `polylib-neoforge-26.1.2-2.0.11.jar` |
| Potentials | `potentials` | `stellaris` | — | `potentials-neoforge-26.1.2-0.12.0.jar` |
| PrickleMC | `prickle` | `attributefix` | — | `PrickleMC-neoforge-MC26.1.2-26.1.2.6.jar` |
| Puzzles Lib | `puzzleslib` | — | — | `puzzleslib-v26.1.16-mc26.1.x+neoforge.jar` |
| Rechiseled | `rechiseled` | `rechiseledae` | `curios` | `rechiseled-1.3.0-neoforge-mc26.1.jar` |
| Rechiseled: Applied Energistics 2 | `rechiseledae` | — | — | `rechiseledae-1.0.1-neoforge-mc26.1.jar` |
| Resourceful Lib | `resourcefullib` | — | — | `ResourcefulLib-4.0.2.jar` |
| Resourcefulconfig | `resourcefulconfig` | `structure_layout_optimizer` | — | `ResourcefulConfig-4.0.1.jar` |
| Sky Aesthetics | `sky_aesthetics` | `stellaris` | — | `sky_aesthetics-neoforge-2.2.0.jar` |
| spark | `spark` | — | — | `spark-1.10.199-neoforge.jar` |
| Spice of Life Onion | `solonion` | — | — | `Spice of Life Onion_NEOFORGE_v1.5.6_mc26.1.2.jar` |
| Spice of Life: Carrot Edition | `solcarrot` | — | — | `solcarrot-26.1-1.19.0.jar` |
| Stellaris | `stellaris` | `stellaris_far_orbits` | `jade`, `jei` | `stellaris-26.1.2-neoforge-2.0.12.jar` |
| Stellaris: Far Orbits | `stellaris_far_orbits` | — | — | `stellaris-far-orbits-0.2.0-dev.jar` |
| Structure Layout Optimizer | `structure_layout_optimizer` | — | — | `structure_layout_optimizer-1.1.7+26.1-neoforge.jar` |
| SuperMartijn642's Config Library | `supermartijn642configlib` | `rechiseled` | — | `supermartijn642configlib-1.1.8-neoforge-mc26.1.jar` |
| SuperMartijn642's Core Lib | `supermartijn642corelib` | `rechiseled`, `rechiseledae` | — | `supermartijn642corelib-1.1.29-neoforge-mc26.1.jar` |
| Terralith | `terralith` | — | — | `Terralith_26.1_v2.6.2_Neoforge.jar` |
| Titanium | `titanium` | `functionalstorage` | — | `titanium-26.1.2-4.0.19.jar` |
| Tool Belt | `toolbelt` | — | — | `ToolBelt-26.1.2-2.9.5.jar` |
| World Of Silence | `world_of_silence` | — | — | `world_of_silence-1.8.0-neoforge-26.1.2.jar` |
| Xaero's Minimap | `xaerominimap` | — | `openpartiesandclaims`, `xaeroworldmap` | `xaerominimap-neoforge-26.1.2-26.6.2.jar` |
| Xaero's World Map | `xaeroworldmap` | — | `openpartiesandclaims`, `xaerominimap` | `xaeroworldmap-neoforge-26.1.2-1.47.2.jar` |
| XaeroLib | `xaerolib` | `xaeroworldmap` | — | `xaeroworldmap-neoforge-26.1.2-1.47.2.jar > xaerolib-neoforge-26.1.2-1.8.5.jar` |
