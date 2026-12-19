# Optional mod compatibility

This is the test plan for players who want to customize GTOCEuM after the base pack is complete. See [default integrations](mod-integration.md) and the [dependency forest](dependency-forest.md) for what already ships. **No optional combination below has been verified against a finished release.** Earlier development results are useful starting points.

[Removed mods](#removed-mods) · [Additional candidates](#additional-candidates) · [Known risks](#performance-and-rendering) · [Test procedure](#how-to-verify-an-add-on) · [Results](#release-results)

## Removed mods

These 20 projects previously had packwiz pins. The versions and sides describe the last development pins. They provide a starting point for reproducing issues, not a recommendation to install those versions. Check the target Minecraft version, loader, side and required libraries again for each release.

### Client only

| Mod | Former version | Why it left | What to test |
| --- | --- | --- | --- |
| Extreme Sound Muffler | 4.04 | Sound Control & Manager handles sound filtering. | Compare with the bundled manager enabled and disabled. Check duplicate shortcuts, machine loops, volume persistence and reconnect. |
| Hide Experimental Warning | 1.3 | Keep the world list's experimental indicator visible. | Check world selection, backup prompts and NeoForge warnings separately. |

### Building, storage and automation

These mods previously ran on both client and server.

| Mod | Former version | Why it left | What to test |
| --- | --- | --- | --- |
| Building Gadgets 2 | 26.1.2.4 | Effortless Building covers routine construction. | Test copy, paste and undo with claims, GT machines and AE2 parts. Check item and fluid accounting. Upstream template encoding is a [separate feature](forks/building-gadgets.md). |
| Construction Wands Revived | 4.0.2 | Overlaps Effortless Building. | Check wand cores, offhand use, placement limits, claims and withdrawal from wireless storage. |
| Chisel Reborn | 2.2.1 | Rechiseled and its AE2 add-on cover decoration. | Check variant conversion, connected textures, JEI and inventory shortcuts on the chisel screen. |
| Modular Routers | 26.1.2.2 | GT and AE2 handle routine automation. | Test fake-player actions in another team's claim, redstone control and machine access. Review progression with native recipes. |
| More Red | 26.1.2.3 | Vanilla redstone, GT and AE2 cover baseline control and transport. | Check bundled cable connections, timing, GT covers, multipart placement and chunk reload. See [other redstone options](#redstone-alternatives). |
| Pipez | 1.2.31 | GT pipes and AE2 handle transfer. | Check sided GT hatches, item filters, fluid backpressure, energy conversion and chunk boundaries. Verify no duplication or loss after reload. |
| Sophisticated Backpacks | 3.26.23.2262 | The pack chose [portable AE2 cells](portable-cells.md). | Install matching Sophisticated Core. Check Curios, tool swapping, magnets, sorting, Crafting Tweaks, death and reconnect. Stress both Tool Swapper upgrades on a disposable server because [upstream reported hangs](https://github.com/GregTech-Odyssey/GTOCore-Main/blob/a5e871ef/src/main/java/com/gtocore/common/data/translation/GTOItemTooltips.java#L186). |
| Sophisticated Core | 1.5.44.2510 | Its last required consumer was removed. | Check library loading with each supported consumer, Botania optional models and storage screen cleanup. Record the version with each result. |

### Exploration, travel and utilities

These mods previously ran on both client and server.

| Mod | Former version | Why it left | What to test |
| --- | --- | --- | --- |
| Camera Mod | 1.1.9 | Photography is optional. Extra Botany has its own camera. | Check camera key bindings, photo persistence, multiplayer image sync and shaders. |
| Dungeon Crawl | 2.3.17 | Additional dungeon generation and loot are outside the default progression. | Generate fresh chunks across several seeds. Check structure overlap, loot tiers and worldgen time. |
| When Dungeons Arise | 2.1.71 | Extra structures can supply early netherite. | Check Terralith generation, chest rewards, advancement loading and entity tags. |
| Hang Glider | 26.1.2 | Early unpowered flight changes [travel progression](transportation.md). | Test fall damage, landing, jetpack controls, movement checks and server reconciliation. |
| Immersive Aircraft | 1.7.0 | Aircraft and their quest chapter were dropped. | Check fuel, boarding, chunk crossings, passenger reconnects and interaction with Stellaris flight. |
| Magnum Torch | 26.1.0 | [Claim protection](CONFIGURATION.md#claim-spawn-protection) handles hostile spawns. | Compare natural, passive, aquatic and spawner behavior inside and outside claims. Repeat after removing the torch and unclaiming. |
| Measurements | 4.0.0 | The tape measure has no progression requirement. | Check overlays with Xaero, GT structure previews and shaders. Confirm measurements across chunk boundaries. |
| Shrink. | 2.1.1 | Resizing and entity capture are optional. | Check collision, reach, entity capture permissions, mounting, death and dimension changes. |

### Former dependencies

Both were pinned on client and server. Test these only with an add-on that needs them.

| Project | Former version | Context and check |
| --- | --- | --- |
| Build A Spell | 1.0.3 | Removed when the local Ars Nouveau fork entered staging. Check for duplicate registrations, spell editing and server login with the fork. |
| Configuration | 4.1.2 | GregTech now uses native TOML. Check the consumer's config screen, dedicated startup and persistence across restart. |

## Additional candidates

These projects have different histories from the removed pins. A successful optional install does not imply that upstream quests, recipes or custom interfaces have been restored.

| Candidate | Why test it | First check |
| --- | --- | --- |
| [Better P2P](forks/better-p2p.md) | Separate local test build for AE2 network management | The two-client `verify-logins --better-p2p` profile checks linking and renaming before a reload and reconnect. Test other tunnel add-ons separately. |
| [Ars Meteorites](forks/ars-meteorites.md) | Separate ritual and JEI test profile | Test both rituals, Source costs, terrain protection and recipe reload. |
| Sophisticated Storage | Additional storage options, absent from both current packs | Pair with matching Core. Check Botania chest and barrel models, controllers and AE2 storage buses. |
| Chipped | Factory Blocks has two conditional workbench recipes. | Check both recipes with Chipped installed and ensure they disappear cleanly without it. |
| Farmer's Respite | Tea, coffee and kettle progression | Check Farmer's Delight recipes, loot and JEI. Review [code](https://github.com/Chefs-Delight/Farmersrespite-Fabric/blob/f5eacb08b53c84583d92160545e524a722591b75/LICENSE) and [asset terms](https://github.com/Chefs-Delight/Farmersrespite-Fabric/blob/f5eacb08b53c84583d92160545e524a722591b75/LICENSE_ASSETS) separately before porting content. |
| Torchmaster | Alternative spawn control | Repeat the Magnum Torch claim tests, including passive mobs and spawner exceptions. |

### Redstone alternatives

| Candidate | Feature to exercise |
| --- | --- |
| [Tiny Gates](https://www.curseforge.com/minecraft/mc-mods/tiny-gates) | Floor, wall and ceiling gates beside machine covers |
| [Slimy Circuits](https://www.curseforge.com/minecraft/mc-mods/slimy-circuits) | Surface wiring and signal propagation around corners |
| [Redstone Logic](https://modrinth.com/mod/redstone-logic/version/GLfcUbwo) | Clocks, pulse generators, latches and flip-flops across reloads |

Test each separately. Compare timing and cable behavior before suggesting a replacement for More Red.

### Performance and rendering

| Candidate | Earlier evidence | Retest condition |
| --- | --- | --- |
| Moonrise 1.0.3 | **Known startup failure** in development. An Open Parties and Claims mixin failed with the replacement chunk system. | Reproduce with exact versions first. Verify claim persistence and chunk loading after any fix. |
| Sodium Extra and Reese's Sodium Options | The previously reviewed builds needed Sodium 0.9.4 beta. The pack stays on 0.9.2: Sodium 0.9.4 refuses Iris older than 1.11.5, and Iris 1.11.4 is the newest for 26.1.2. | Select builds compatible with the release renderer. Test settings, shader reloads and GT screens. |
| C2ME, ScalableLux and AsyncParticles | Earlier candidates changed threading and were prereleases. | Test each independently for save integrity, lighting, generation, particle rendering and repeated reloads. |
| Krypton Reforged, Starlight, Radium Reforged, Noisium and Embeddium | Earlier review found no suitable 26.1.2 builds. | Recheck loader and version availability. Evaluate renderer replacements separately from additive mods. |
| Mobtimizations and CoroUtil | CoroUtil lacked a consumer in the selected pack. | Revisit only if the mob optimization mod targets the release version. Measure AI behavior and tick time. |

Other upstream performance candidates for later review include Chloride, AllTheLeaks, Alternate Current, Async Locator, Bocchium, CullLessLeaves Reforged, DoesPotatoTick?, Fast Events, Fast NBT, Fast Recipe Search, FastSpawner, fix GPU memory leak, Flerovium, Fluidium, Lean Object, Nolijium and Redirector. Check for overlapping fixes in the default stack first.

### Upstream components left out

GTO Seal Runtime, Botarium, Duplicationless and Event Wrapper are historical dependencies. Standard NeoForge loading, Stellaris, native registry lookups and Extra Botany Revived removed their original uses. Revisit a library if a specific optional mod requires it.

Keep the default quests completable without optional mods. During quest conversion, check Pipez's two Steam tasks and rewards, Immersive Aircraft's Steam engine, ULV gear icon and Tips biplane, and Farmer's Respite's ULV Assembler and Packer rewards. Keep the machine tasks independent of optional food rewards.

## How to verify an add-on

1. **Establish the baseline.** Record the pack release, Minecraft, NeoForge and exact mod versions. Use a disposable copy of a clean profile and world. Confirm the original pack loads first.
2. **Isolate the change.** Add one candidate and only its required dependencies. Record the source URL, versions, configuration changes and installation sides. Keep the default pack lock unchanged. Test a client-only mod against an unchanged server.
3. **Exercise the feature.** Start a fresh world, join a dedicated server, run the row's checks, reload data, reconnect and restart. For world generation, compare identical seeds and explore new chunks. Check for new errors, missing recipes, item loss and duplication.
4. **Separate compatibility from balance.** Record earlier access to flight, storage, loot or automation even when the mod works correctly. Distinguish unsupported pack-specific features from crashes or data loss.
5. **Resolve and retest.** Reproduce failures with the smallest mod set. Prefer a compatible version or documented setting. Keep any integration conditional on the add-on being present. Retest with and without the mod, including the [default pack checks](DEVELOPMENT.md#verify-gameplay) after code changes.

## Release results

No release tests recorded yet. Use **Verified** for a tested combination, **Limited** for a working combination with a documented limitation or workaround, and **Incompatible** for a reproducible blocking issue. Unlisted combinations remain untested. Never assume a result carries over to a different pack release.

| Pack release | Add-on and dependencies | Install sides | Result | Tested feature, caveat or fix | Evidence and date |
| --- | --- | --- | --- | --- | --- |
