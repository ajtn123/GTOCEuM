# Pack configuration

These tables cover [the shipped settings](../../pack/config) for Minecraft 26.1.2. **Default** is the installed mod’s value on a fresh profile. **Value** is what the pack supplies. Lists are shown in order. Where a section links several files, the links identify which settings belong to each file.

## Applied Energistics 2

[Common settings](../../pack/config/ae2-common.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `general.unsupportedDeveloperTools` | `false` in releases, `true` in development | `false` | Keep development tools off during pack testing too. |
| `general.matterCannonBlockDamage` | `true` | `false` | Prevent block damage from the Matter Cannon. |
| `general.tinyTntBlockDamage` | `true` | `false` | Prevent Tiny TNT from breaking blocks. |
| `general.channels` | `DEFAULT` | `INFINITE` | Remove cable channel limits. Devices still need a connected, powered grid and AE2 still accounts for channel power. |
| `powerRatios.forgeEnergy` | `0.5` | `1.0` | Accept one AE per FE to match GregTech’s export ratio. |

[Client settings](../../pack/config/ae2-client.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `client.powerUnit` | `AE` | `EU` | Show stored energy and consumption in EU and EU/t alongside GT machines. Players can also select AE or FE. |
| `terminals.terminalStyle` | `SMALL` | `FULL` | Use the available screen height for more terminal rows. |
| `search.syncWithExternalSearch` | `true` | `false` | Keep the terminal search independent of JEI. |

## GregTech

[Startup settings](../../pack/config/gtceu.toml) load before tier and material registration. Keep this file identical on client and server and restart both after editing.

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `recipes.hardAdvancedIronRecipes` | `true` | `false` | Keep the simpler recipes for iron doors, iron trapdoors, anvils and minecarts. |
| `recipes.enchantedTools` | `false` | `true` | Give eligible GT tools their predefined enchantments. |
| `compat.energy.feToEuRatio` | `4` | `1` | Set the reverse converter rate to one FE per EU. |
| `compat.energy.euToFeRatio` | `4` | `1` | Export one FE per EU. Native FE compatibility and the ME Grid Power Supply use this rate. |
| `machines.requireGTToolsForBlocks` | `true` | `false` | Allow ordinary mining tools on eligible GT blocks and machines. |
| `machines.dualChamberPressurizationMode` | `1` | `2` | Require at least two energy hatches and matching voltage on all of them for a one-tier boost. Two HV hatches plus an MV hatch stay at HV. The [first OpV cable](../core/materials.md#parts-of-uev-to-max-machines) needs this boost. |
| `machines.orderedAssemblyLineFluids` | `true` | `false` | Allow fluids in any order and permit multi-fluid input hatches. Item order still matters. |

[Server settings](../../pack/config/gtceu-server.toml) synchronize when players join.

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `machines.shouldWeatherOrTerrainExplosion` | `true` | `false` | Prevent rain and nearby fluids from triggering machine explosions. Overvoltage and machine-specific failures still apply. |

### Energy conversion

The pack uses **1 EU = 1 FE = 1 AE**. Each ME Grid Power Supply delivers up to 1,024 AE/t. At full load its average draw in EU/t is `1024 / (euToFeRatio × forgeEnergy)`. At 4 FE per EU and 0.5 AE per FE, for example, it draws 512 EU/t. The EU display uses the same conversion. Converted energy stays buffered in AE and the supply works in one direction.

### Inherited settings

ME hatches and buses use the default `compat.ae2.meHatchEnergyUsage` of 4 AE/t. The pack ships no GregTech client file. To change the 250 ms panel animation duration locally, set `animationTime` under `[client.ui]` in `config/gtceu-client.toml` to a value from 1 to 500 ms.

## ExtendedAE

[Common settings](../../pack/config/extendedae-common.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `device.assembler_matrix_max_size` | `6` | `15` | The setting measures the distance between opposite corners on each axis. A span of 15 permits a 16 × 16 × 16 matrix including casing, which fits in one chunk when aligned. |

## ME Requester

[Common settings](../../pack/config/merequester-common.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `requester.requests` | `5` | `9` | Maintain nine independent stock targets per requester. |
| `requester.idle_energy` | `5.0` | `9.0` | Budget 9 AE/t per requester even when no crafting is running. |

## Ars Meteorites

[Ritual settings](../../pack/config/arsmeteorites-ritual.toml) under `["Meteorite Ritual Settings"]`

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `baseRadius` | `4` | `4` | Minimum radius of Very Small meteorites. |
| `maxRadius` | `32` | `32` | A full ZPM array can choose Colossal, up to 137,065 positions. |
| `enableRecipe` | `true` | `false` | Disable built-in recipes and integrations. Data packs supply the [49 active palettes](../forks/ars-meteorites.md#palette-sources). |

The brazier fills air by default. The weakest of four field generators sets the [size and throughput](../forks/ars-meteorites.md#size-and-throughput). Each server shares a budget of 128 position visits per tick across all casts. Space recipes require a matching survey record on an adjacent Arcane Pedestal.

## Spice of Life Carrot Edition

[Server settings](../../pack/config/solcarrot-server.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `milestones.milestones` | `[5, 10, 15, 20, 25]` | `[10, 20, 30, 40, 50, 60, 70, 80, 90, 100]` | Reward every ten distinct foods through 100. At the default two hearts per milestone, this grants up to 20 extra hearts. |

## Open Parties and Claims

[Server settings](../../pack/config/openpartiesandclaims-server.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `serverConfig.permissionSystem` | `prometheus` | `permission_api` | Use NeoForge’s permission API. |
| `serverConfig.primaryPartySystem` | `argonauts_guilds` | `ftb_teams` | Use FTB Teams membership for shared access. |
| `serverConfig.playerConfigurablePlayerConfigOptions` | 88 options | `[]` | Leave claim protection and other player settings under server control. |
| `serverConfig.parties.enabled` | `true` | `false` | Avoid maintaining a second party system alongside FTB Teams. |
| `serverConfig.claims.maxPlayerClaims` | `500` | `1024` | Allow each player to protect a large factory footprint. |
| `serverConfig.claims.maxPlayerClaimForceloads` | `10` | `1024` | Allow all claimed chunks to stay loaded if requested. Check server capacity before opening multiplayer. |
| `serverConfig.claims.maxClaimDistance` | `5` | `32` | Permit claims up to 32 chunks away along either horizontal axis. |

### Claim spawn protection

GTOCEuM Core suppresses natural monster spawns, phantoms and patrols throughout the height of a claimed chunk, even when the owner is offline. Unclaiming restores normal spawning immediately. Build natural hostile mob farms outside claims.

Passive animals, spawners, raids, summons and scripted encounters keep their normal rules. Existing monsters can enter or remain in a claim. The integration is inactive without Open Parties and Claims.

## FTB Backups 3

[Server settings](../../pack/config/ftbbackups3-server.json5)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `backup_timer` | `120` | `60` | Schedule automatic backups every hour instead of every two hours. |
| `notify_admins_only` | `false` | `true` | Limit backup progress messages to admins and the single-player host. |

## FTB Essentials

[Command settings](../../pack/config/ftbessentials.json5)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `misc.enderchest.enabled` | `true` | `false` | Disable the command that opens an Ender Chest from anywhere. |

Core enforces the [same-dimension travel rule and personal home exception](transportation.md#teleports-and-magic). FTB's static dimension blacklists cannot compare the player's dimension with the destination.

## FTB Library

[Client settings](../../pack/config/ftblibrary-client.json5)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `sidebar.buttons."ftblibrary:toggle/gamemode".enabled` | `true` | `false` | Hide the game mode shortcut in the inventory sidebar. |
| `sidebar.buttons."ftblibrary:toggle/day".enabled` | `true` | `false` | Hide the shortcut for setting daytime. |
| `sidebar.buttons."ftblibrary:toggle/night".enabled` | `true` | `false` | Hide the shortcut for setting nighttime. |
| `sidebar.buttons."ftblibrary:toggle/rain".enabled` | `true` | `false` | Hide the weather shortcut. |

## FTB Quests

The [starter chapter](../../pack/config/ftbquests/quests/chapters/gregtech.json5) links the five equipment advancements and the first research unlock. The [tech and magic chapters](quests.md) guide the rest of the pack. The [quest file](../../pack/config/ftbquests/quests/data.json5) supplies the fields required by the pinned reader.

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `version` | `13` | `13` | Use the installed JSON5 format. |
| `default_reward_team` | `false` | `false` | Keep personal rewards as the default. |
| `default_consume_items` | `false` | `false` | Item checks keep the player’s equipment. |
| `default_autoclaim_rewards` | `disabled` | `disabled` | Leave claiming under player control. |
| `default_quest_shape` | `circle` | `circle` | Use the standard quest marker. |
| `default_quest_disable_jei` | `false` | `false` | Keep access to recipe lookup. |
| `drop_loot_crates` | `false` | `false` | Keep loot crates disabled. |

## FTB Ultimine

[Server settings](../../pack/config/ftbultimine-server.json5)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `costs_limits.max_blocks` | `64` | `32768` | Set the server ceiling. The [normal preset](mods.md#what-core-adds-to-other-mods) applies lower limits by tool. |
| `misc.merge_tags` | `minecraft:base_stone_overworld`, `c:ores/*`, `forge:ores/*` | `minecraft:base_stone_overworld`, `c:ores` | In shapeless mode, group base stone together and let different ore types in the common ore tag count as one group. |

## Inventory Tweaks

[Client settings](../../pack/config/invtweaks-client.toml). The class patterns below are `[[sorting.containerOverrides]]` entries. An empty `sortRange` disables sorting for that container. Built-in exclusions still apply.

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `tweaks.enableButtons` | `3` | `0` | Hide both inventory sort buttons and keep middle-click sorting. |
| `tweaks.quickStack` | `true` | `false` | Remove the quick-stack arrows next to the player and container inventories. |
| `appeng.client.gui.*` | Selected AE2 screens | `""` | Protect all AE2 screens from inventory sorting. |
| `de.mari_023.ae2wtlib.*` | Selected wireless terminals | `""` | Cover all AE2 Wireless Terminals screens. |
| `com.glodblock.github.extendedae.*` | ExtendedAE client GUI package | `""` | Cover ExtendedAE menus outside the default package match. |
| `.*PatternContentAccessTerminalScreen` | No matching rule | `""` | Protect pattern contents from sorting regardless of the screen’s package. |
| `brachy.modularui.*` | No matching rule | `""` | Preserve the layout of machine and other ModularUI slots. |

## Jade

[Client settings](../../pack/config/jade/jade.json)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `general.fluidMode` | `ANY` | `FALLBACK` | Show fluid information when no higher-priority target is available. |
| `general.itemModNameTooltip` | `true` | `false` | Avoid adding another mod name to item tooltips. |

## JEI

[Client settings](../../pack/config/jei/client/default/jei-client.ini)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `ingredientList.hideIngredientsWhenNotSearching` | `false` | `true` | Keep the search field available and show ingredients only while a query is present. |

Core uses the full JEI search row for text. The gear and its mouse shortcuts are removed. JEI's keyboard bindings and server permissions are unchanged. This layout change is independent of the resource pack.

## I18nUpdateMod

[Client settings](../../pack/config/i18nupdatemod.json)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `onlyWhenChineseSystem` | `false` | `true` | Without a Chinese operating system the mod does nothing and downloads nothing. |
| `excludeMods` | Empty | `ars_nouveau` | [Our fork](../forks/ars-nouveau.md) has all its Chinese texts. The download would replace hundreds of them. |

The mod reads the game version from the arguments of the launcher. `dev.ps1 play` passes none, so there it only logs a warning.

## Patchouli

[Client settings](../../pack/config/patchouli-client.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `disableAdvancementLocking` | `false` | `true` | Let players read advancement-locked book entries while planning progression. Recipe unlocks are unchanged. |

## Titanium

[Tag settings](../../pack/config/titanium/titanium-tags.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `TagConfig.ITEM_PREFERENCE` | 16 namespaces, starting with `minecraft` and `emendatusenigmatica` | `["minecraft", "gtceu"]` | Prefer vanilla items, then GregTech items, when Titanium chooses an item from a tag. |

## Xaero’s Lib

[Common settings](../../pack/config/xaero/lib/common.cfg)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `allow_internet_access` | `true` | `false` | Disable internet access through Xaero’s shared library. |

## Xaero’s Minimap

[Client settings](../../pack/config/xaero/minimap/client.cfg)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `update_notifications` | `true` | `false` | Keep minimap update prompts out of the pack. |

## Xaero’s World Map

[Client settings](../../pack/config/xaero/world-map/client.cfg)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `update_notifications` | `true` | `false` | Keep world map update prompts out of the pack. |

## FML

[Loader settings](../../pack/config/fml.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `versionCheck` | `true` | `false` | Skip FML’s mod update checks on startup. |
| `dependencyOverrides.nanny` | No override | `["-minecraft"]` | Ignore NaNny’s incorrect Minecraft version range for this pinned build. Other dependency checks remain in place. |

## NeoForge

[Client settings](../../pack/config/neoforge-client.toml)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `showLoadWarnings` | `true` | `false` | Skip the warning screen at startup. Warnings remain in the log. |

## Mouse Tweaks

[Client settings](../../pack/config/MouseTweaks.cfg)

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `LMBTweakWithoutItem` | `1` | `0` | Let Inventory Essentials handle empty-hand Shift-drag. Keep Mouse Tweaks wheel transfers, left-drag with an item and right-drag placement. |

## Minecraft

[Client options](../../pack/options.txt). Packwiz and development staging preserve existing player options.

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `version` | `4790` | `4790` | Identify the options format used by Minecraft 26.1.2. |
| `realmsNotifications` | `true` | `false` | Hide Realms notifications on fresh clients. |
| `resourcePacks` | `[]` | Vanilla, mod resources, `file/Pastoral Beta 1.6.4.zip`, `file/pastoral-compat.zip` | Load [Pastoral](https://modrinth.com/resourcepack/pastoral/version/6W31UG4I) first so [Pastoral Compat](rendering.md#pastoral-compat) can match modded terrain to its vanilla surfaces. |
| `key_key.inventoryessentials.sort_inventory` | `key.mouse.middle` | `key.keyboard.unknown` | Leave middle-click to Inventory Tweaks Refoxed and respect its [screen exclusions](../../pack/config/invtweaks-client.toml). |

[CozyUI Modern](../../mods/cozyui-modern/README.md) draws the chest interface separately. Existing profiles retain their resource pack selection.

## Iris Shaders

[Client defaults](../../pack/config/iris.properties) are preserved after initial installation.

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `shaderPack` | Empty | `photon_v1.4.zip` | Select [Photon v1.4](https://modrinth.com/shader/photon-shader/version/BnGklH5y). |
| `enableShaders` | `true` | `true` | Start with Photon enabled. Players can disable shaders in Video Settings. |

### Photon

[Shader options](../../pack/shaderpacks/photon_v1.4.zip.txt) apply to Photon 1.4. Existing player edits are preserved.

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `NORMAL_MAPPING` | `false` | `true` | Light follows rock grain, crystal facets and machine bevels. |
| `SPECULAR_MAPPING` | `false` | `true` | Give stone, metals and glass different reflections and keep glows local to lit pixels. |
| `POM` | `false` | `false` | Keep parallax occlusion mapping off. Ore cutouts must stay aligned with their host rock. |

## Stellaris

The pack leaves these settings at their defaults. Check `config/stellaris.json` on older installations if the terrain is invisible during descent.

| Config | Default | Value | Why |
| --- | --- | --- | --- |
| `vehicleConfig.rocketTpHeight` | `400` | `400` inherited | Start lander descent and trigger rocket departure at Y=400. At Y=1,000, terrain can be beyond the client’s render distance. |
| `gravityConfig.enableGravityEffects` | `true` | `true` inherited | Keep planetary gravity active. |
| `oxygenConfig.enableOxygenSystem` | `true` | `true` inherited | Keep oxygen requirements active during space travel. |

## Editing and verification

These settings are maintained by hand, using [GregTech Odyssey 0.6.0](https://github.com/GregTech-Odyssey/GregTech-Odyssey/tree/3105973/config) as a reference. Global Packs loads the data and resource packs.

Write every `.json5` file as normal JSON, with double-quoted keys and strings and without comments or trailing commas. Explain settings in this document instead. `.\dev.ps1 check-tools` rejects other JSON5 syntax. The FTB mods still need the `.json5` extension.

1. After editing a shipped file, run `packwiz refresh` from `pack/`. Staging verifies the index and nested config files. A changed index creates a new profile directory.
2. Run `.\dev.ps1 verify-pack` from the repository root. The pack tests check loaded GregTech and AE2 settings and ExtendedAE item and fluid capacities. Standalone core tests use mod defaults.
3. Stage the pack before running `.\dev.ps1 verify-logins`. The two clients check GregTech panel timing, EU display, JEI registration and reconnect behavior.
4. On a fresh client, check the FTB sidebar, Jade fluid targeting, JEI search position and Xaero profile after saving. Check terrain visibility at the start of lander descent. The login and flight fixtures use their own player options.
