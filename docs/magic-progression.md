# Magic progression baseline

Botania Revived 3.0.8, Extra Botany Revived 1.0.4 and Masterful Botany 1.0.3 are installed in the staged pack. See the [version and recipe checks](forks/botania.md). The survival audit models the ingredients and stations for native rituals, boss fights, mana generation and elven trade; it does not play them. The dedicated server check enters and leaves Alfheim. “Missing” means no demonstrated route in the audit, not necessarily that the item cannot be obtained in game.

## Mana and Source infrastructure

GregTech's `gtceu:mana` recipe capability uses signed 64-bit rates: `MANAt(n)` consumes `n` mana per tick for positive `n`, and produces `-n` for negative `n`. The amount is clamped to Botania's `int` range only at the Botania capability boundary. Voltage overclocking is disabled for `MANAt` recipes so a faster machine cannot reduce the total mana consumed or produced per operation. Parallel recipes still scale the rate, and the amount available on the input side and the space on the output side bound the parallel count. Source hatches use the same recipe capability at 1 Source per mana; there is no separate GT Source balance.

- A Botania mana input hatch accepts bursts and can receive mana from a dominant spark. Use a normal spark on the donor pool. The input hatch advertises **zero withdrawable mana** to Botania: sparks credit their destination based on this value without checking how much the donor actually lost. Recipe logic still sees the full buffer. Only outputs are registered as Botania pools, so functional flowers do not bind to a nearby input hatch or absorber. An output hatch can supply sparks and pushes mana into an adjacent pool or input in front of it.
- Source hatches expose Ars Nouveau's `ISourceCap`. Source jars and relays can feed the input; the output supplies Source and pushes to an adjacent Source receiver in front of it. These are one-way recipe hatches, not automatically balanced tanks.
- The ULV–HV Mana Generator accepts EU away from its front and converts 1 EU into 1 mana. The LV/MV Primitive Magic Energy absorber is the reverse route. It starts disabled, can be toggled with a soft mallet, and needs an End Crystal above it (place the crystal on obsidian directly above the absorber). It outputs EU from the front. Missing fuel or a full output stalls conversion rather than causing an explosion.

Start with a tier-matched GT hull, then use bronze at ULV, Manasteel at LV or Terrasteel at MV to make the Mana Machine Hull. Combine it with Endoflames to make a Mana Generator, or with a native Mana Pool or Spreader and the corresponding GT fluid hatch to make a Mana Hatch. LV and MV Source Hatches upgrade those Mana Hatches with Source Jars and Gems; the audit follows natural archwood and the native Imbuement Chamber to obtain these ingredients. The LV Primitive Magic Energy recipe uses a Thermal Generator, Mana Runes, Managlass and Bounce Lenses. Only LV and MV absorbers exist by design; there is no HV absorber. The MV absorber needs a Mana Bomb made with Gaia Spirits. The HV Mana Generator and hatches still need Elementium. The no-grant audit now reaches both gates through the Guardian and native elven trade; neither requires travel to Alfheim.

The Mana Machine Hull intentionally follows the reference's `HullMachine`: it is a crafting component with ordinary one-amp EU passthrough. The mana part-ability marker does not move mana; use Mana Input/Output Hatches for mana I/O.

For direct conversion, craft the LV **Mana-to-Source Converter** from a Mana Hull, Mana Input Hatch, Source Output Hatch, Source Gem and Source Jar. Feed it with a Mana Spreader or dominant spark and face its output towards a Source Jar. It converts up to 32 mana/t at 1:1, needs no additional EU and retains the balance when the jar is full. It does not convert Source back into mana.

`verify-pack mana_ports` covers native Botania sparks, Mana Pools, Ars Source Jars, the Mana-to-Source Converter and a block-entity save/load of a charged hatch; `verify-pack mana_conversion` checks the pool → native Mana Spreader → absorber → generator → pool round trip. Run these against the staged pack, since standalone core omits the two magic mods.

**Absorber measurement:** the staged LV test uses a native 160-mana burst to verify the full mana → EU → mana round trip. With the generator disconnected, a separate 160-mana charge yields exactly **160 EU** in the absorber, and removing the crystal stops conversion immediately. The absorber searches for crystals at most once every 20 ticks while it can convert. The 1:1 ratio is intentional: the Mana Generator spends 1 EU per mana, so matching it in the reverse direction prevents the loop from producing extra energy.

## Laureril and Well of Wisdom

