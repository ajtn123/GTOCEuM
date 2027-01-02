# Recipes

Core has GTOCore's recipes at its normal difficulty. `.\dev.ps1 port-recipe-types` and `port-recipes` convert them, `port-ae` the [AE2 progression](ae2.md) and `port-meteorites` the meteorites. [What `port-recipes` leaves out](../generated/left-out-recipes.md) is listed by what it is missing. Tests: `gto_recipe_types`, `gto_recipes`, `gto_circuits_and_chances`, `gto_digital_batch`.

## Chemical reactions

See [Choosing a chemical production line](../progression/chemistry.md) for measured batch costs,
starting stock, material returns and comparisons at equal production volumes.

[GregTech Chemistry](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe) supplies 27 process types to the pack's controllers. Its 36 industrial groups draw on named reactions, installed materials and special processes. They include 21 electrode templates and two heat recovery cycles. [CoreChemistry](../../core/src/main/java/dev/gtoceum/core/common/recipe/CoreChemistry.java) supplies the pack namespace, gates and current reload's recipe output.

The [reaction catalog](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/Reactions.java) covers **1,717 transformations on 1,764 named equipment routes**. Each direction or equipment choice has its own route. The base pass writes 611 of them. The industrial groups write the other 1,153, including 39 catalyst grades. Without either Echo Grass or the Soul Shelf, omit one formulation and one recipe from the totals.

