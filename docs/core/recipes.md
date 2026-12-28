# Recipes

Core has GTOCore's recipes at its normal difficulty. `.\dev.ps1 port-recipe-types` and `port-recipes` convert them, `port-ae` the [AE2 progression](ae2.md) and `port-meteorites` the meteorites. [What `port-recipes` leaves out](../generated/left-out-recipes.md) is listed by what it is missing. Tests: `gto_recipe_types`, `gto_recipes`, `gto_circuits_and_chances`, `gto_digital_batch`.

## Chemical reactions

[GregTech Chemistry](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe) supplies 27 process types to the pack's controllers. The 33 industrial groups contain 933 fixed recipe builders and nine routes from the reaction catalog. Steam cracking, flow-cell pairs and other computed recipes are counted separately. [CoreChemistry](../../core/src/main/java/dev/gtoceum/core/common/recipe/CoreChemistry.java) supplies the pack namespace, gates and current reload's recipe output.

The [first catalog](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/InorganicReactions.java) uses 53 material bindings in 45 transformations. One transformation can run on several machines or in two directions. These 57 routes overlap the industrial and base groups. The counts exclude GT8's automatic large reactor copies and distillery cuts.

| Source | Routes | Coverage |
| --- | ---: | --- |
| GT8 base groups | 39 | Carbonates, Solvay, salt, alkalis, water, acids and nitrogen chemistry |
| Pack industrial groups | 9 | Eight compressor programs and magnesite in the reaction furnace |
| New | 9 | Five [Retort programs](../../mods/gregtech-chemistry/README.md#using-a-retort), two neutralizations and two acid dilutions |

The [converter](../../scripts/port/chemistry.py) removes the three former Core reactor overrides for calcium hydroxide, calcite from quicklime and soda ash from carbon dioxide. The native plans carry circuits 1, 1 and 2 respectively. The furnace's `carbon_dioxide` program keeps its Core ID and 1,255 K coil requirement. The converter checks the old source IDs explicitly because family expansion hides the individual recipe builders.

The [chemistry_reactions GameTest](../../core/src/gameTest/java/dev/gtoceum/core/ChemistryReactionTest.java) checks the final recipe map including large reactors, runs calcination and carbonation in one Retort, then tests LV and MV access to bicarbonate decomposition.

## Recipe types

GTOCore's 149 own recipe types register under `gtoceum_core`, in GTOCore's groups. They keep slots, EU direction, sounds, defaults, recipe viewer visibility and research slots. 104 recipe types use 101 original progress bars. The other visible types keep GregTech Modern 8's specialised bars, including its circular mixer and bath.

The header of `GTORecipeTypes` lists upstream options the converter still omits. `RecipeTypeModify` sets the slot limits that matter and the crystal scanner. The wiremill keeps its second input for the circuit selector. Cutter and circuit assembler work as in GregTech Modern 8.

The Electric Implosion Compressor, Dimensionally Transcendent Plasma Forge and Super Particle Collider have original mono loops with English and Chinese subtitles. GregTech plays them from the working block until it stops or unloads. The recipe type converter assigns 35 processes a more specific GregTech sound, such as computation for a scan and a centrifuge for plasma separation. Eight electrical processes keep the arc sound.

### Recipe viewer

[RecipeLayouts](../../core/src/main/java/dev/gtoceum/core/common/recipe/RecipeLayouts.java) keeps GregTech's slot names and ingredient roles. Ten recipe types use custom layouts for launch, heat exchange, assembly, engraving and large output grids. The two half-cell pages also use these native widgets. The simulation output grid shows up to four rows of twelve slots at a time. Scroll for the remaining products.

[RecipeDetails](../../core/src/main/java/dev/gtoceum/core/common/recipe/RecipeDetails.java) adds details to sixteen types and draws the two half-reaction panels. The extra slots are for inspection only.

| Recipe | What to look for |
| --- | --- |
| Eleven heated processes | The temperature comes from `ebf_temp`. The rotating slot shows coils that meet it on base heat alone. A tooltip identifies recipes that require the coil's own heat. |
| Plasma forge | Uruium appears as an option up to 32,000 K when the forge can use its special coil rating. |
| Drawing | Install the pictured spool in the Spool Hatch. The machine and the viewer share the same five tiers. |
| Cosmos Simulation and Water Purification | The simulation tier or purification stage appears next to its symbol. |
| Elemental Resonance | The extra item or fluid is the recurring cost. Hover for its name and the base amount per pulse. |
| Electrochemical deposition | The two columns list required and produced ions separately, even when the same species occurs on both sides. Match the electrolyte and opposite charges, then check the membrane. |
| Fuel cell charging | A fuel half contributes EU. A storage half gives the density in EU/mB. These replace the placeholder 1 EU/t in the viewer. |

[RecipeMark](../../core/src/main/java/dev/gtoceum/core/common/recipe/RecipeMark.java) restores slot backgrounds when ModularUI binds a value or refreshes an overclock. A green ring marks retained inputs. The amber pellet marks a catalyst that a normal bus consumes or a Catalyst Hatch wears down. Those catalysts keep their input role for transfers. Electrodes have two contacts. The research guide shows a magnifier for samples and a cartridge for carriers.

## IDs

A recipe is `gtoceum_core:<type>/<name>`. GTOCore's recipes shared GregTech's namespace, so one with the same type and name replaced GregTech's. For each recipe that core adds, it therefore removes `gtceu:<type>/<name>`. Examples are plasma generator fuels and the steel of the primitive blast furnace. Recipes with a new name need an explicit entry in [`CoreRecipes`](../../core/src/main/java/dev/gtoceum/core/api/recipe/CoreRecipes.java).

## Differences from GTOCore

- **Rules** are fixed. `GTORules` only has those that recipes read, at GTOCore's normal preset.
- **Chances** have no boost per voltage tier, because GregTech Modern 8 has none.
- **Catalysts:** a recipe takes one catalyst item, which a bus uses up. The catalyst hatch only holds catalysts and wears them by one point per run, whatever the parallel. The ME catalyst pattern buffer supplies shared inputs that are not used up.
- **Gases:** large gas collectors need the record of the exact dimension. The World Data Scanner records the vanilla dimensions on the spot. Planetary gases use the dimensions of Stellaris and Far Orbits, and Damascus steel the Ancient World. Gas collectors and air scrubbers also run in the Flat and Void worlds of the Void Transporter. The Otherside is not available.
- **Overworld scrubbing** uses circuit 7. In the extractor, circuit 1 gives liquid sunshine from glowstone or a sapling from rubber leaves, and circuit 2 raw rubber from 16 leaves. Circuit 1 also selects light concrete cobblestone and the H8N4C2O4 rocket fuel mixture.
- **Slots:** the brick furnace has one more for its circuit, and the centrifuge a seventh output for depleted breeder rods.
- **Blocks:** the pack uses GregTech's steel blocks, and farmland where a recipe needs Farmer's Delight's rich soil. The Rarity Forge needs blocks of two magic mods.

## GregTech's own recipes

GTOCore has changed copies of GregTech's recipe loaders. The pack keeps those of the [GregTech fork](../forks/gregtech-modern.md) and changes single recipes:

| Recipes | In this pack |
| --- | --- |
| Chemistry | GregTech Chemistry selects the native GT8 chains, adds industrial processes and shares catalyst and membrane rules. Core handles the recipes that require pack progression or other addons. |
| Water and dyes | A brewery in a cleanroom turns 1,000 mB of purified water of grade 2 to 8 into any lower grade in 20 ticks. A circuit selects the grade. An ULV chemical bath makes a glow ink sac from an ink sac and 144 mB of glowstone. |
| Circuits and batteries | Core adds silicon carbide and germanium boule cuts, IGBT and FPGA cuts, crystal components and the scanner station. The research station and object holder keep GregTech's data carriers. |
| Crystal, wetware and energy | The UV crystal mainframe, both wetware computers, the active transformer and the UHV energy hatches need GTO's research. GregTech's ways around it are removed once the replacements have loaded. [First production](../progression/research.md#first-production) |
| Component Assembly Line | GregTech's assembler recipes for LV to IV stay. Each of these tiers also has eight recipes for 16 parts at its own voltage and casing tier. MAX has nine recipes for 64 parts at 2,013,265,920 EU/t for 12,000 ticks with MAX casings. The first MAX parts come from suprachronal assembly. |
| First circuits | Craft an open vacuum tube and sneak-use it on a running steam vacuum pump to seal it. |
| Superconductors | [Wires are made from bases](../progression/balance.md#superconductors) and finished. Repacking and fine wires stay. |
| Bending | Circuit 1 makes foil and circuit 3 curved plates. |
| AE2 | The Matter Condenser has glass and iron the other way round, so that the tier 1 tank of Stellaris stays craftable. |
| Drawers | The recipe only takes empty containers, so nothing inside is lost. |

Vanilla, food and ore recipes stay unless a replacement or a gate needs a change.

## Recipes made from other data

**Scanner and copier.** The Scanner writes a program for each of 108 solid elements, 16 fluid samples and the printable components. It uses up a blank disc and the sample: a dust or a bucket. The Element Copier keeps the disc and takes 1 mB of UU-Matter and one tick per unit of mass at UXV.

**3D printer.** It takes eight disposable tool molds and 72 mB of a molten material that has the tool. It makes as many tools as the durability of the material pays for. The mold stays inside.

**Disassembly.** Core derives it from the finished recipes of assembler, assembly line, circuit line and laser welder after each reload. A job must have one product, no chances and no second recipe for the same product. Put in the full batch without custom components. The machine gives back the certain items, universal circuits for circuit tags and clear fluids, but no molds. The survival audit ignores salvage, so it never counts as a first source.

## Checks

`verify-pack` fails on recipes that GregTech's lookup rejects and on recipes with more inputs than their type has. The survival audit resolves every GregTech ingredient and rejects empty ones and exact duplicates with the same machine, ingredients and circuit. It cannot find a recipe whose inputs are part of another's.