1. **Collect Well of Wisdom water.** Infuse a Horn of the Grass into an empty Gjallar Horn, fill it in a mana-fed Yggdrasil Branch, then extract 250 mB per horn in an LV Extractor. The Extractor returns the empty horn.
2. **Build the Mana Infuser.** Craft the controller in an MV Assembler; use Manasteel Casings for the compact 3×3×3 structure. Use an MV Mana Input Hatch fed by a Botania pool and spark, an output bus and enough input buses for seventeen stacks (two MV buses suffice). These magic multiblocks consume mana through the hatch, not EU directly.
3. **Make the infusion ingredients.** The Infuser makes Infused Gold, Original Bronze, Livingclay, Runerock and Thaumium. The Runerock batch consumes Livingrock and the sixteen standard Botania runes; cut the resulting blocks into plates in a GT Cutter. Use a GT Mixer to make both dusts, an Arc Furnace for Livingsteel, and a furnace for White Wax. Thaumium needs Livingsteel, Original Bronze, a Source Gem and Ars Manipulation Essence. Herbs comes from the [Alchemy Cauldron](#alchemy-and-phantomic-electrolyte-buffer) at 1,200 K, as in GTOCore: Terrasteel, the four elemental crystal dusts, Cycle of Blossoms Solvent and a Manipulation Essence. The Infuser also reuses the existing GT Frozen Pearl to automate Mana Pearls alongside the native Mana Pool recipe.
4. **Infuse and turn the ingot.** Assemble the Large Perfusion Device and build its compact structure with Source Stone Casings. Set the input circuit to **5** and supply a Runerock plate, Thaumium, White Wax, Infused Gold and Herbs. It spends **400 mana/t for 25 ticks** to make one Laureril ingot. Turn it into a rod in a GregTech Lathe. This supplies the Gravity Bending Device's Laureril requirement; the rest of that assembly's UIV progression is unchanged.

**Deliberate deviations from GTOCore-Main `a5e871ef`:**

- **Laureril is GT-only.** There is no native Ars Enchanting Apparatus recipe for it. Other native magic recipes are not replaced by this route.
- **Both controllers intentionally use compact 3×3×3 structures and cheaper MV Assembler recipes.** The Mana Infuser does not require the reference's 288 mB of mana fluid or 32 mana/t (`MagicRecipesA:847`). The Large Perfusion Device uses four MV circuits, four Source Gem Blocks, two Imbuement Chambers, two Arcane Cores and one Enchanting Apparatus. It does not require the reference's four IV circuits, four HV field generators, larger Ars component stacks, Ars foci, or 64 mana/t (`:971`). This keeps the first mana machines craftable before a mana-capable assembler.
- **Precursor automation is adapted, not a parity port.** Thaumium retains the Terra Plate's inputs and cost but runs in the Mana Infuser. The current Livingclay automation yields one dust per Dirt, not a full nine-dust block like the reference Pure Daisy route. White Wax and Livingsteel dust use the LV Mixer instead of the reference crafting table recipes. These are intentional for this route; don't use their yields or machine requirements as upstream parity checks.

`verify-pack laureril_infusion` forms the real Large Perfusion Device, verifies that 399 mana cannot start it, and checks the per-tick debit and the exact 10,000 mana total. `survival.py --check --json` verifies the ingot, rod, and water routes without diagnostic grants.

Neither compact magic controller accepts the Overclock or Acceleration Hatch. Before enabling either hatch on a mana-capable controller, guard `OverclockPartMachine` and `AccelerateHatchPartMachine` with `ManaRecipeCapability.hasTickMana`, as in `ProductionModifiers`, so changing duration cannot change the integral tick-mana cost or yield.

## AE2 mana storage and processing

- Craft a **Mana Storage Cell** (1k–256k) with the matching AE2 storage component, Mana Powder, glass, redstone and iron. Mana is a single AE2 key, `gtoceum_core:mana`, at 500 mana per byte. The 1k cell holds 511,500 mana after its one byte of type overhead. It does not store Source or items.
- An ME Import Bus can drain a native Botania Mana Pool or a GT Mana Output Hatch; an Export Bus can fill a pool or a GT Mana Input Hatch. To set a filter or stock slot, hold a Mana Tablet on the cursor and **right-click** the slot to select its Mana contents instead of the tablet item. A charged tablet also supplies the starting amount for interface stock or a processing pattern; adjust the amount as needed. JEI lists Mana as a separate ghost ingredient. A Storage Bus on a pool makes its existing balance available without copying it to a cell. If two Storage Buses on one grid face the same pool or hatch, only one active face whose partition allows Mana mounts it. A Storage Bus that excludes Mana does not block other faces or the import/export buses. If both readable and write-only faces allow Mana, the readable face wins; a lone write-only face can still accept deposits. Use either a Storage Bus or an Import/Export Bus to exchange mana with that block on the same grid, not both.
- A standard or tiered ME Interface (block or part) accepts Botania mana into its slots, then forwards unconfigured stock to the grid. Configure Mana stock to let an adjacent Botania Mana Spreader draw from the interface. A GT Mana Output Hatch facing the interface can also fill it directly.
- A **Mana P2P Tunnel** (attune a tunnel with a mana item) carries mana from its input to all outputs that have room, in even shares. An output also gives access to a pool at the input.
- The **Fluix Mana Pool** is a Fabulous Pool that the ME Mana Interface is built from.
- The **ME Mana Interface** holds mana like a Super Mana Tank and offers it to its ME network as Mana and, with Ars Nouveau, as Source, one for one. Both show the same store. GTO uses a wireless mana network of the team instead, which this pack does not have.
- An AE2 **processing** pattern can use the Mana key as an input. A Pattern Provider facing a GT Mana Input Hatch can dispatch that input from the cell. Supply other ingredients to the machine separately; the mana hatch itself only accepts mana. This is not a shapeless/crafting-table pattern and does not grant free mana to AE2.
- The existing **Acceleration Card (V)** uses four ordinary Acceleration Cards and a UEV circuit, as in the reference. It does not consume mana. The no-grant route uses the **Bioware Mainframe** as its UEV circuit (or packs it into a UEV Universal Circuit). Its Circuit Assembly Line needs Fluxed Electrum, made with Astral Silver; the Well of Wisdom water extraction added in `cc607f6c` unlocks that Astral Silver. Laureril and ME mana storage are not prerequisites for the card.

## Elven trade and the first Gaia spirits

Open the native gateway with a Wand of the Forest, two Natura Pylons and mana pools. Trade through the gate for Elementium, Dragonstone and Pixie Dust. Throwing items through the gate does not take the player to Alfheim or bypass its [entry checks](#entering-alfheim). Extra Botany's pedestal smashes Gilded Potatoes and Spirit Fuel; Nightmare Fuel left on a pedestal turns into Spirit Fuel after 6,000 daytime ticks. Native recipes remain intact.

### Industrial Altar automation

After native elven trade and Runerock production, craft the Industrial Altar in an HV Assembler. Its compact Manasteel structure uses an MV Mana Input Hatch and GT item buses; it accepts neither acceleration nor overclock hatches. The controller keeps the HV mana hull, MV field generators and native altar, apothecary and brewery from the reference, but uses Elementium ingots in place of gears and molten Elementium and does not need a mana-capable assembler. The reference batch recipes use circuit **1**: Gilded Potato consumes 16 mana/t; Photonium and Shadowium consume **84 mana/t for 300 ticks** and produce eight ingots. These are parallel to the native routes, not replacements.

## Source Energy Catalyst Crystal

1. Enter the **Ancient World** through the Ancient Reactor and look for the Anima Tree Leyline in newly generated chunks. Its stone and deepslate dike contains Origin Core Crystal, Star Blood Crystal, Soul Jade Crystal and Remnant Spirit Stone. The deposit ports `GTOOres.ANIMA_TREE_LEYLINE` for the Ancient World only; it does not require Alfheim travel. The dedicated world check found all four ores in generated terrain.
2. Crush and wash the ores in a Chemical Bath using **1,000 mB of Well of Wisdom water per ore**. The bath's special byproducts have a 50% base chance: Origin Core Crystal gives Source Spirit Debris and Star Blood Crystal gives Star Debris Sand. Macerate the purified Origin Core Crystal and process its pure dust in an Electromagnetic Separator for Holy Root Mycelium (10% base chance). Repeat batches for the byproducts; Modern does not add the reference's voltage-based chance boost.
3. Use the **Wood Distillation** multiblock (ZPM controller) on Ars archwood. A batch of 16 yields 64 mB of gaseous mana. Circuits 4, 5 and 6 choose nitrogen, steam and water respectively; reserve enough output tanks for the coproducts. A Vacuum Freezer liquefies **100,000 mB gas → 1,000 mB liquid** (one EV input hatch can hold the full charge). These are GT fluids used as reagents, separate from Botania mana, Ars Source and EU.
4. For the Mana Crystal, use the normal GT white-lens Laser Engraver upgrades on native Mana Diamonds and Source Gems. Autoclave one exquisite gem of each with 500 mB liquid mana for 64 Mana Crystal Seeds. The Crystallization Chamber uses a seed and 500 mB Well of Wisdom water to make a Mana Crystal; it needs 3,200 K coils (Nichrome or better).
5. In a Mixer, make **Source Energy Extract** from Origin Core Crystal dust, Star Debris Sand, Well of Wisdom water and liquid mana. A separate Mixer recipe uses Origin Core Crystal dust, Source Spirit Debris, a Mana Crystal and Well of Wisdom water for the **Origin Core Energy Body**. An EV Autoclave combines that body with Holy Root Mycelium and 300 mB extract into the **embryo**. The MV Dehydrator uses the embryo, 500 mB Well of Wisdom water and 500 mB liquid mana for one **Source Energy Catalyst Crystal**. The shard recycling routes run in the [leyline refining line](#larger-mana-machines).

## Alchemy and Phantomic Electrolyte Buffer

1. Trade **four Floral Fertilizer for sixteen Colorful Mystical Flowers** through the native elven gateway. This is the GTOCore trade in Botania Revived's recipe format and does not require traveling to Alfheim. Use ordinary elven materials to craft Bifrost and the shimmering blocks, then mill them to dust in GregTech.
2. Craft the **Alchemy Cauldron** from steel plates, steel rods and a vanilla Cauldron. The compact Manasteel structure has a dedicated Heat Hatch, an input bus, fluid input/output hatches and a Mana Input Hatch. Add an output bus for the item recipes. For the 500 K solvent jobs, a regular Heat Hatch with one bucket of lava suffices. Use an **Advanced Heat Hatch** for the 1,200 K jobs; lava supplies 1,300 K. The heat bath is not a recipe reagent. Use separate import tanks for the liquid reagents and separate output tanks for the two possible buffer-recipe products.
3. Combine Colorful Mystical Flower and water into **Fractal Petal Solvent**, then mix that solvent with more flowers, Runerock, Dragonstone, Shimmerwood, Shimmerrock, Bifrost and ethanol to make **Cycle of Blossoms Solvent**. This port uses the fully tuned yields: 1,000 mB Cycle of Blossoms Solvent plus 250 mB recovered Fractal Petal Solvent. It does not reproduce the upstream parameter-tuning mechanic.
4. Make **Animium** from an Extra Botany Spirit Fragment, XP Juice and Well of Wisdom water. Use EDTA dust, four Phantom Membranes, 500 mB Cycle of Blossoms Solvent and up to 1,000 mB Animium for the **Phantomic Electrolyte Buffer** batch. It runs at **32 mana/t for 600 ticks** (19,200 mana); the base rolls are 50% for 300 mB buffer, 5% for 50 mB Ethylenediamine and 5% to consume Animium. No voltage-based chance boost or acceleration hatch applies. The Gaia Solvent variant is not part of this route.

5. Mine the **elemental crystal dikes** in the Overworld between Y −60 and 20; Perditio Crystal surface rocks mark them. One dike holds Perditio, Salamander and Undine Crystal, the other Perditio, Gnome and Sylph Crystal. They replace both stone and deepslate. They also generate in [Alfheim](#entering-alfheim). GTOCore places them in the Otherside too, which has no matching ore variants in this pack. GregTech Modern's own Overworld veins are unchanged.
6. The Cauldron ports every GTOCore recipe that a lava bath can heat (1,300 K at most):
   - **Elemental conversions** at 400 K turn one dust each of any four crystals, Perditio included, into the fifth (circuits 21–25). Three dusts each of three crystals with Well of Wisdom water make one each of the other two elements (circuits 26–28).
   - **Elemental gases**: eight crystal dusts and 1,000 mB of Fractal Petal Solvent make 576 mB of that element's gas at 650 K. Cycle of Blossoms Solvent at 800 K doubles the gas. Circuits 1–4 and 6–9 pick the element; 5 and 10 make Aether from Perditio.
   - **Gaia Solvent** from tiny Gaia dust and Fractal Petal Solvent at 800 K. The **Gaia Solvent buffer** batch uses 16 EDTA dust, 64 Phantom Membranes and 500 mB Gaia Solvent for a fixed 4,500 mB buffer and 50 mB Ethylenediamine at 1,200 K. It keeps 40,000 mB Animium in the tank, consuming it at a 0.01% chance.
   - **Final Purifier** from the four leyline crystal dusts and Well of Wisdom water at 1,200 K.
   - With Ars Nouveau: **Wilden Essence** at 1,200 K from Source Gem dust, Sourceberry Bushes and one Wilden horn, spike and wing. Sourceberry patches grow in taiga, and each Wilden Den's Hunter, Stalker or Guardian drops one of the parts. **Blaze Rods** from wood rods, Blaze dust and Salamander gas at 400 K, with a reusable Fire Essence.
   - With Botania and Ars Nouveau: the reference **Herbs** ingot at 1,200 K. With Masterful Botany: an **Eye of Ender** from a Frozen Pearl, a Muspelheim Rune and 8,000 mB Salamander gas at 800 K.

   Outputs that GTOCore's parameter tuning raises use their fully tuned yields. Star Stone dust gives a fast Cycle of Blossoms Solvent, and Soul Jade infiltration now has the dust its refining line purifies.

Both no-grant audits now reach the buffer, the existing superconducting-ion electrolyte synthesis and flow-cell charge/discharge recipes, and all 25 lava-heated Cauldron jobs above.

## Glass lenses

Macerate native Managlass or Alfglass, compress the dust into plates (or cut the blocks), then turn a plate into a lens in a GregTech **Lathe** (1,200 ticks at 120 EU/t, with a small pile of dust). This follows GTOCore, which lathes these gem-less glasses; GregTech's own lens recipes still cover gem materials. Bifrost lenses use the same route. The Elf Glass Lens unlocks the Diamond Crystal Circuit engraving in both no-grant audits. Runerock Nanites also need the [leyline catalysts](#leyline-catalysts-and-runerock-nanites).

## Leyline catalysts and Runerock Nanites

These chains use the [leyline ores](#source-energy-catalyst-crystal), their bath and separator byproducts, Mana Crystals, Well of Wisdom water and liquid mana.

1. **Star Vein Catalyst.** A Reaction Furnace makes Star Vein Base at 3,800 K and Star Vein Fusion at 4,200 K. A Digestion Tank turns the base and Vein Blood Mucus into Star Vein Active at 4,200 K. An IV Chemical Reactor combines Active, Fusion and a Mana Crystal into the precursor. A Mixer then adds a Mana Crystal, 300 mB Well of Wisdom water and 500 mB liquid mana for 1,600 mB Star Vein Catalyst. GregTech Mixers now have a third fluid tank for this recipe.
2. **Soul Thought Catalyst Core.** The Lightning Rod (Arc Generator) makes Soul Thought Harmony from Soul Jade Crystal dust and Bone Ash Granule. Autoclave Soul Jade Crystal dust and Soul Shadow Dust into Soul Thought Condensate. Alloy it with Consciousness Thread into an Anchored Soul Core. An Arc Furnace and Soul Thought Harmony make the embryo, and an Isostatic Press with Star Debris Sand, Well of Wisdom water and liquid mana makes the core.
3. **Remnant Erosion Catalyst Embryo.** The Microorganism Master (Incubator) makes Remnant Erosion Activate from Remnant Spirit Stone dust, Source Spirit Debris and a Mana Crystal. Mix Remnant Spirit Stone dust, Bone Ash Granule and Well of Wisdom water into a Remnant Energy Adsorber. An EV Chemical Reactor adds Spirit Bone Fragment, Activate, Well of Wisdom water and liquid mana to make the embryo.

With the Mana Glass Lens, Source Energy Catalyst Crystals and Phantomic Electrolyte Buffer, both no-grant audits now reach `nano_forge/runerock_nanites`. The shard, waste-fluid and inactive-dust recycling recipes came with the [leyline refining line](#larger-mana-machines), which produces their inputs. The upstream Arc Generator recipe keeps its duplicate name, `star_vein_fusion`; its recipe type keeps the ID distinct.

## Ego, Orichalcos and Aerialite

Both are native Extra Botany ingots that GregTech then processes into plates and fluids. The audit models these encounters and world actions; it does not play them.

1. **Ego.** Charge an Extra Botany Nature Orb (Terrasteel, Dragonstone and a Mana Pearl) on a Pedestal surrounded by four Natura Pylons; this tier charges 4 energy per tick. Sneak-use the orb with 200,000 energy on the beacon of a Gaia ritual arena. Ego has 600 health per player and 20 armor, and drops loot only when defeated in its last stage. Its Pandora's Box always contains a **Hero Medal**.
2. **Orichalcos.** The native Runic Altar combines the Hero Medal, Mashed Gilded Potato, two Gaia ingots and four Gaia Spirits (150,000 mana). This keeps Orichalcos behind the Guardian and Ego.
3. **Aerialite.** Use a glass bottle in the End, away from dragon's breath, to collect Ender Air. The native Terrestrial Agglomeration Plate combines it with Dragonstone and a Phantom Membrane (500,000 mana).

Both no-grant audits now reach Orichalcos plates and fluid and Aerialite plates.

## Gaiasteel

Gaiasteel is GTOCore's own alloy. Its first ingots come from the native **Terrestrial Agglomeration Plate**: the nine Masterful Botany realm runes, three Alfsteel ingots and three Runerock ingots make three Gaiasteel for 2,500,000 mana. This is the one GTOCore-only material with a native recipe, by decision, so that the Mana Condenser has its non-consumed Gaiasteel catalyst fluid. GregTech then makes the plates, gears and fluid. Gaia ingots still need Gaia Spirits from the Guardian.

Both no-grant audits now reach Gaiasteel and its GregTech forms. They also reach Flowing Ciphers, which needs molten metal in an Advanced Heat Hatch and the Rune Tablet of Fimbultyr. The hard-mode Guardian of Gaia drops that tablet for a player who has drunk from the Gjallar Horn. One magic job remains: nothing makes Fibrillation Magebloom carbon fiber in GTOCore either, and nothing uses the mesh that its generated Loom recipe makes.

## Mana Condenser

Shape an EV or IV **Mana Machine Hull** from a GT hull with Alfsteel or Gaiasteel plates and rods, as for the lower tiers. LuV and ZPM hulls use Orichalcos and Naquadah. Assemble the condenser from the IV hull in an HV GT Assembler, with 288 mB of molten Gaiasteel; the native Gaiasteel ingots supply it. The Assembler spends 480 EU/t in place of GTOCore's 128 mana/t; the Elementium Casings likewise cost 16 EU/t instead of 16 mana/t.

The condenser keeps GTOCore's full structure. Its root uses Manasteel and Elementium Casings, Elf Glass, glimmering Livingwood and Dreamwood, Natura and Mana Pylons, a Petal Apothecary, Livingrock, Lapis, a Corporea Index, a Runic Altar and a Terrestrial Agglomeration Plate. Two forms attach behind the controller. The **standard form** works in every dimension except Alfheim. The **Alfheim form** adds Gaiasteel Casings, Bifrost, Shimmerrock, gold, Alfsteel blocks and pylons and Masterful Botany's Mana Infuser, and it works only in Masterful Botany's Alfheim. A condenser with the wrong form, or none, forms but rejects every recipe. The standard form takes up to 16 Mana Input Hatches and the Alfheim form up to 32. Each also takes a Parallel Hatch. Mana recipes do not overclock.

The condenser runs GTOCore's recipes. Terrasteel, Alfsteel, Gaiasteel, Gaia, Aerialite and Thaumium each need their own molten metal as a catalyst that is not consumed. Gaiasteel makes nine ingots from twice the native plate's runes, Alfsteel and Runerock. Gaia ingots still need Life Essence from the Guardian. The other recipes make Nether Stars, the Universe, two superconductor wires and seven End Remastered eyes. The Cold Eye recipe needs Ad Astra's ice shard, which has no counterpart here, so that eye comes only from End Remastered loot. Both no-grant audits reach the controller and all seventeen jobs in the standard form. The staged GameTest forms the standard form, runs an Aerialite batch for exactly 51,200 mana and keeps the 144 mB catalyst.

## Larger mana machines

GregTech Assemblers can craft the controllers, casings and hatches at one EU per mana. The [Mana Beam Assembler](#mana-beam-assembler) also runs eligible mana recipes directly from Botania pools.

- The **Mana Alloy Blast Smelter** runs Alloy Blast Smelter recipes on EU in half the time, up to 16 in parallel. It also uses 2^(machine tier) mana per tick. After every minute of work it asks for one basic rune by redstone signal (1 Water, 2 Fire, 3 Air, 4 Earth, 5 Spring, 6 Summer, 7 Autumn, 8 Winter). Each rune not supplied within ten seconds multiplies mana use by four until one is.
- The **Rune Engraving Chamber** copies any of the sixteen Botania runes or nine realm runes: one Livingrock, Animium and Well of Wisdom water make nine, and the original is not consumed.
- The **Large Alchemical Device** runs every Alchemy Cauldron recipe without outside heat and takes a Parallel Hatch. It needs 40% of the time, or 1% with its extension module, and the same total mana: the mana of each tick rises as the recipe shortens, rounded up. Upstream keeps the mana per tick, which would make the recipes cheaper. The extension's Transmutation Catalyst needs Philosopher's Stones from the [Hero Medal trades](#elven-portal-station-and-elf-exchange).
- **Mana Distributors** supply the nearest mana hatches and stations in loaded chunks from their own Mana Input or Extract Hatches: 16 within 32 blocks, or 64 within 128. GTOLib's distributor is private, so this one follows its tooltips.
- A **Mana Extract Hatch** (LV–LuV recipes) draws mana or Source from the pool, jar or tank in front of it, up to four times its tier's voltage each tick. The **Super Mana Tank** stores a 64-bit amount, keeps it as an item, accepts Botania mana and Source, and fills the mana and Source users around it.
- Single-block **stations** run the Pure Daisy, Mana Pool, Petal Apothecary, Runic Altar, Terrestrial Agglomeration Plate, Pedestal, Imbuement Chamber and Enchanting Apparatus recipes on mana alone. They do not overclock. The native blocks keep their own recipes, and the GregTech ones are parallel routes at GTOCore's costs. The [Elven Portal Station](#elven-portal-station-and-elf-exchange) trades with the elves.
- The **Mana Greenhouse** runs GregTech Greenhouse recipes on mana, 1 mana for each EU. More and higher-tier mana hatches shorten the recipe at the same total cost. It holds no EU, so nothing can be drawn back out.
- The **Mana Garden** makes eight times a generating flower's native mana for 120 EU/t. It takes a Parallel Hatch and does not overclock. These are GTOCore's numbers, kept by decision. Some recipes return more than their EU: 1,000 mB of lava makes 144,000 mana for 108,000 EU, and a cake 56,000 mana for 8,400 EU. Every recipe burns an item or fluid, and only the LV and MV absorbers turn mana back into EU, at 32 and 128 EU/t. Its Endoflames burn every boiler fuel at 12 mana/t, for less mana than the EU they cost.
- The **Celestial Condenser** gathers sunlight by day, moonlight by night, void flux in the End and starlight in orbit under an open sky. It is twice as fast in Alfheim and four times as fast in orbit. It spends the light on Astral Silver, Helio Coal, Ender Diamond, Nether Stars, the Solaris Lens, Cruptix dust and [Star Stone](#resonance). Upstream also charges Mana Tablets in it; that would make mana from nothing, so it is left out.

An Advanced Heat Hatch takes any fluid's own temperature up to 3,600 K. Molten metals therefore heat the Cauldron recipes between 1,400 K and 2,400 K, and the Mana Heater is not needed.

The Mana Infuser matches the Mana Pool Station for coal and blaze rod duplication at 2,100 and 2,000 mana respectively. Other Mana Infuser and Industrial Altar batches can cost more or less mana than the native block for the same item. The 1:1 rule covers conversions between mana, Source and EU.

The leyline refining line now runs its simple and standard branches, with the catalyst recycling recipes. Its coarse grinding needs an electric crusher, so GTOCore's **Large Crusher** is ported with GregTech's ordinary parallel and overclocking rules. The boost branch runs through the [Resonance Flower](#resonance) and makes 32 Flawless gems from one refined ore.

## Resonance

GTOCore's top tier of magic, with its recipes and structures.

- **Star Stone** comes in twelve grades. The Celestial Condenser makes the first from Shimmerrock and raises each to the next. Grades I to VII take light of any kind, VIII to XII take starlight, which is gathered only in orbit. Every grade crushes into the same dust.
- The **Primordial Reconstructor** works on Apotheosis equipment. A programmed circuit chooses one of 14 modes: take equipment apart, as books, canvases or essences (1–4), write and merge enchanted books (5–6), write affixes on an Affix Canvas (7), purify or crush gems (8–9), and enchant, engrave, raise the rarity, add a socket or insert gems (10–14). Books merge and essences write up to level 16, whatever an enchantment's usual limit, apart from enchantments with a single level, which essences write only once. Any item takes up to ten enchantments, conflicting ones included, and equipment up to eight sockets.
- **Affix and enchantment essences** hold the affix or enchantment that the Reconstructor takes out. One item of each kind covers every affix and enchantment in the game, where GTOCore has a separate item for each of 157. They feed the three Hero fluids, Heros Soul copying, the Cauldron's Hero Medal and a second Heretical Mechanical Casing recipe.
- The **Resonance Flower** feeds each recipe an extra ingredient at a steady beat, however many run at once, and waits when it is missing. It remembers the last ten recipes it ran, and the dropped machine keeps them. Each level shortens a recipe, to a tenth from level 64, and runs more of it at once. Finishing a recipe shifts the time and ingredient factors at random unless a stable operation is left. Right click with Nether Stars (5 operations each) or Stabilizer Cores (10,000,000 each) to add them. The fluctuation recipe, on circuit 32, rerolls the factors cheaply.
- It runs the resonance step of the four leyline boost lines, recycles Gaia and Nether Ember dust into Gaia Spirits and Nether Stars in Alfheim, and makes the **Cosmic Celestial Spire of Convergence**.
- The **Spire** runs Celestial Condenser recipes in parallel on light it gathers 100 times as fast, without an open sky. Sneak and right click to overclock it: each of four levels gathers 32 times as much for 16 times the mana. Its ring turns while it works.
- The **Magica Module** is the fourth module of the Nanites Integrated Processing Center. GTOCore has no recipe for it, so the pack adds one modeled on the other three. Its one job turns Runerock nanites into contaminable ones and Unstable Gaia Souls.

Apotheosis no longer has an ancient rarity, so equipment stops at mythic. Gems have a purity in place of a rarity. An affix does nothing while the item's rarity is too low for it, and works once the rarity is raised. The Reconstructor takes the same materials as Apotheosis' own gem cutting, with GTOCore's dust. It never swaps one enchanted item for another: a recipe names the exact item it changes.

`verify-pack magic_resonance`, `magic_spire`, `magic_reconstructor_forms`, `reconstruction` and `magica_module` cover the structures, the beat, learning, parallel light costs and every mode. The flower needs only Star Stone V. The Spire and the Magica Module's Star Stone VII need more light, and the Spire's Star Stone XII needs an orbit.

## Gaia Spirits in bulk

The first Gaia Spirits come only from the Guardian of Gaia. Every player who damages it receives their own spirits. The audit fails if any route makes spirits without that fight.

An Imbuement Chamber puts spirits into a **Gaia Core**. The Alchemy Cauldron turns the core into an **Unstable Gaia Soul** at 1,600 K, which needs molten metal in an Advanced Heat Hatch, Gaia Solvent, Pixie Dust and a Gaia Pylon with a 5% chance to be consumed. A Mana Pool Station or Mana Infuser then turns the soul into spirits.

## Elven Portal Station and Elf Exchange

- The **Elven Portal Station** (assembled at IV) runs the pack's own elven trades. The server derives them from Botania's recipes at load, so data packs change both. Each trade costs 500 mana, as in the native portal. Return trades are left out, along with the trades that GTOCore adds only to its machine.
- With circuits 1–7, the elves also take **Hero Medals** for Pandora's Boxes, reward bags and the **Philosopher's Stone**. These are GTOCore's trades and costs. The station's output holds one stack, so the larger bag batches need the Elf Exchange.
- The **Elf Exchange** runs the same trades in parallel with GTOCore's structure. In the Nether, with circuit 1 or 2, it barters gold with Piglins from the vanilla loot table at 1,200 mana per ingot. Circuit 2 turns away enchanted and other special items.
- The Philosopher's Stone makes the Transmutation Catalyst and the **slot enhancer**. The enhancer adds a charm, necklace or ring slot for 2,000 experience points per slot the player already has. Upstream's fourth kind, a separate band slot, has no counterpart in this pack.

## Entering Alfheim

A player needs the knowledge from the **Mead of Kvasir** every time. The first time, they must also carry or wear all twelve relics: the six from the Dice of Fate, Mjöllnir, Excalibur, Failnaught, the Rhein Hammer, the Achilles Shield and the Void Archives. The same check covers the native gateway, the Elven Portal Station and other teleports. Creative players and spectators pass freely. Turning off Masterful Botany's `lockAlfheim` leaves only that mod's own checks on the native gateway and other teleports; the station still checks both. Turning off `enableAlfheim` closes the gates. No mixin is involved.

An Elven Portal Station in place of the core of Botania's portal frame also opens a gate. Opening costs **200,000 mana** and each tick another **500**. The station counts its own buffer and the pools under Natura Pylons within five blocks together, and takes the whole cost or nothing. Switched off, it uses no mana. Sneak and use an empty hand to read its state. Standing in the gate for six seconds travels once. The way back returns the player to where they stood, or to the top of the frame if that spot is blocked or has lost its floor.

Alfheim's livingrock holds six GregTech veins: the Anima Tree Leyline, the two elemental crystal dikes, and veins of Elementium, Manasteel and Gaia ore. Between them they carry 18 ores, including Dragonstone, Mana Diamond, Infused Gold, Thaumium, Nether Ember and Source Gem. Only newly generated chunks hold them. `verify-pack alfheim_ores` checks the ore blocks and veins.

`verify-pack alfheim_gate`, `alfheim_entry`, `elven_trades` and `gaia_guardian` cover the mana accounts, the checks, the trades and the loot of several players. `verify-space` makes the real round trip and barters in the Nether, since the GameTest server has no Alfheim.

## Larger pools and jars

| Block | Capacity | Made from |
| --- | ---: | --- |
| Large Mana Pool, 3×3 | 36,000,000 mana | Four Mana Pools, four Terrasteel and a block of Mana Diamond |
| Laureril Mana Pool | 8,000,000 mana | A Mana Pool and eight Laureril plates |
| Laureril Large Mana Pool, 3×3 | 288,000,000 mana | A Large Mana Pool and eight double Laureril plates |
| Laureril Source Jar | 80,000 Source | A Source Jar and eight Laureril plates |
| Laureril Large Source Jar, 3×3×3 | 8,640,000 Source | A Large Source Jar and eight double Laureril plates |

- **Merging.** Large pools of the same kind merge when they line up in the 3×3 grid, without a limit. Clicking the side of a pool lines up the next one. The merged pool has one amount of mana, one color and one direction, taken from the largest pool that joins. Breaking any cell takes its whole 3×3 unit away, drops one pool and loses that unit's even share of the mana.
- **Using.** Every cell takes bursts and gives mana like a native pool. A unit holds one spark, which moves nine times the native amount. Items in the pool charge or drain at 9,000 mana per tick. A catalyst works under the center of a unit.
- **Infusing.** A large pool infuses nine items of a dropped stack per tick, the Laureril pool eight and the large Laureril pool 72.
- **Jars.** Both work like Ars Nouveau's own, keep their Source when broken, and large jars stack only with their own kind.

Upstream places a spark over several cells and mirrors it. One spark per unit moves the same amount here. The pools are written for Botania Revived and share no code with Botania GTO Edition.

Generating and functional flowers that are part of a formed multiblock work once a second instead of every tick, as in GTOCore. This keeps the decorative flowers of a [Mana Garden](#larger-mana-machines) cheap. [One mixin](../core/src/main/java/dev/gtoceum/core/mixin/FlowerTickMixin.java) does this, because Botania has no hook for it.

`verify-pack mana_pool_merging`, `mana_pool_working`, `source_jars` and `built_in_flowers` cover capacity, conservation, sparks, infusion, saved shares and flower timing.

## Pack verification

The full stable and Stellaris development runs each passed all 166 GameTests, including the active crafting-table round trip, two-price villager trades, stock upgrades, output backpressure, XP deposits and withdrawals, partial orb collection, pulse ownership and mana flow thresholds. Two clients opened both new machine screens. The no-grant checks reach all 65 Mana and Source ports, all 32 converted beam recipes and the Pulse Core through its native apparatus recipe. The full route and 24-checkpoint factory replay model availability. They do not measure the time needed for a player to build each machine.

## Upper hatches and Source Gems

All 13 tiers from LV through OpV have Mana Input, Mana Output, Mana Extract, Source Input and Source Output hatches. The Source recipes use two jars and two Source Gems around the corresponding mana hatch. ZPM through OpV mana recipes use the upstream **Stopgap Measures** component, crafted from eight Nether Stars around a diamond. Surround a matching 64 A substation port with eight components. Extract hatches use four components, two 16-slot battery buffers, a four-slot charger and two energy input hatches.

Craft nine Source Gems into a block. Unpacking and forge hammering both return nine. Imbuing a vanilla amethyst block gives four loose gems for 2,000 Source. The supported block forms of olivine and opal still produce a full block. The [Ars data pack](../core/src/main/resources/magic/source) overrides the three conflicting native recipes.

## Mana Beam Assembler

Build the 5×5 structure shown in JEI with one input bus and one output bus in the Manasteel floor. A fluid input hatch is optional. The original dropped-item interface is replaced by buses, so automation can use normal GregTech filters and output backpressure. Put one pylon above each of the four corner pools. Their combined strength sets both the upper limit for a recipe and the cost of a cycle.

| Pylon | Mana/t | Cost for four identical pylons over 200 ticks |
| --- | ---: | ---: |
| Mana | 8 | 6,400 |
| Natura | 32 | 25,600 |
| Alfsteel | 128 | 102,400 |
| Gaia | 512 | 409,600 |

The controller draws the entire cycle cost from the four pools at startup. If the total is insufficient it leaves the pools untouched. Each job runs for ten seconds at 20 TPS. The [recipe converter](../scripts/core-port/port_magic.py) retains the electrical alternatives and copies eligible upstream mana jobs into the dedicated recipe type. A normal EU-only recipe cannot run here.

## Pulse Machine Maintenance Pedestal

Make the Pulse Core in an Ars Enchanting Apparatus using a Terrasteel Frame, four Livingrock Plates, a Thaumium Plate, a Shaper’s Focus and the two Extra Botany lenses for 1,000 Source. Build the pedestal around the controller and put the core between the two Natura Pylons. A burst of at least 240 mana repairs one fault in a randomly selected same-team maintenance hatch within 12 blocks. Smaller bursts do not accumulate. The pedestal checks loaded chunks only. Its crafting pattern uses andesite and Manipulation Essence in place of the unavailable rock form and the spell glyph.

## Village Trading Station

Place up to nine Easy Villagers in the top row. Hover the number under a villager to inspect prices and remaining stock. A positive trade number locks that villager and runs the selected trade every 200 ticks. Set it back to zero before removing the villager. The next two rows hold payment and output. The station checks both costs and output space before committing a trade. It exports to the rear.

The bottom-left villager slot upgrades one offer. Supply one field generator per extra use. The required tier rises every 32 uses, from LV to UV, up to 256 uses. The separate boost slot accelerates restocking from 2,400 ticks to 600 with field generators. Integrated Control Cores from UV through UIV keep the 600-tick interval and trade 4, 8, 12 or 16 times per stock use. Each delivered item still costs its full payment.

## Experience Obelisk and foods

The Experience Obelisk stores 20 mB of XP Juice per point and accepts fluid automation. Choose points, levels or all, then deposit or withdraw. Mend spends stored experience on damaged equipped items with Mending. Vacuum collects orbs within 14 blocks once per second. When the tank is nearly full, any merged orbs it cannot fit stay in the world. Stored juice travels with the dropped machine.

Eight flowers around a Colorful Mystical Flower yield eight Wreaths. Eating one can grant Regeneration II and Luck II and removes 10% of the corresponding GregTech hazard buildup. Modern lacks the upstream silicosis and berylliosis conditions. Polarizing a Mana Cookie at ULV for 100 ticks produces a Magnetized Mana Cookie with two minutes of Saturation.

## Deliberate differences

- Sparks, spreaders and Mana Distributors handle physical transfers. The ME mana key and standard interfaces handle network storage and processing. Botania retains its default configuration.
- The legacy Laureril jar, separate wireless and amplifier hatch families, tiered single-block mana assemblers, Mana Heater and old Tesseract Generator retain the replacements described above.
- The Area Destruction Tools depend on the separate large-explosion system and nuclear charges. The Manasteel wing belongs to the omitted [organ system](organ-system.md). Neither is a magic progression gate.
- Native Botania and Ars stations retain their own recipe collections with the pack overrides described above. The free light-to-full-tablet recipe remains excluded.

## The nine scenario inputs

The initial audit used nine scenario inputs. All nine now have modeled routes with no grants, so the scenario only lifts throughput limits. The no-grant audit now reaches all 363 core assembly jobs, 153 research nodes and 153 scan targets, the same as the diagnostic scenario. Both audits now report one other blocked magic job, the Magebloom mesh, down from 186 in stable before the alchemy slice.

| Input | Route to verify or port |
| --- | --- |
| `gtoceum_core:unstable_gaia_soul` | Reachable in the [Alchemy Cauldron](#gaia-spirits-in-bulk) with Guardian spirits. |
| `fluid/gtoceum_core:the_water_from_the_well_of_wisdom` | Native Mana Pool infusion creates the Gjallar Horn. Place it in a mana-fed Yggdrasil Branch, then use an LV Extractor to obtain 250 mB and recover the empty horn. `well_of_wisdom` GameTests the filling and extraction. |
| `gtoceum_core:laureril_ingot` | Reachable through the [Large Perfusion Device](#laureril-and-well-of-wisdom); GregTech can then turn the ingot into a rod. |
| `botania:life_essence` | Defeat the native Gaia Guardian at a beacon with four Gaia Pylons, using Terrasteel to start the fight. The audit models that encounter; there is no GT recipe for the first spirits. |
| `botania:terrasteel_ingot` | Reachable in the audit through the native apothecary, Pure Daisy, Endoflame, Mana Pool, Runic Altar and Terrestrial Agglomeration Plate chain. |
| `extrabotany:photonium_ingot` | Use the native Runic Altar with Elementium, Mashed Gilded Potato and three Spirit Fragments. |
| `extrabotany:shadowium_ingot` | Use the native Runic Altar with Elementium, Mashed Gilded Potato and three Nightmare Fuel. |
| `masterfulbotany:alfsteel_ingot` | Use the native Masterful Botany Mana Infuser with Elementium, Dragonstone and Pixie Dust; the Shimmerrock and gold platform uses sparks to draw 1,500,000 mana. |
| `gtoceum_core:source_energy_catalyst_crystal` | Use the [Ancient World leyline, Mana Crystal and GT catalyst chain](#source-energy-catalyst-crystal). |

## Original audit of other magic jobs

This is the baseline checklist, not the current blockers. The table maps immediate missing inputs to candidate routes from GTOCore-Main `a5e871ef`. A job can have multiple missing inputs, so the counts in the table overlap. The [job list](#job-list-by-missing-input-set) counts each job once. Restoring one classified input is not proof that the job has no other blockers.

| Immediate missing input (`gtoceum_core`, `fluid/` for fluids) | Jobs | Route to verify or port |
| --- | ---: | --- |
| `fluid/bifrost_perm` | 1 | Bifrost from Alfglass and the Rod of the Bifrost, then extract the GT fluid. Verify the Mana Infuser route. |
| `fluid/elf_glass`, `elf_glass_lens` | 1 each | Native Alfglass elven trade; port the GT fluid and lens forms. |
| `fluid/flowing_ciphers` | 2 | Alchemy Cauldron with Well of Wisdom water, Runerock, Animium and a Fimbultyr Tablet. |
| `fluid/gaiasteel`, `gaiasteel_gear`, `gaiasteel_plate`, `double_gaiasteel_plate` | 7 / 1 / 2 / 39 | Terra Plate recipe with Alfsteel, Runerock and realm runes, then GT material processing. |
| `fluid/orichalcos`, `orichalcos_plate`, `double_orichalcos_plate` | 7 / 1 / 39 | Industrial Altar route with the Gaia spirit and Extra Botany inputs, then GT material processing. |
| `fluid/phantomic_electrolyte_buffer` | 159 | Alchemy Cauldron recipes using either Cycle of Blossoms Solvent or Gaia Solvent. Verify random yields and mana supply. |
| `fluid/superconducting_ion_energy_release`, `fluid/superconducting_ion_energy_storage` | 1 each | Seed the flow electrolyte in the Large Chemical Reactor from Phantomic Electrolyte Buffer; use the flow fuel cell to charge it. |
| `aerialite_plate` | 2 | Check the first Aerialite source before porting GT Terra Plate or Mana Condenser production; the reference recipes require Aerialite fluid as a catalyst. |
| `chaos_infinity_glass` | 1 | Dimensionally Transcendent Plasma Forge recipe consumes Alfglass fluid. |
| `colorful_mystical_flower` | 1 | Port a GTO-exclusive GT petal crafting route, using the reference apothecary/industrial altar inputs. |
| `diamond_crystal_circuit` | 1 | Laser Engraver recipe requires the Alfglass lens. |
| `fibrillation_magebloom_carbon_fiber` | 1 | Trace Ars Magebloom-to-fiber processing and seed the GT carbon-fiber form before the Loom recipe. |
| `mana_glass_lens` | 1 | Verify native Managlass production, then port the GT lens form. |

## Job list by missing input set

Refresh the normal-preset staged graphs with `./dev.ps1 verify-pack`, then run `python scripts/dev/survival.py --check --json`. `unresolvedCore.magic` lists the unique jobs still blocked *after* the scenario inputs. `magicRecipeGaps` groups the same jobs by immediate input ID. The historical list below combines identical sets of the baseline inputs. Core recipe IDs use the `gtoceum_core` namespace.

`aerialite_plate`:

- `bender/aerialite_curved_plate`
- `shaped/curved_plate_aerialite`

`chaos_infinity_glass`:

- `dimensionally_transcendent_plasma_forge/eternity_glass`

`colorful_mystical_flower`:

- `electrochemical_deposition/cycle_of_blossoms_solvent`

`diamond_crystal_circuit`:

- `forming_press/crystal_central_processing_unit`

`elf_glass_lens`:

- `laser_engraver/diamond_crystal_circuit`

`fibrillation_magebloom_carbon_fiber`:

- `loom/fiber_mesh_fibrillation_magebloom_from_fiber`

`fluid/bifrost_perm`:

- `assembler/infinite_spray_can`

`fluid/elf_glass`:

- `dimensionally_transcendent_plasma_forge/chaos_infinity_glass`

`fluid/flowing_ciphers`:

- `integrated_ore_processor/processor_5_gaia_core`
- `integrated_ore_processor/processor_6_gaia_core`

`fluid/gaiasteel`:

- `three_dimensional_printer/gaiasteel_to_disposable_crowbar`
- `three_dimensional_printer/gaiasteel_to_disposable_file`
- `three_dimensional_printer/gaiasteel_to_disposable_hammer`
- `three_dimensional_printer/gaiasteel_to_disposable_saw`
- `three_dimensional_printer/gaiasteel_to_disposable_screwdriver`
- `three_dimensional_printer/gaiasteel_to_disposable_wire_cutter`
- `three_dimensional_printer/gaiasteel_to_disposable_wrench`

`fluid/orichalcos`:

- `three_dimensional_printer/orichalcos_to_disposable_crowbar`
- `three_dimensional_printer/orichalcos_to_disposable_file`
- `three_dimensional_printer/orichalcos_to_disposable_hammer`
- `three_dimensional_printer/orichalcos_to_disposable_saw`
- `three_dimensional_printer/orichalcos_to_disposable_screwdriver`
- `three_dimensional_printer/orichalcos_to_disposable_wire_cutter`
- `three_dimensional_printer/orichalcos_to_disposable_wrench`

<details>
<summary>80 jobs: fluid/phantomic_electrolyte_buffer</summary>

```text
electrochemical_deposition/electroplate_aluminium_elementium_turbine_rotor
electrochemical_deposition/electroplate_aluminium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_amprosium_elementium_turbine_rotor
electrochemical_deposition/electroplate_amprosium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_bismuth_bronze_elementium_turbine_rotor
electrochemical_deposition/electroplate_bismuth_bronze_manasteel_turbine_rotor
electrochemical_deposition/electroplate_black_bronze_elementium_turbine_rotor
electrochemical_deposition/electroplate_black_bronze_manasteel_turbine_rotor
electrochemical_deposition/electroplate_brass_elementium_turbine_rotor
electrochemical_deposition/electroplate_brass_manasteel_turbine_rotor
electrochemical_deposition/electroplate_bronze_elementium_turbine_rotor
electrochemical_deposition/electroplate_bronze_manasteel_turbine_rotor
electrochemical_deposition/electroplate_chromium_elementium_turbine_rotor
electrochemical_deposition/electroplate_chromium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_cobalt_brass_elementium_turbine_rotor
electrochemical_deposition/electroplate_cobalt_brass_manasteel_turbine_rotor
electrochemical_deposition/electroplate_elementium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_gaiasteel_elementium_turbine_rotor
electrochemical_deposition/electroplate_gaiasteel_manasteel_turbine_rotor
electrochemical_deposition/electroplate_hsse_elementium_turbine_rotor
electrochemical_deposition/electroplate_hsse_manasteel_turbine_rotor
electrochemical_deposition/electroplate_hssg_elementium_turbine_rotor
electrochemical_deposition/electroplate_hssg_manasteel_turbine_rotor
electrochemical_deposition/electroplate_hsss_elementium_turbine_rotor
electrochemical_deposition/electroplate_hsss_manasteel_turbine_rotor
electrochemical_deposition/electroplate_invar_elementium_turbine_rotor
electrochemical_deposition/electroplate_invar_manasteel_turbine_rotor
electrochemical_deposition/electroplate_iridium_elementium_turbine_rotor
electrochemical_deposition/electroplate_iridium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_iron_elementium_turbine_rotor
electrochemical_deposition/electroplate_iron_manasteel_turbine_rotor
electrochemical_deposition/electroplate_magnalium_elementium_turbine_rotor
electrochemical_deposition/electroplate_magnalium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_manasteel_elementium_turbine_rotor
electrochemical_deposition/electroplate_manganese_elementium_turbine_rotor
electrochemical_deposition/electroplate_manganese_manasteel_turbine_rotor
electrochemical_deposition/electroplate_molybdenum_elementium_turbine_rotor
electrochemical_deposition/electroplate_molybdenum_manasteel_turbine_rotor
electrochemical_deposition/electroplate_naquadah_alloy_elementium_turbine_rotor
electrochemical_deposition/electroplate_naquadah_alloy_manasteel_turbine_rotor
electrochemical_deposition/electroplate_naquadah_elementium_turbine_rotor
electrochemical_deposition/electroplate_naquadah_manasteel_turbine_rotor
electrochemical_deposition/electroplate_neodymium_elementium_turbine_rotor
electrochemical_deposition/electroplate_neodymium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_neutronium_elementium_turbine_rotor
electrochemical_deposition/electroplate_neutronium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_orichalcos_elementium_turbine_rotor
electrochemical_deposition/electroplate_orichalcos_manasteel_turbine_rotor
electrochemical_deposition/electroplate_osmiridium_elementium_turbine_rotor
electrochemical_deposition/electroplate_osmiridium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_osmium_elementium_turbine_rotor
electrochemical_deposition/electroplate_osmium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_rhodium_plated_palladium_elementium_turbine_rotor
electrochemical_deposition/electroplate_rhodium_plated_palladium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_rose_gold_elementium_turbine_rotor
electrochemical_deposition/electroplate_rose_gold_manasteel_turbine_rotor
electrochemical_deposition/electroplate_stainless_steel_elementium_turbine_rotor
electrochemical_deposition/electroplate_stainless_steel_manasteel_turbine_rotor
electrochemical_deposition/electroplate_steel_elementium_turbine_rotor
electrochemical_deposition/electroplate_steel_manasteel_turbine_rotor
electrochemical_deposition/electroplate_sterling_silver_elementium_turbine_rotor
electrochemical_deposition/electroplate_sterling_silver_manasteel_turbine_rotor
electrochemical_deposition/electroplate_titanium_elementium_turbine_rotor
electrochemical_deposition/electroplate_titanium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_tritanium_elementium_turbine_rotor
electrochemical_deposition/electroplate_tritanium_manasteel_turbine_rotor
electrochemical_deposition/electroplate_tungsten_carbide_elementium_turbine_rotor
electrochemical_deposition/electroplate_tungsten_carbide_manasteel_turbine_rotor
electrochemical_deposition/electroplate_tungsten_elementium_turbine_rotor
electrochemical_deposition/electroplate_tungsten_manasteel_turbine_rotor
electrochemical_deposition/electroplate_tungsten_steel_elementium_turbine_rotor
electrochemical_deposition/electroplate_tungsten_steel_manasteel_turbine_rotor
electrochemical_deposition/electroplate_ultimet_elementium_turbine_rotor
electrochemical_deposition/electroplate_ultimet_manasteel_turbine_rotor
electrochemical_deposition/electroplate_vanadium_steel_elementium_turbine_rotor
electrochemical_deposition/electroplate_vanadium_steel_manasteel_turbine_rotor
electrochemical_deposition/electroplate_wrought_iron_elementium_turbine_rotor
electrochemical_deposition/electroplate_wrought_iron_manasteel_turbine_rotor
large_chemical_reactor/superconducting_ion_energy_release_anode
large_chemical_reactor/superconducting_ion_energy_release_cathode
```

</details>


<details>
<summary>39 jobs: fluid/phantomic_electrolyte_buffer, double_gaiasteel_plate</summary>

```text
electrochemical_deposition/electroplate_aluminium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_amprosium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_bismuth_bronze_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_black_bronze_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_brass_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_bronze_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_chromium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_cobalt_brass_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_elementium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_hsse_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_hssg_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_hsss_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_invar_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_iridium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_iron_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_magnalium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_manasteel_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_manganese_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_molybdenum_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_naquadah_alloy_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_naquadah_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_neodymium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_neutronium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_orichalcos_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_osmiridium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_osmium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_rhodium_plated_palladium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_rose_gold_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_stainless_steel_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_steel_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_sterling_silver_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_titanium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_tritanium_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_tungsten_carbide_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_tungsten_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_tungsten_steel_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_ultimet_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_vanadium_steel_gaiasteel_turbine_rotor
electrochemical_deposition/electroplate_wrought_iron_gaiasteel_turbine_rotor
```

</details>


<details>
<summary>39 jobs: fluid/phantomic_electrolyte_buffer, double_orichalcos_plate</summary>

```text
electrochemical_deposition/electroplate_aluminium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_amprosium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_bismuth_bronze_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_black_bronze_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_brass_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_bronze_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_chromium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_cobalt_brass_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_elementium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_gaiasteel_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_hsse_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_hssg_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_hsss_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_invar_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_iridium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_iron_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_magnalium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_manasteel_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_manganese_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_molybdenum_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_naquadah_alloy_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_naquadah_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_neodymium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_neutronium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_osmiridium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_osmium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_rhodium_plated_palladium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_rose_gold_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_stainless_steel_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_steel_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_sterling_silver_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_titanium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_tritanium_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_tungsten_carbide_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_tungsten_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_tungsten_steel_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_ultimet_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_vanadium_steel_orichalcos_turbine_rotor
electrochemical_deposition/electroplate_wrought_iron_orichalcos_turbine_rotor
```

</details>


`fluid/phantomic_electrolyte_buffer`, `mana_glass_lens`:

- `nano_forge/runerock_nanites`

`fluid/superconducting_ion_energy_release`:

- `fuel_cell_energy_absorption/superconducting_ion_charge`

`fluid/superconducting_ion_energy_storage`:

- `fuel_cell_energy_release/superconducting_ion_release`

`gaiasteel_gear`, `gaiasteel_plate`:

- `assembler/integral_framework_uev`

`gaiasteel_plate`:

- `bender/gaiasteel_curved_plate`

`orichalcos_plate`:

- `bender/orichalcos_curved_plate`
