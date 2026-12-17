# Upstream gameplay integrations

Compared with [GTOCore-Main 0.6.0 at a5e871ef](https://github.com/GregTech-Odyssey/GTOCore-Main/tree/a5e871ef/src/main/java/com/gtocore). This inventory groups the upstream `integration` packages and related mod-specific mixins by what players can do. See the [pack catalog](mod-integration.md) for installed versions and the [dependency forest](dependency-forest.md) for required libraries.

## Inventory and search

| Integration | Current behavior | Scope |
| --- | --- | --- |
| Mouse Tweaks | Right-drag, left-drag with an item and wheel transfers stay enabled. Wheel transfers respect occupied ModularUI destinations and treat take-only slots as outputs. | ModularUI supplies hover lookup. The pack skips ghost, disabled, non-pickup and AE2 view-cell slots. The upstream virtual ingredient and two-in-one menus have no direct counterparts. |
| Inventory Essentials | Shift-drag and transfer shortcuts skip hidden, ghost and AE2 view-cell slots. The server checks both bulk and single transfers. | Fresh profiles leave sorting to Inventory Tweaks Refoxed. Existing profiles keep their key bindings. See [client settings](CONFIGURATION.md#mouse-tweaks). |
| Just Enough Characters | Pinyin search works on AE2 facility names, locations, resources and crafting material names. | The installed mod already targets terminal names, tooltips, pattern access, ME Requester and JEI. The team research tree and **Templates** page also search by Pinyin. Filter templates by technology, product or recipe ID. Recording uses the same server checks as `/gto_research export`. |
| Bilingual Tooltips | AE2 searches the active display name and the secondary language table for translatable names. | Uses the root translation key. Nested component arguments and a second Jade tooltip line need separate work. |

## Mining and cutting

| Integration | Current behavior | Scope |
| --- | --- | --- |
| FTB Ultimine | Select **Shapeless (Area)** to reach another matching block up to three blocks away on each axis. Only matching blocks extend the search. Results are sorted by distance and stay in loaded chunks. | Uses FTB's matcher and the pack's merged tags. The excluded block tag protects AE2 cable buses. |
| Ultimine tool limits | Normal survival starts at 32 for GT tools, 16 for ordinary tool components and one for other items. Mining hammers and drills on GT ore and the LV chainsaw on wood multiply the base by four. Powered GT tools also multiply by two per electric tier. | The server ceiling always applies. Creative players use that ceiling. Ars spell books use 64, 128 or 256. The infinite spray can uses GT's chain length. The Ultimine affix applies after the tool multiplier and before the server cap. The pack does not register a Vajra or alternate difficulty presets. |
| Farmer’s Delight | Use a knife to cut an onion on a board over obsidian. Each successful cut consumes the onion, plays a sound and has a 5% chance to turn the block below into crying obsidian with visual lightning. | Also accepts successful cuts of other onions tagged `c:crops/onion`. The pack adds the missing cutting recipe for the Farmer’s Delight onion. |

## Other upstream groups

| Integration | Port status and remaining work |
| --- | --- |
| AE2 and add-ons | [Core AE2](core-ae.md) and the [fork](forks/applied-energistics-2.md) cover crafting, terminals, routing and wireless access. Review the [remaining add-on differences](ae-addons.md), including recipe and UI parity. |
| GregTech, LDLib and EMI | GT, ModularUI and JEI supply the current machine UI and recipe browser. JEI indexes all 153 technology nodes by scan samples and gated products. The information pages open the team tree and cannot be encoded as AE processing patterns. The scanner shows the installed survey chips and discovery points. GT recipe tooltips show casing, drone, radiation, beam, reactor and nanite requirements. FTB XMod Compat supplies quest pages for available, searchable quests with visible ingredient rewards. |
| Jade | GT already provides recipe logic, output, machine mode, maintenance, parallel operation and ME connectivity. The [pack provider](../core/src/main/java/dev/gtoceum/core/integration/jade/MachineReadings.java) adds vacuum supply and recipe requirements, thermal limits, coil temperature, duration and EU upgrades, amplifier speed and accelerator settings. Owners and their team see ME node counts and aggregate storage. Hold the Jade details key for 20-tick input, output and requests. Requests include retries when buffers remain empty. Jade’s own JEI plugin handles recipe and usage keys. |
| FTB Teams, Quests, Library and XMod Compat | [Quest authoring](quest-integration.md) covers the GreyTech starter chapter, team research, preset and mod checks, repeat timers and gated exchanges. Item rewards claimed during death are delivered once on respawn or reconnect. Native editor permissions and XMod Compat recipe links are verified on two clients. The rest of the quest book and arcade shop content are deferred. |
| Apotheosis | Craft a Gem Filter with eight Livingsteel foils around a steel plate. Select a gem type, purity or both and optionally invert the match. Craft the filter alone to clear it. Breaker affixes boost Ultimine or restore a finite bedrock deposit when an ore is harvested. Bedrock ore bonuses require GregTech bedrock ores to be enabled. The default pack has only the fluid deposits. Fake players restore 5% rounded to an operation. The installed JEI plugin supplies gem cutting and salvaging. |
| Xaero maps | The ME grid map projects storage arrays and the local player on a north-up diagram. Hover a row to locate the array or use **Pin** to mark it in Xaero. Shift-right-click a facility row to share the same temporary destination. The pin hides in other dimensions and clears on disconnect. The **World map** button and Xaero’s configured map key open the native map without changing its dimension or zoom. |
| Open Parties and Claims | Claims retain their native access rules and protect against natural monsters and patrols. The pack does not grant arbitrary visitors permission to break blocks or interact. Owner access, an unrelated visitor and release of the claim are covered by a GameTest. The multiplayer fixture checks party changes and revocation with a live wireless controller. |
| Botania, Extra Botany and Mythic Botany | Retain the pack’s chosen mods. Flower ticking, pylon rendering, Gaia encounters, Alfheim access and mana displays await gameplay decisions. |
| End Remastered | The current eye registration already omits durability. Using an eye can consume it. Upstream's damageability override did not grant unlimited uses. |
| Tool Belt | The current `BeltAttachment` clone handler has no call to `Player.revive()`. The old capability fix has no target. |
| Easy Villagers, Corpse and Curios | Corpse previews retain the newest equipment first. If the history approaches either packet or NBT memory limits, older entries lose their preview, then the oldest entries are omitted. Death files and recoverable inventories stay intact. Corpse dummy entities are cleared on level unload. Easy Villagers now uses weak preview caches. The two-client check compares the components of terminals, worn cells and filled belts across respawns with and without inventory retention. |
| Patchouli, Balm, GeckoLib, ModernFix, Sodium and renderer fixes | Check book lookup, recipe pages, model caching and level unload behavior against current APIs. These are version-specific patches. |
| Ad Astra | Stellaris and Far Orbits provide travel, oxygen and planet progression. Old Ad Astra registration and overlay hooks do not apply. |
| Removed or absent mods | No integration for Chisel, Construction Wands, Building Gadgets, More Red, Pipez, Biomes We’ve Gone, CorgiLib, Deeper and Darker, Flerovium, Jumbo Furnace or Render Blender. |
| Ars Meteorites | The [separate test profile](forks/ars-meteorites.md) covers ritual behavior. The default staging manifest omits this mod. Upstream meteorite palettes reference Ad Astra and Deeper and Darker blocks that need replacements. |
| Other mod recipe classes | The upstream ComputerCraft, Super Factory Manager, Immersive Aircraft and Modular Routers recipe sets target mods outside this pack. |
| Sophisticated Backpacks and Core | Removed. [AE2 portable cells](portable-cells.md) cover personal storage and multiblock supplies. Sophisticated Storage remains absent. |

## Verification

Run `./dev.ps1 verify-pack core_loaded` to check the server transfer policy, Area registration and traversal, tool limits, cable tag and cutting recipe. Run `./dev.ps1 verify-pack` for the complete reload suite. Run `./dev.ps1 verify-logins` for two fresh clients, their persisted sort bindings, Mouse Tweaks settings, ghost slot filtering, Pinyin lookup, JEI registration and multiplayer reconnect. These checks do not simulate physical mouse drags or measure the random conversion rate.
