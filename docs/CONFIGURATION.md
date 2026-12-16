# Pack configuration

These hand-maintained defaults adapt the settings from [GregTech Odyssey 0.6.0 at 3105973](https://github.com/GregTech-Odyssey/GregTech-Odyssey/tree/3105973/config) to the Minecraft 26.1.2 builds in this pack. New installations use [pack/config](../pack/config). Server administrators can change them without rebuilding core.

## Power and automation

| File | Pack behavior |
| --- | --- |
| [ae2-common.toml](../pack/config/ae2-common.toml) | Infinite channels, normal AE power usage, developer tools off, no block damage from the Matter Cannon or Tiny TNT. Networks still need power and a physical connection. |
| [ae2-client.toml](../pack/config/ae2-client.toml) | Full-height terminals, pinned crafts, separate terminal search, facade items visible in the recipe viewer with facade recipes hidden. The older JEI-specific keys moved to the recipe viewer section. |
| [gtceu.toml](../pack/config/gtceu.toml), [server](../pack/config/gtceu-server.toml), [client](../pack/config/gtceu-client.toml) | ME hatches draw 1 AE/t at idle. Multiblocks gain a recipe tier from multiple energy hatches only when all share a voltage. Assembly lines check item order and allow any fluid order. Weather and adjacent terrain no longer trigger explosions. GT tools are optional for breaking machinery. Advanced iron recipes are relaxed, tool enchantments enabled and UI animations last 300 ms. |
| [extendedae-common.toml](../pack/config/extendedae-common.toml) | The Oversize Interface multiplier is 4,096. A slot holds 262,144 planks or 16,384,000 mB of water. Assembler Matrix maximum size is 16. Namespace-specific entries follow the installed version. |
| [merequester-common.toml](../pack/config/merequester-common.toml) | Each ME Requester supports 16 requests, needs no channel and draws 1,000 AE/t at idle. |
| [modularrouters-common.toml](../pack/config/modularrouters-common.toml) | Routers start at 40 ticks per operation, with a 10-tick minimum and a 200-tick low-power interval. Fluid transfers start at 100 mB, gain 20 mB per upgrade and cap at 1,000 mB. |
| [solcarrot-server.toml](../pack/config/solcarrot-server.toml) | Earn one heart per ten unique foods through 100 foods. The current NeoForge server configuration lives in the config directory. |

**Plan power before placing a Requester.** One ME Grid Power Supply can deliver 512 AE/t. Two supplies leave only 24 AE/t for the rest of a network with one idle Requester. Include controller, hatch, wireless and active crafting costs when sizing the network.

## GregTech configuration

The pack fork uses NeoForge ModConfigSpec. It reads 109 startup settings from `gtceu.toml` before registering tiers and materials. Restart the game and server to change those settings. Keep the same startup file on both sides. NeoForge synchronizes the 15 gameplay settings in `gtceu-server.toml` when a player joins. The 47 rendering, minimap and UI settings in `gtceu-client.toml` stay local. There is no YAML loader or migration step.

The current fork has no matching options for harder rods, unique stone drops, low-energy progress, long-distance pipe minimums, three NanoSaber stats or the old FE converter switch. Native cable conversion remains enabled at 4 FE per EU.

## Server and survival defaults

| Area | Port decisions |
| --- | --- |
| Claims | Open Parties and Claims uses FTB Teams and the registered NeoForge permission API. FTB Ranks is absent. The separate OPAC party system is off. The upstream limits allow **10,000 claims and 10,000 forced chunks per player** within a claim distance of 100. Review server capacity before opening multiplayer. The old per-world `fromParty` key is gone. |
| Commands and mining | FTB Essentials allows 20 homes and 10 back entries. God mode and the upstream list of remote workstations are disabled. Ultimine permits **32,768 blocks per action** and merges base stone and the current common ore tag. FTB XMod Compat already uses automatic permissions and stage selection. |
| Backups | FTB Backups 3 replaces Advanced Backups. The one-hour interval approximates the upstream uptime schedule. Keep five ZIPs within 50 GB, compression level 4, with notifications for admins and automatic runs while players are online. The old incremental chain and activity controls have no exact equivalents. |
| Travel | Stellaris uses Y 1,000 for rocket departure and lander arrival, with oxygen and gravity enabled. Ad Astra machine and planet settings have no direct mapping to Far Orbits. |
| World and mobs | AI Improvements removes the upstream look, fish and farm-animal goals. Structure Layout Optimizer deduplicates template pool entries, which can change structure layout for a given seed. Nature’s Compass keeps upstream search settings. Apotheosis boss announcements reach 96 blocks. |
| Other gameplay | Ars Meteorites uses radii 5–50 and disables both built-in and data recipe switches. No replacement recipes are included in this settings pass. Extra Botany’s shared settings match its defaults. Its old telemetry controls have disappeared. AttributeFix already raises attack damage, armor, toughness and maximum health to one million. |
| Crafting | FastWorkbench hides the crafting table tooltip and uses a two-tick grid interval. Titanium prefers Minecraft and then GregTech items. Sophisticated Core’s old list only enabled items. Current defaults leave them enabled. |

## Client defaults

[options.txt](../pack/options.txt) seeds a fresh client. Packwiz marks it for preservation and development staging skips existing player options. The current resource pack list stays under Minecraft’s control. Matching key actions use the upstream bindings, including migrated FTB Quests and Xaero shortcuts. The client saves Crafting Tweaks’ compress-all and refill-last keys without their old Ctrl modifiers. JEI keeps its shortcuts because the upstream controls assumed EMI was installed. Its search bar is centered, with tooltip search enabled and prefixes for mods and tags.

- The FTB sidebar keeps team, quest and trash buttons and hides the four creative toggles. Old empty FTB client templates need no overrides.
- Xaero uses the top-right minimap offset, disabled update checks, disabled status effects and no world map footsteps. Jade keeps the armor limit and target exclusions. Fluid targeting uses FALLBACK because the installed Jade removed SOURCE_ONLY. Obsolete plugin IDs and sort entries are omitted.
- Modern UI carries over fonts, tooltip colors, blur and text metrics. Patchouli unlocks entries. Inventory Tweaks excludes storage and modular screens from sorting and keeps the current tag-based categories. Sophisticated Core disables button sounds.
- FML skips the early window and version checks. NeoForge skips the loading warning screen. BadOptimizations, ImmediatelyFast, Lithium and ModernFix use supported upstream overrides. The separate HUD batching flag is gone.

## Scope

The upstream tree has 394 files in `config` and nine under `defaultconfigs`. OpenLoader and FTB Quests account for 339 of them. This pass excludes quests, resource packs, data packs, generated names and enchantment definitions. Global Packs handles pack loading. No quest or world data is installed by the config port.

The pack has no matching configuration for AllTheLeaks, AsyncParticles, Chloride, Fast Recipe Search, LeanObject or Nolijium. More Red exposes server settings only. Old Forge renderer flags, unsupported ModernFix mixins, EMI-only layout controls and obsolete Ad Astra mechanics are omitted. Edit these files directly as the pack diverges from upstream.

## Verification notes

On a fresh client, check the FTB sidebar, Jade fluid mode, JEI search position and Xaero profile after the first save. The two-player fixture overrides the frame rate and view distance. The flight fixture supplies its own player options and uses the shipped mod configs. Its lander brakes throughout descent, so a return trip from Y 1,000 takes several minutes.

Run `./dev.ps1 verify-logins` after staging the stable pack to check that both clients finish GregTech JEI recipe registration. Arc furnace and macerator examples use a registered pickaxe when available. Missing tools no longer interrupt registration of later categories.

## Editing and checks

Run `packwiz refresh` from `pack/` after editing a shipped file. Staging verifies the pack index and every file under `config/`, including nested files. It copies them to the client, data, server and GameTest profiles. A changed index gets a new profile directory. To test fresh defaults, run `./dev.ps1 verify-pack` and `./dev.ps1 verify-pack --stellaris-dev` from the repository root.

The staged recipe test reads AE2 and GregTech settings from their running config objects. The provider test checks ExtendedAE capacity using actual item and fluid keys. Standalone core uses its own mod defaults.
