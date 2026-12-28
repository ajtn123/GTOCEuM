# Materials

`.\dev.ps1 port-materials` converts GTOCore's elements, flags, icon sets, tag prefixes and materials. The header of each converted file lists what was changed. Tests: `gto_materials`, `gto_material_edits`, `gto_tag_prefixes`, `high_tier_parts`.

Core registers 74 elements. Of its original 1,435 material declarations, 815 now point to
[GregTech Chemistry](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/material) and 620 remain
under `gtoceum_core`. Existing Core fields reference the same GT material holders used by Chemistry.
The [industrial and magical liquids](items-and-blocks.md) are additional material registrations.
[Mineralogy](ores.md) defines the 36 ore
materials in [OreMaterial](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/OreMaterial.java).
Core binds 18 in `MagicMaterial` and 18 in `MaterialA`, preserving their order, IDs and Chinese names.
Mineralogy registers [213 specimens](ores.md#mineral-catalog), Wolframite, Phosphorite, Fluorite and
manganese(II) chloride under `gregtech_mineralogy`. Core binds `MaterialB.Fluorite` to that same Fluorite
entry for its calcium fluoride recipes. The planetary pack also registers `gregtech_mineralogy:cheese`.
Core supplies the `LEGEND` and `COSMIC` rarities. [Chemistry](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/fluid/ChemicalPhases.java) supplies the high-pressure gas, energy storage and energy release keys.
[Materials with moving cosmic textures and halos](../pack/rendering.md) have art of their own.

`CoreMaterialBuilder` stands in for GTOLib's material builder. GregTech runs a material's builder chain when the material registers, because tool types cannot load earlier. What GregTech's builder has no place for is in `MaterialExtras`: Chinese names, temperatures, rarities and glow.

Differences from GTOCore:

- GTOCore's fluid pipes with five arguments are acid proof. GTO's GregTech fork has no acid proofing.
- Materials with GTOLib's vajra tools make no tools.

## Edits to GregTech's materials

In `PostMaterialEvent`, Core extends GT8's flags, properties, plasmas and hazards at `HIGH` priority, after GregTech's own setup and before the alloy blast pass. Mineralogy supplies ore byproducts. Chemistry adds the catalyst and membrane flags and connects shared liquid and high-pressure phases.

**Neutronium and Amprosium** are swapped, as in GTO. Core assigns Amprosium to `GTMaterials.Neutronium` before GregTech reads the field. GregTech's Neutronium recipes, tools, coated rotors and tool tier therefore use Amprosium. `GTOMaterials.Neutron` keeps `gtceu:neutronium`, with GTOCore's blast temperature of 17,690 K, tools, rotor and coin.

**Properties** cannot be overwritten in GregTech Modern 8. Blast, tool, rotor, wire and hazard properties are removed and set again. Ore, fluid, dust and ingot properties are only added where a material has none, so GregTech's own fluids stay.

**Rhodium-Plated Palladium** loses its blast property and GregTech's recipe for it. GTOCore's recipe replaces that. It does not get `DISABLE_ALLOY_PROPERTY`, which needs the blast property.

**Items of other mods** replace GregTech's when the mod is loaded:

| Mod | Items |
| --- | --- |
| AE2 | [AEMaterials](../../core/src/main/java/dev/gtoceum/core/ae/AEMaterials.java) binds the crystal, dust and storage block for Fluix and Certus Quartz, plus Ender Dust. GT supplies silicon. |
| Stellaris | Desh ingot, block, raw ore and raw ore block |
| Botania, Extra Botany, Masterful Botany | Metals, gems and blocks |
| Ars Nouveau | Source gem |

Stellaris has no Ostrum, Calorite, Etrium or steel items, and World of Silence no soul crystal, soul dust or resonarium. GregTech makes these itself.

## Tag prefixes

`GTOTagPrefix` has GTOCore's 36 extra item forms: catalysts, membranes, nanites, milled forms, curved plates, machine components, connecting rods, blanks, flakes, crystal seeds, coins, superconductor bases, targets, breeder rods, MXenes, fibers and nano forms. The forms of a GregTech material register under `gtceu`, for example `gtceu:curved_copper_plate`.

Tiny and small dusts only exist for materials that have another property besides dust, or one of GTOCore's `GENERATE_TINY_DUST` and `GENERATE_SMALL_DUST` flags. Composite materials have no hot ingots.

The bio-oscillation generator takes four grades of connecting rods and wears a rod by one point in each cycle. Some stone prefixes for other worlds depend on stone blocks of mods that the pack lacks.

## Parts of UEV to MAX machines

GregTech Modern 8 lists the parts of its tiered machines, hatches and transformers only up to UHV. Above that, 387 recipes fell back to wood, iron, lead and red alloy. [`CraftingComponents`](../../core/src/main/java/dev/gtoceum/core/data/CraftingComponents.java) adds GTOCore's parts for UEV to MAX on every data reload. GregTech's parts up to UHV stay, except in the four UHV transformers, which now step up to UEV and take its Mithril cable.

Three of GTOCore's entries are corrected:

- Quadruple cables were in its list of single wires.
- UXV and higher cutters use Neutron saw blades, because Amprosium has none.
- High-current transformers use the springs of their own cables instead of red alloy and tin springs.

**The first OpV cable:** UXV transformers take Crystal Matrix cable. The Star Ultimate Material Forge Factory makes Corporeal Matter, and a Plasma Condenser turns its plasma into metal. Both jobs run at OpV before any OpV power exists. Two UXV energy hatches on each machine raise it to OpV, by the pack's [dual chamber setting](../pack/configuration.md#gregtech). The [survival audit](../progression/survival.md) follows this route.
