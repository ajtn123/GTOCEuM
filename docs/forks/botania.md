# Botania

The pack uses Botania Revived, Extra Botany Revived and Masterful Botany as released, without a fork. Core connects them through events and public interfaces. [Magic](../core/magic.md) describes the result.

## Decisions

- **All of Botania stays.** Its own crafting works, and GregTech machines are offered beside it. GTO-only materials come from machines.
- **1 mana = 1 Source = 1 EU** in the machines meant for it. GTOCore gives four Source per mana.
- **The first Gaia Spirits** come from the Guardian.
- **Alfheim** needs the mead and all twelve relics, whichever portal is used, on top of Masterful Botany's own rules.
- **Changed flower recipes** of Botania Revived stay as they are.

GTO once tried a [smaller Botania](https://github.com/GregTech-Odyssey/GTOCore-Main/pull/118) made of machines and took it back within days. Nothing of it is used here.

## GTO's mods and ours

| GTO | Here | Note |
| --- | --- | --- |
| Botania GTO Edition (`botania`) | Botania Revived (`botania`) | Classes are in `velrondevs.botania`. Pools count mana as 32-bit numbers, core's machines as 64-bit. |
| Extra Botany: Reburn (`extrabotany`) | Extra Botany Revived (`extrabotany`) | The same IDs, other classes |
| MythicBotany (`mythicbotany`) | Masterful Botany (`masterfulbotany`) | Other IDs. Check each one when converting recipes. |

GTO's fork needs its libraries for sync, ticking and particles. Core's versions of its [larger pools](../core/magic.md#larger-pools-and-jars) and slower flowers in multiblocks do not.

Ars Meteorites has two Botania palettes: Floral Fertilizer gives petal blocks, Life Essence Botania's materials.

`verify-pack botania_pack` checks the runes, the add-ons' recipes and the [creative items](../progression/balance.md#rules). Botania Revived's models for Sophisticated Storage log errors without that mod, which is harmless.
