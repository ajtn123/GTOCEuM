# Ars Nouveau direct port plan

Target Minecraft 26.1.2, NeoForge 26.1.2.130, and Java 25. Port Ars Nouveau under its existing `ars_nouveau` mod ID and preserve the gameplay behavior GTO expects. Source is the resource stored in jars and used by the crafting, ritual, and automation systems. That resource and its integrations come first. The spellbook, glyphs, and personal mana follow the first milestone.

## Reference versions

| Reference | Use |
| --- | --- |
| Upstream Ars Nouveau 5.4.1 at `9f77918` | Base of the standalone `26.1.2` branch in `mods/ars-nouveau-gto`. This Minecraft 1.21.1 NeoForge revision uses LGPLv3 and precedes the asset license change. [Pinned source and license](https://github.com/baileyholl/Ars-Nouveau/tree/9f77918ff2de65f1b7b7ea18a27daf6da544098c) |
| Ars Nouveau GTO Edition `1.20` at `dd90ba3` | Behavior reference for GTOCore's 4.12.29 pin. Apply the changes that belong inside Ars Nouveau on `26.1.2-gto` after the standalone port builds and starts. Check Source transfer rules, recipe semantics, rituals, and integrated AE2 storage. [GTO gameplay changes](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/blob/dd90ba32e38db01f43dbb24b045133ef5c090d72/GTO_CHANGES.md) |
| Build A Spell 1.0.3 | Currently staged for dependency testing. Switch the pack to the direct Ars Nouveau build once the first integration milestone passes. [Pack pin](../../pack/mods/build-a-spell.pw.toml) |

## Port order

| Work | Verification |
| --- | --- |
| Source storage and transfer | Generate Source, store it in regular and large jars, and transfer it through relays. Check conservation with partial acceptance, full receivers, chunk reload, and a server restart. |
| Imbuement and Enchanting Apparatus | Craft a Source Gem and run a pedestal recipe powered by jars. Verify consumption, catalysts, and output. Add representative GTO recipes for materials used by the Rune Engraving Chamber and Large Perfusion Device as their registries become available. |
| Rituals and automation | Run a Source-powered ritual through the brazier with sufficient and insufficient Source. Exercise Wilden Tribute progression and the Source-powered automation required by GTO recipes. |
| AE2 and GTO machines | Verify Source cells and the ME Source Jar against the pack's AE2 pin, including transfer accounting and restart. Check the GTO Mana Interface's Source conversion. Run the standalone port with AE2 absent and exercise the combined pack with AE2 installed. [AE2 pin](../../pack/mods/applied-energistics-2.pw.toml) |
| Spellcasting and remaining content | Restore the spellbook, glyphs, personal mana, and dependent gameplay after the Source, crafting, ritual, and AE2 checks. |

Use the pack's pinned GeckoLib and Curios builds for the first compatibility checks. Resolve the GTO fork's DataSyncLib, GTOUtils, and GTORenders uses as their ports become available. Keep GregTech, GTOCore, and GTOLib integration in the consuming project. [GeckoLib pin](../../pack/mods/geckolib.pw.toml) · [Curios pin](../../pack/mods/curios.pw.toml) · [GTO dependency notes](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/blob/dd90ba32e38db01f43dbb24b045133ef5c090d72/AGENTS.md)

Generate or convert recipes, tags, loot tables, and quest references from the pinned sources with explicit ID mappings. Keep the Source costs and ingredients in data where the target API supports them. Verify datapack reload, dedicated server startup, and the client configuration in fresh worlds.

The fork's `processResources` task converts legacy recipe ingredient fields during the build. It preserves recipe IDs, outputs, and Source costs. The first check covered all 663 bundled recipes and converted ingredient fields in 610 of them. Source storage and relay-position serialization passed an isolated check against the target classes. Full compilation and gameplay checks are pending.

## Asset terms

Use the code and assets from `9f77918` and preserve their notices. Upstream `main` reserved the assets in the next commit, `ef7814a`, and later removed the LGPL grant for its code. Pin imports by commit and check any separately licensed files before packaging. GTO documents its own LGPLv3 additions and separate CC BY-NC-SA 3.0 terms for AE2-derived textures. [Pinned license](https://github.com/baileyholl/Ars-Nouveau/blob/9f77918ff2de65f1b7b7ea18a27daf6da544098c/license.txt) · [Asset license change](https://github.com/baileyholl/Ars-Nouveau/commit/ef7814a40f5992c99520b9e0733f5742f3aae739) · [Code license change](https://github.com/baileyholl/Ars-Nouveau/commit/838e8ed19cd3a0429df0bf5260e6d3649be5811b) · [GTO asset provenance](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/blob/dd90ba32e38db01f43dbb24b045133ef5c090d72/README.md#许可证)

The combined port follows GPLv3 because it incorporates MineColonies pathfinding. The fork's `THIRD-PARTY-NOTICES.md` records the attribution. The build includes it in binary and source archives along with the GPLv3 text, the original Ars Nouveau LGPLv3 notice, and the existing BSD and MIT notices. Make the exact corresponding source available with binary releases. Add required notices as components are ported and flag cases where the terms are unclear or block the work. [Ars import commit](https://github.com/baileyholl/Ars-Nouveau/commit/d760566d73fe60c16650ce228ee7f5a39a0d8e18) · [GNU license compatibility](https://www.gnu.org/licenses/license-compatibility.html)

## Ars Meteorites

Resume the add-on after the brazier and Source transfer are working. Use the Ars Nouveau ritual path, preserve the meteorite recipe palettes and costs, and restore the registry used by GTO's Saturn-ring worldgen. Verify that the converted UHV quest retains its Neutron Activator route for netherite. [Ars Meteorites source](https://github.com/wanggugu197/Ars-Meteorites/tree/9e8daee4df4f1e0e4e2446cc4b6dcec77afa346a)
