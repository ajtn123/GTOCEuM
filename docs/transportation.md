# Player transportation

This inventory covers the Minecraft 26.1.2 pack. Stages reflect recipe components, installed mods and default settings. They are estimates of when a player can build something. The complete survival route has not been playtested from a fresh world.

## Local travel

| Stage | Options | Gate or use |
| --- | --- | --- |
| Starting out | Walking, swimming, boats, horses and minecarts | Vanilla movement and transport, subject to pack recipes. See [surface speeds](#surface-speeds) for roads. |
| Early exploration | OpenBlocks Elevator | Each white elevator costs eight white wool and one ender pearl. Use aligned blocks for vertical travel. |
| LV | [Travel Anchor](machine-coverage.md#utilities) | Link two loaded team anchors up to 96 blocks apart with a data stick. |
| LV onward | Staff of Travelling | Craft with an LV or higher battery. Sneak-use on a team anchor to record it. Use within 192 blocks or sneak-use toward a clear landing up to 24 blocks away. Each successful trip costs 128 EU. |
| LV | Equipment Foundry, liquid-fuel jetpack | The foundry needs LV robot arms, an LV hull, steel plates and a steel crate. Install the Liquid Fuel Thruster on compatible chest armor and supply fuel. |
| LV onward | Powered movement upgrades | Motors improve movement, pumps improve swimming and pistons increase step height or jumping. Check the target armor slot in JEI. |
| MV | Electric jetpack | The Power Thruster takes an MV motor and aluminium even though the assembler draws only 30 EU/t. |
| EV | Advanced jetpack | The Advanced Power Thruster needs an EV motor, titanium and an EV assembler. |
| Titanium access | Stellaris Rover | Surface vehicle. The recipe needs four titanium ingots, two iron ingots, a tier 1 cable, a bucket and redstone. |
| End exploration | Elytra and fireworks | End ships provide the vanilla exploration route. |
| LuV | Creative-style flight | Install a Gravitation Engine in compatible chest armor. Its recipe needs LuV emitters. The module draws 768 EU/t before extra movement costs. |

See [Equipment Foundry recipes](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/data/recipe/misc/EquipmentFoundryRecipes.java), [thruster recipes](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/data/recipe/misc/MiscRecipeLoader.java), [crafting recipes](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/data/recipe/misc/CraftingRecipeLoader.java) and [flight energy use](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/common/module/CreativeFlightModule.java).

## Surface speeds

The [GregTech player tick handler](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/common/CommonEventListener.java#L597) applies one movement speed modifier based on the supporting block. The percentages below are relative to base speed. Sprinting, potions and equipment can change the resulting speed.

| Surface | Base speed | Block tag |
| --- | ---: | --- |
| Mud, soul sand | 60% | [`gtceu:very_slow_walkable_blocks`](../core/src/main/resources/data/gtceu/tags/block/very_slow_walkable_blocks.json) |
| Grass blocks, sand, red sand, gravel and GT material frames | 80% | [`c:slow_walkable_blocks`](../core/src/main/resources/data/c/tags/block/slow_walkable_blocks.json) |
| Dirt, stone, wooden planks and other untagged blocks | 100% | No modifier |
| Dirt paths, stone brick variants, smooth stone and polished stone variants | 120% | [`gtceu:paved_paths`](../core/src/main/resources/data/gtceu/tags/block/paved_paths.json) |
| GregTech colored studs | 125% | `c:fast_walkable_blocks` |
| All 16 colors of solid vanilla concrete | 140% | [`gtceu:concrete_roads`](../core/src/main/resources/data/gtceu/tags/block/concrete_roads.json) |
| GregTech light and dark concrete and their decorative variants | 160% | `c:very_fast_walkable_blocks` |
| Advanced industrial roads built from GTO high-strength concrete | 200% | [`gtceu:industrial_roads`](../core/src/main/resources/data/gtceu/tags/block/industrial_roads.json) |

The highest matching tier wins. The modifier clears while crouching, airborne, flying, riding or in water. The [client camera handler](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/client/ClientEventListener.java#L91) excludes the road modifier from FOV changes. On soul sand a temporary movement efficiency modifier cancels vanilla drag while the 60% rule applies. Active Soul Speed retains its vanilla bonus instead.

The [generated GT tags](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/data/tags/BlockTagLoader.java#L24) cover 28 concrete variants and 16 studs. [Runtime tag generation](../mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/core/MixinHelpers.java#L203) adds frames. Use the linked pack tags to change which surfaces belong to each tier. Run `./dev.ps1 verify-core gto_surface_speed` to check the movement attributes and transitions.

## Teleports and magic

Survival players can use FTB Essentials travel commands within their current dimension. The one cross-dimension exception is `/home` to a location they previously saved with `/sethome`. A player can return home from the Moon, for example, but cannot use `/back` to return to the Moon. The [pack settings](../pack/config/ftbessentials.json5) retain the default cooldowns and zero warm-up.

| Command | Default cooldown | Behavior |
| --- | ---: | --- |
| `/sethome`, `/home` | 10 s for returning home | One personal home in any dimension |
| `/back` | 30 s | Ten history entries, including death returns. The destination must be local. |
| `/spawn`, `/playerspawn`, `/warp` | 10 s each | Local spawn points and warps |
| `/tpa`, `/tpahere` | 10 s | Both players must be in the same dimension when the request is accepted. |
| `/rtp` | 600 s | Random destination 500–25,000 blocks from spawn. The End is excluded. |

[Core](../core/src/main/java/dev/gtoceum/core/mixin/CommandTravelMixin.java) checks the resolved destination before warm-up and again at teleport time. Only the home command can use the exception, even when a warp points to the same block. FTB's administrator exemption applies while `admins_exempt_dimension_blacklists` is enabled. Portals, rockets and magic use separate travel systems.

Ars Nouveau offers Summon Steed, Leap, Launch, Blink and Glide. A [Warp Scroll](../mods/ars-nouveau/src/main/java/com/hollingsworth/arsnouveau/common/items/WarpScroll.java) uses parchment, four lapis and four Source Gems for same-dimension travel. The [stabilized scroll](../mods/ars-nouveau/src/main/java/com/hollingsworth/arsnouveau/common/items/StableWarpScroll.java) adds cross-dimensional travel to a bound location. Warp portals and the Warping ritual provide fixed routes and group transport. Botania offers travel belts and the Flugel Tiara. Their place in pack progression remains undecided.

## Dimensions and space

| Destination | Route |
| --- | --- |
| Nether | Vanilla Nether portal and linked portals for long-distance travel |
| Ancient World | [Ancient Reactor Core and Return Anchor](core-ae.md) |
| The Otherside | [Ancient city portal and Sculk Flint and Steel](mod-integration.md#world-of-silence) |
| End | End Remastered portal progression. The Dimension Changer recipe is disabled. |
| Planetary surfaces and orbits | Stellaris rockets with a team survey, suitable drive, fuel and protective equipment |
| Surface to corresponding orbit | UV Space Elevator and a powered station connector at matching X/Z coordinates. Sneak and use an endpoint empty-handed. No rocket fuel is consumed. |

| Drive | Approximate equipment stage | Destinations |
| --- | --- | --- |
| T1 | HV recipes with EV components | Moon |
| T2 | EV | Mars |
| T3 | EV | Venus, Mercury |
| T4 | IV | Ceres |
| T5 | LuV | Io, Ganymede |
| T6 | ZPM | Enceladus, Titan, Pluto, Saturn Ring |
| T7 | ZPM | Glacio, Solar Surface |
| T8 | UV elevator assembler | Barnarda C |

The first Moon survey satellite and drive together require six Advanced Power Thrusters. The survey consumes the satellite and 16,000 mB of fuel, and retains the drive. Scan the recorded chip to unlock the body and its orbit for the team. Higher drives cover lower destinations. Earth and Earth orbit are available without a GTO drive.

See [flight and life support](core-port.md#space-progression), [drive recipes](../core/src/main/java/dev/gtoceum/core/api/space/SpaceRecipes.java), [destination tiers](../core/src/main/java/dev/gtoceum/core/api/space/SpaceBody.java) and [passenger transfer](../core/src/main/java/dev/gtoceum/core/api/space/SpaceElevatorMachine.java).

## Open design questions

Decide where magic travel fits in progression. A future AE-managed player transport network could require powered endpoints physically built at both ends so that teams must explore each destination first. Existing wireless terminals provide remote inventory access. No general-purpose AE passenger network has been implemented.