| Origin | Routes | Coverage |
| --- | ---: | --- |
| GT8 base groups | 578 | [Bauxite and slag](../../mods/gregtech-chemistry/README.md#recovering-aluminium-from-bauxite), 29 brewery charges, sterile growth media, native item conversions, paper and hot-ingot baths, [bulk extraction](../../mods/gregtech-chemistry/README.md#extracting-and-centrifuging), gemstone slurries, alloy powders, four shared furnace reductions, fuel blends, regional air, coal and wood fractions, acids, silicone, synthesis gas, indium, aromatics, [Polymers](../../mods/gregtech-chemistry/README.md#making-plastics), [petroleum](../../mods/gregtech-chemistry/README.md#refining-oil), platinum-group alternatives, rare earth sludge, carbon oxides, titanium, carbonates, Solvay, salt, alkalis, water, acids, nitrogen chemistry, cooling, acetates, distillation and electrolysis |
| Pack industrial groups | 1,153 | [Cooling](../../mods/gregtech-chemistry/README.md#cooling-and-distillation), industrial baths, autoclaving, membrane intermediates, vapor deposition, biochemical processing, halogen intermediates, [Mixer batches](../../mods/gregtech-chemistry/README.md#mixing-process-materials), [Furnace charges](../../mods/gregtech-chemistry/README.md#running-the-reaction-furnace), [fuel refining](production.md#fuel-refining-complex), [crystal growth](production.md#crystallization-chamber), [flotation](production.md#industrial-flotation-cell), [froth drying](production.md#vacuum-drying-furnace), [ceramics and boards](../../mods/gregtech-chemistry/README.md#making-ceramic-circuit-boards), [solvents and intermediates](../../mods/gregtech-chemistry/README.md#making-solvents), [refinery finishing and resins](../../mods/gregtech-chemistry/README.md#finishing-refinery-streams), [Leaching](production.md#leaching-tank), planetary air, [mineral fractions](../../mods/gregtech-chemistry/README.md#separating-mineral-fractions), [salts and ore roasting](../../mods/gregtech-chemistry/README.md#processing-salts-and-mineral-feeds), liquid tin, catalyst powders, naquadah refining, fermentation, advanced fuels, stills, carrier chemistry, polymerization, sulfur removal, direct refining, steam cracking, platinum group, rare earths, P507, formates, titanium, gas compression, roasting, cooling, heating, brine, iodide, mineral separation, drying, solutions and electrolysis |
| New in the base pass | 33 | Steam reforming, dinitrogen tetroxide dissociation, six Retort programs, six Evaporator programs, five Filter Press programs, seven [compact gas programs](../../mods/gregtech-chemistry/README.md#compressing-gases), two precipitation mixes, three dilutions and two neutralizations |

A [special reaction](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/SpecialReaction.java)
describes a process with its own workpiece, charge or controller rules. Examples include
coating a rotor, charging an electrolyte and treating a particular water grade. The
[recipe writer](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe/SpecialRecipe.java)
checks the inputs, products and slot limits before registration. Special reactions run
forward only. Count them separately from the named routes above. An electrode can have
only an ion transfer on one side and needs a compatible partner in the operating cell.

With the pack's default mods, 2,294 special programs are available across 42 process types.
GT8 adds 59 Large Chemical Reactor copies. Five electrodes have no item or fluid output of
their own, so the [production export](../progression/routes.md) includes 2,289 parents and
the 59 copies. The machine lookup test also covers the five electrodes. Installed materials,
wood types and optional mods can change these numbers.

The [pack converter](../../scripts/port/chemical_specials.py) preserves dimensions, research,
item components, circuits and optional mod bindings when it declares special recipes.
The [special reaction test](../../core/src/gameTest/java/dev/gtoceum/core/SpecialChemistryTest.java)
checks that installed jobs can be looked up with their actual inputs. For instance,
renaming the optical tube leaves the reaction available. Changing its processing stage blocks it.

A separate [material pass](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe/MaterialTreatments.java)
builds recovery routes for the grades present on the server. It covers component splits,
gem crystallization, hot ingot cooling, reagent baths, dirty and pure dusts, crushed ores,
magnetic concentrates and sifting. There are 2,243 material treatments in the
pack and 888 with GT8 and Chemistry alone. These recipes keep their GT8 IDs. The catalog check
uses the installed material registry to test the resulting charges and their machine lookup.
See the [route audit](../progression/routes.md#verify-standalone-installations) for comparisons
with GT8 alone.

The 743 [equation](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/Equation.java) routes use 815 material and form combinations across 785 registry IDs. Assayed feeds use exact fractions to check atoms and charge, including isotope labels. Solid compounds require whole formula units. [Homogeneous powders](../../mods/gregtech-chemistry/README.md#mixing-alloys) can be charged one dust at a time. 91 routes specify losses such as water, spent additives or unrecovered ore. Another 24 declare one-way splits for streams of unknown composition.

The 548 named [recoveries](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/Recovery.java) handle variable-grade streams, fractional dusts and independent yields. 99 have 226 separate rolls, including one-in-nine ash chances. An individual roll can miss even when another roll gives the same material. Reusable solids and fluids occupy their own slots and tanks throughout the batch. The [rare earth line](production.md#rare-earth-recovery) uses these rules for wet sifting, leaching, chloride separation and resin regeneration.

The five GT8 [isotope selections](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/IsotopeSelection.java) are a closed set of game rules with three gas yields and four independent dust rolls across two solid feeds. They only run forward in the Centrifuge. They cannot be used to infer an equation.

The 468 [formulations](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/Formulation.java) specify measured charges and yields. These can consume individual dusts of additives. A bulk route repeats the entire charge with its own power and timing. Only equations can be divided or reversed. The [plastics guide](../../mods/gregtech-chemistry/README.md#making-plastics) covers 27 conventional addition programs from five monomers and the supply changes for epoxy, nylon and polybenzimidazole. The two nanite recipes for PVC and PTFE stay in Core.

The [direction guide](../../mods/gregtech-chemistry/README.md#selecting-a-reaction-direction) covers methyl acetate, ethyl acrylate, dimethyl terephthalate, methane and nitrogen dioxide. The forward and reverse recipes share a checked balance. Each has its own selector, reusable charges, temperature and pressure range. The Chemical Plant and Chemical Complex read the chosen range at admission. Forty-seven programs support these controls. Circuits 10 and 11 distinguish the two hypochlorous acid routes. The silicon and methanol shortcut keeps the old research loader’s circuit 2 and now takes one extra bucket of water. Both silicone shortcuts return 4,000 mB of dilute acid.

Both installations can prime the peroxide line in the Arc Furnace. Ten charges each take one coke gem and 400 mB oxygen and yield 100 mB anthracene. The reactor holds the 1,000 mB bath and returns the quinone carrier. Glycerol recovery holds both soda ash and carbon dioxide. The PEEK recipe now accounts for water loss at the existing yield of 2,592 mB. The catalog checks occupied slots and tanks for these routes before GT8 loads them.

[Regional air](../../mods/gregtech-chemistry/README.md#cooling-and-distillation) stays tower-only. The catalog checks direct still selectors against the automatic cuts, including the extra circuit 12 on severely steam-cracked naphtha. The [blending guide](../../mods/gregtech-chemistry/README.md#mixing-fuels-and-coolant) covers bulk diesel, rocket propellants and the lazurite coolant charge. Both Chemistry installations use circuit 1 for fermented biomass and the brine and kelp-slurry routes for iodine. GT8 alone retains its original alternatives.

Six polymer overrides moved out of `MiscRecipe`. The three monomer routes use circuit 1. Core applies the 600 K and 700 K contact requirements declared by the three early resin routes. The two ruby rods are reusable. Titanium tetrachloride is consumed in bulk charges. Five industrial recipes require a cleanroom. The [catalog fixture](../../core/src/gameTest/java/dev/gtoceum/core/ChemistryCatalogTest.java) checks the gates on the installed recipes, including large reactor copies.

The [platinum group](../../mods/gregtech-chemistry/README.md#processing-platinum-group-metals) has 42 routes from 52 source definitions. Chemistry keeps the industrial yields for ten overlaps. Six complementary GT8 routes remain, including the hydrochloric acid palladium route under `palladium_from_hydrochloric_acid`. Its automatic copy now coexists with `raw_palladium_separation` in the Large Chemical Reactor. Each uses its own reagents. One six-dust rhodium precipitate batch feeds one finishing pass, returning two ammonium chloride. The osmium and ruthenium reductions each require eight buckets of reagent and yield four buckets of water.

For acetic acid from methanol and carbon monoxide, set circuit **3** in either reactor. This replaces the pack’s old circuit 5 setting. Without a circuit a short supply of oxalic acid ingredients cannot divert these fluids into acetic acid.

Three oxalic acid routes now balance their water and oxygen and reuse vanadium pentoxide. The cerium wash takes 750 mB of hydrochloric acid alongside 750 mB of hydrofluoric acid. Eight chloride dusts precipitate 20 cerium oxalate dusts, enough for one roast. Precipitation returns all 6,000 mB of hydrochloric acid spent on those eight washes.

[Naquadah refining](../../mods/gregtech-chemistry/README.md#refining-naquadah) shares four reductions between the Electric Blast Furnace and Reaction Furnace. Core keeps the two [neutron activator recipes](../../core/src/main/java/dev/gtoceum/core/data/recipe/processing/NaquadahProcess.java). Only standalone Chemistry loads GT8's direct split and two centrifuge shortcuts. Both catalogs distinguish full sulfate recovery in the caesium bath from the tiny dusts in the secondary liquor. The enriched waste tower still supplies 100 mB of that liquor.

Of the 59 [electrolyzer routes](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/ElectrolysisReactions.java), 17 regenerate [resins](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/ResinColumn.java). Sand and bone meal need vanilla items. Sphalerite keeps a 7.5% gallium roll. Core supplies the registered keys for trinium compound and raw aluminum once. These two balanced equations are part of the 236 pack-specific routes added to 1,338 common ones. All entries use the same validation and lookup rules, including the two Electrolyzer input slots, one fluid inlet and six outputs of each kind. The separate 50,000 mB water collection recipe for 1,000 mB salt water stays in the industrial [Evaporation loader](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/recipe/Evaporation.java). The catalog cannot infer a salt source from pure water.

Core supplies Amprosium for the neutronate powder, reusable reinforced foil support, cosmic dust dispersant, nanotube bath, Neutronium boule and uranium activation. The native Mixer pass uses the same catalog as the deposition machine. Substituting GT8's Neutronium registry entry creates a circular dependency on the 17,690 K blast furnace. Standalone Chemistry uses Neutronium for the powder and support plate.

[Titanium processing](../../mods/gregtech-chemistry/README.md#processing-titanium) now takes all three rutile dusts from the ilmenite roast for one bucket of titanium tetrachloride. The roast releases carbon monoxide. The final furnace requires 200 K above titanium's registered blast temperature and delivers a hot ingot. The [net balance test](../../mods/gregtech-chemistry/src/test/java/cc/aoii/chemistry/reaction/MetallurgyReactionsTest.java) includes magnesium recovery, brine, sodium hydroxide and paired electrodes. GT8 keeps its built-in yields when Chemistry is absent.

[Paired electrochemistry](production.md#electrochemistry) uses 12 formula-based [electrodes](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/ElectrodeReactions.java) and nine custom workpieces. Three of the latter require Core. The addon templates admit 22 distinct pairs and 30 choices of pair and membrane. Every combination checks transferred charge and remaining ions. The 16 choices with two formula-based electrodes also check the complete material balance. Core supplies additional carbon fiber treatments, flower processing, optional animium and generated rotor coatings.

[Crystal recovery](../../mods/gregtech-chemistry/README.md#recovering-water-and-crystals) uses transportable GT8 slurries. The Evaporator collects distilled water and the Filter Press returns mother liquor at its original grade. Mixer circuit 8 and the press also recover ordinary calcium carbonate and a sodium solution. The Centrifuge returns ordinary water and the Dehydrator discards it. [Measured runs](../../mods/gregtech-chemistry/src/test/java/cc/aoii/chemistry/reaction/ProductionLineTest.java) compare one fresh bucket per repeat, including the first charge needed to seed the loop.

The [converter](../../scripts/port/chemistry.py) checks 409 source IDs across 13 files and retires 26 of the 36 process loaders in full. The [route audit](../progression/routes.md) compares actual pre- and post-reload recipes, including their machine settings and parent copies. The former Core overrides for calcium hydroxide, calcite from quicklime and soda ash from carbon dioxide use native circuits 1, 1 and 2 respectively. [Formic acid](../../mods/gregtech-chemistry/README.md#making-formic-acid) keeps the pack's circuit 1 formate route in both Chemistry installations. The old water and CO₂ alternative could consume the remaining fluids in an unlocked Solvay line. The industrial cooling group owns the six gas and atmospheric jobs and the nine former Core freezer recipes. The pack still supplies the specialist inputs. With Chemistry installed, hydrogen, nitrogen and oxygen require their high-pressure grades. GT8 alone retains its own cooling rules.

GT8 derives 480 large reactor copies and 265 distillery cuts. A cut retains the selected fluid and any solid at the native scale. GT8 preserves the exact probability of carbon dust on each of the 14 petroleum towers with a chance output. The [catalog check](../../core/src/gameTest/java/dev/gtoceum/core/ChemistryCatalogTest.java) expects 2,509 recipes from the named catalog, 34 engraving options, 21 electrode templates and both [heat recovery cycles](production.md#energy-and-heat-exchange) in the pack after replacement. The reload test checks each entry on both sides of a reload by ID, by its input stacks in GT8's machine index and by its viewer category. The [chemistry_reactions GameTest](../../core/src/gameTest/java/dev/gtoceum/core/ChemistryReactionTest.java) also runs both carbonate directions, checks each compact compressor tier and transfers an actual batch from the Evaporator to the press. Its sludge test blocks the water outlet and verifies a single delivery of rutile and water after recovery.

[LargeReactorTest](../../core/src/gameTest/java/dev/gtoceum/core/LargeReactorTest.java) forms an MV
steel reactor, checks coil heating on polyethylene, blocks a bulk shortcut, runs four magnesite
charges, fills a gas outlet and restores a paid PTFE job after partial relining. All 59 steel
routes use the existing GT8 copies. No extra recipes are registered for the alternate shell.

[Chemical Reactor crafts](../../mods/gregtech-chemistry/README.md#building-chemical-reactors) use one circuit by hand or two circuits per four machines in the Assembler. Both spend one hull, motor, rotor, cable and glass block or pipe per reactor. The [craft check](../../core/src/gameTest/java/dev/gtoceum/core/ChemistryCraftTest.java) covers the enabled tiers including Core's ULV machine, the recycling credit and the cost of recovering circuits through dismantling. Manufacturing these machines is separate from the reaction count.

## Recipe types

Core registers 151 recipe types under `gtoceum_core`. These include 147 ported processes and three internal jobs for encapsulation, extraction and data export. The atmospheric condenser and large water intake station share one hidden type, `water_collection`. The ported processes keep slots, EU direction, sounds, defaults, recipe viewer visibility and research slots. 104 recipe types use 101 original progress bars. The other visible types keep GregTech Modern 8's specialised bars, including its circular mixer and bath.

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
- **Gases:** large gas collectors need the record of the exact dimension. The World Data Scanner records the vanilla dimensions on the spot. Planetary gases use the dimensions of Stellaris and Far Orbits, and Damascus steel the Pelara Mirror. The Otherside is not available.
- **Pelara scrubbing** uses circuit 7. In the extractor, circuit 1 gives liquid sunshine from glowstone or a sapling from rubber leaves, and circuit 2 raw rubber from 16 leaves. Circuit 1 also selects light concrete cobblestone and the H8N4C2O4 rocket fuel mixture.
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
| Bending | Circuit 1 makes foil and circuit 3 curved plates. Plates and foil stay with the Bending Machine, where GTOCore uses its [Rolling and Cluster Mills](machines.md#machines-without-a-use). |
| AE2 | The Matter Condenser has glass and iron the other way round, so that the tier 1 tank of Stellaris stays craftable. |
| Drawers | The recipe only takes empty containers, so nothing inside is lost. |

Vanilla, food and ore recipes stay unless a replacement or a gate needs a change.

## Recipes made from other data

**Scanner and copier.** The Scanner writes a program for each of 108 solid elements, 16 fluid samples and the printable components. It uses up a blank disc and the sample: a dust or a bucket. The Element Copier keeps the disc and takes 1 mB of UU-Matter and one tick per unit of mass at UXV.

**3D printer.** It takes eight disposable tool molds and 72 mB of a molten material that has the tool. It makes as many tools as the durability of the material pays for. The mold stays inside.

**Disassembly.** Core derives it from the finished recipes of assembler, assembly line, circuit line and laser welder after each reload. A job must have one product, no chances and no second recipe for the same product. Put in the full batch without custom components. The machine gives back the certain items, universal circuits for circuit tags and clear fluids, but no molds. The survival audit ignores salvage, so it never counts as a first source.

## Checks

`verify-pack` fails on recipes that GregTech's lookup rejects and on recipes with more inputs than their type has. The survival audit resolves every GregTech ingredient and rejects empty ones and exact duplicates with the same machine, ingredients and circuit. It cannot find a recipe whose inputs are part of another's.
