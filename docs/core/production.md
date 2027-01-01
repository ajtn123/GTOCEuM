# Production

How the longer production chains and the machines with rules of their own work. [Machines](machines.md) covers the rest. Each section names its GameTests.

## Components and materials

- **First motors:** hand-form curved copper plates with a hammer for the first ULV motors. Pump, regulator, arm and conveyor also work as covers. Two regulators go into the precision steam mechanism.
- **Superconductor bases** use wiremill circuit 5.
- **Ceramics:** sinter blanks, cut each block into nine bricks and each brick into four flakes.
- **Mesh:** the loom turns two fibers into mesh on circuit 4.
- **Chips:** cut silicon carbide and germanium-doped crystals into 64 wafers each in an EV cleanroom. At IV, engrave them and cut each into six IGBT or FPGA chips.
- **Nanoscale niobium and zirconium** come from the Nano Phagocytosis Plant.
- **Super blast smelter:** its recipe takes 64 rotary hearth furnaces and 64 blast alloy smelters and needs the research for laser high-temperature processing.

**Industrial components.** The compressor turns 64 AE2 matter balls, 64 singularities or 64 neutron piles into a small standard, extended or special component. Five small ones make a medium one, and five of those a large one. The separate blasting family has no such chain in GTOCore either.

**Stand-ins for missing mods**

| GTOCore uses | This pack uses |
| --- | --- |
| Sculk bone (Deeper and Darker) | Sculk catalyst, for reinforced echo shards |
| Soul crystal | World of Silence echo grass, a silicon seed, liquid echo shards and helium, with a reusable soul-touched sculkshelf |
| Resonarium | 16 resonant quartz and 16 echo shard dust with 1,000 mB of transcending matter in an autoclave. GregTech's gem recipes make the higher grades. |
| Frozen pearl (Torchmaster) | An ender pearl frozen at 120 EU/t for 600 ticks. Arc-smelt it with 576 mB of blaze for a warped ender pearl. |
| Ad Astra duct and ice shards | Tungsten steel fluid pipe, blue ice |
| Ad Astra spawn eggs | Reusable samples, see [Glacio](#processing-tanks) |
| Prototype Heart | Bioware Processor |

The greenhouse works by the weakest light over its nine plants. Darkness stops it, and light levels 1 to 12 slow it down.

**Infinite Cell Component.** It is an ingredient, not a cell: the Suprachronal Assembly Line needs 64 of them, and scanning one gives 120 Data Storage points. Each takes 64 of the 256M components and 64 Creative Energy Cells (Inert), which are crafted from a UV Field Generator and eight Dense Energy Cells. The crafted cell cannot power a network.

## Chemical controller costs

The seven hand crafts, six Assembler jobs and seventeen Assembly Line jobs in the
[controller table](../../scripts/port/chemical_equipment.py) use hulls, casings and working parts.
The Large Cracking Bank needs two UV circuits. The larger controllers keep their process fluids, research,
assembly voltage and build time. The structure still determines how much work they can do.

| Controller | Main hardware or requirement |
| --- | --- |
| Liquefaction Furnace | LV hull, piston, two LV voltage coils and Invar plates |
| Gas Compressor | LV hull, piston, regulators, large steel pipework and dense steel plates |
| Reaction Furnace | MV hull and circuit, two Cupronickel coils, LV motor and two Gold Drums |
| Crystallization Chamber | LV hull and pump, MV circuit and regulators, two Cupronickel coils and gold pipes |
| Large Cracking Bank | Four LuV field generators, two UV circuits and two Naquadah springs. Leave the center slot empty and install the GT8 Cracking Unit in front. |
| Precision Cooling Section | LuV hull, pump, sensors and field generators, Naquadah springs and a UV circuit |
| Chemical Vapor Deposition System | HV hull, circuit and regulators, PTFE and Tungsten Carbide pipes |
| Chemical Plant | Two LuV circuits and motors, inert and pipe casings, environment control research |
| High-Temperature Reaction Hub | Heatproof casings, coils, UHV pumps, field generators and sensors, UIV circuits, coolant cells and ceramic flakes |
| Giant Electrochemical Workstation | Four UEV circuits, paired voltage coils, emitters, fine wires, plates and Enderite wire |

Two recipes require an earlier controller as a **reusable input**. Keep a Chemical Plant
in the Assembler for the Petrochemical Plant. Put one Industrial Flotation Cell in the last
ordered item bus for the High-Capacity Aerator. Both controllers stay in the machine, and
disassembly excludes them. The Assembly Line still requires the aerator's own research template.

The [craft check](../../core/src/gameTest/java/dev/gtoceum/core/ChemistryCraftTest.java) tests
the seven grids, checks all 23 machine recipes in the loaded recipe map and checks both refunds.
See [upgrading the host](../progression/chemistry.md#upgrading-a-cracking-unit-or-large-chemical-bath)
for the two cracking layouts and the washing section.

## Chemical Reactors

Build a [steel Large Chemical Reactor](../../mods/gregtech-chemistry/README.md#building-a-large-chemical-reactor)
at MV. Its 59 eligible recipes include 16 adjustable programs. It runs up to four charges
at once, with a 1,400 K and 300 kPa limit. The center pipe and every steel wall casing must
be replaced with PTFE for all 47 adjustable programs, large-only recipes and perfect overclocking.
The controller reports any exposed steel. Repairing the lining resumes a held job.

Use **K** on the [reactor panel](../../mods/gregtech-chemistry/README.md#setting-a-reactor) to set temperature and absolute pressure. Single blocks offer 37 adjustable recipes across their voltage tiers. The lined reactor adds ten. Both keep the stock lock, diagnostics and inventory. Zero selects the fastest point for that control. An invalid setting holds the next charge. Fixed recipes ignore both fields. A partial tank, fresh feed or changed setpoint cannot affect a paid charge.

## Chemical Plant

Unlock the LuV controller through chemical plant environment control research. The [chamber guide](../../mods/gregtech-chemistry/README.md#running-independent-chambers) lists the pipe upgrades, hatch colors and operating ranges. A and B are always present in a formed plant. Install one or two High-Pressure Pipe Casings in the inner PTFE pipe positions to enable C and D.

For example, put salt, water, carbon dioxide and ammonia on blue inputs and run bicarbonate in A at 320 K and 400 kPa. Send ammonium chloride through a pipe to the orange input of B with quicklime. Run ammonia recovery at 420 K and 100 kPa. Keep a starting supply of ammonia. Unpainted hatches can be shared by both chambers. Disable shared inputs on each chamber for strict separation. A full outlet holds the products in that chamber and releases its power and parallel capacity.

For four bicarbonate batches at 400 kPa, keep 1,800 mB of high-pressure nitrogen in a [cyan fluid input hatch](../../mods/gregtech-chemistry/README.md#supplying-pressure) on the plant. The first batch in each chamber needs no external reservoir. Each extra batch in A reserves 600 mB. B needs none at 100 kPa. The plant reads the gas without consuming it. A shared physical hatch connected to another controller cannot supply pressure. If capacity drops, the first paid job that lost the supply to another chamber gets priority on the next tick.

To speed up B, place a working [vacuum pump](../../mods/gregtech-chemistry/README.md#using-a-vacuum-pump) beside the controller and set B to 80 kPa. Each simultaneous batch in B uses 20 kPa of the pump's capacity. This saves 5% of the base time. The nitrogen reservoir in A stays independent. Automatic pressure in B returns to 100 kPa and releases its share of the pump.

In JEI, hover **Reactor settings** on either reactor recipe to see the direction, range and
suggested targets. The [chamber panel](../../core/src/main/java/dev/gtoceum/core/common/chemistry/ChamberInformation.java)
shows the next batch at your coil rating. The base quote scales to your requested batch count
before discounts and overclocks. Once the chamber takes its feed, **Job total** shows the
admitted count, working ticks and EU for that job. Changing targets affects the next charge.
Press **Auto temperature and pressure** to reset both targets while keeping the selected recipe.

**Feed limit** counts complete batches of the scarcest ingredient in the connected physical
inputs. With 2,500 mB available and 1,000 mB needed per batch, a request for four leaves
500 mB after two batches. Shared inputs can change before the job starts. Check the tray's
remaining catalyst uses, pressure or vacuum supply and outlet space separately. Network
inventories, separate input groups and ambiguous ingredients can show **Exact feed count
unavailable**. The [stock check](../../core/src/main/java/dev/gtoceum/core/common/chemistry/ChamberStock.java)
runs every five ticks while that panel is open.

The access link records the first active recipe shown by GT. Pause the other chambers when choosing a step for encapsulation. The full-world [FactoryLines check](../../core/src/gameTest/java/dev/gtoceum/core/api/pattern/FactoryLines.java) uses a real plant, records silica sol, locks a paused batch, blocks a second chamber, saves and restores the controller logic, and removes and reinstalls D's pipe. It counts both exported fluids after each delivery.

When two paid chambers share enough power for just one, the controller gives the waiting
chamber priority on the next tick. Progress stays with the original chamber. A world save
stores each paid batch once and remembers which chamber the probe was showing. A stopped
plant can therefore restore that display before the next redstone signal. To exercise this
in a disposable singleplayer world, run `verify-effects --shaders off --only window_plant_restart`.
The player leaves the Plant's chunk, returns, saves and reopens the same world. Only then
does the test release the paused batch in A and the finished batch held in B.

A stopped Plant can still show a paid job. **HP N₂ held · 0 / 1000 mB**
means the attached hatch contains 1,000 mB and none is reserved. A separate
line shows what the current job will need when work resumes. A finished
batch waiting for an outlet needs no further nitrogen or vacuum.

Circuit 2 and nitrogen dioxide can make dinitrogen tetroxide. Adding nitric acid
to the same inlet also allows fuming nitric acid. If the chamber reports multiple
matches, cycle the recipe lock to choose one. After the chamber has taken its feed,
changing the lock selects the next order. With an ME pattern buffer, give each chamber
its own input color and disable shared inputs. A queued order waits if the selected
recipe makes the wrong product or quantity. For example, a pattern for 216 mB of
polyethylene needs the polymerizer. The reactor would make only 144 mB with the
same feed. Restore the matching mode or change the pattern. Removing a pattern
returns the queued ingredients to ME storage. A paid chamber still owes the original products.

Each worker takes only the complete charges available in its own queue. It can run fewer
parallels than requested, even when another order holds the rest of the material. Keep the
selector circuit with its order. A linked proxy stops drawing when its buffer unloads and
resumes once it reconnects. Hidden wildcard orders remember the pattern that owns the refund.

The pressure check replaces the recording link with a second input hatch. It asks for four batches at 600 kPa with 1,999 mB available. Two should start. It then lowers the supply to 999 mB, reloads the controller and restores 1,000 mB. The expected result is exactly 2,000 mB of dinitrogen tetroxide, with 4,000 mB of unused feed and 1,000 mB of high-pressure nitrogen still present.

The same fixture sets circuit 2 on D, restores a paused lock and checks that an excessive temperature leaves the gas untouched. It changes the targets during a paid job and returns the collected dinitrogen tetroxide on circuit 22. The final output must be exactly 2,000 mB of nitrogen dioxide.

The [batch list](../../core/src/main/java/dev/gtoceum/core/common/chemistry/ChamberCharge.java)
in each chamber separates spent ingredients, retained selectors, catalyst hatch wear and products.
For coal on circuit 2 the gas is guaranteed and the ash has its own 1/9 return. The next batch
still shows that fraction while the current batch shows only the products already rolled.
Changing the lock replaces the list without changing what the current job is owed.

## Chemical Complex

The Assembly Line craft still requires laser reaction adjuster research, UEV circuits, 1,966,080 EU/t and 800 ticks. Its item inputs include eight inert PTFE casings, four UEV circuits and UHV pumps and regulators. The craft no longer consumes sixteen Large Chemical Reactors.

The [port chart](../../mods/gregtech-chemistry/README.md#linking-chambers-in-the-chemical-complex) shows how to address A–H at the front and I–P at the rear. Start with eight chambers, install a UV Thread Hatch for twelve or use UHV or above for sixteen. Coils increase the total parallel allowance. Each chamber can follow the controller or pin its own reactor or polymerization mode. Locks, pressure and vacuum work as in the Chemical Plant.

For example, use circuit 1 on the front and rear blue input buses. A can convert five calcite dusts to two quicklime dusts and 1,000 mB of carbon dioxide. Select A as the source for I and lock I to the reverse recipe. I draws the two products from A's dedicated GT bus and tank. Disable shared inputs and outputs to isolate both steps. A finished intermediate takes up real storage until I uses it.

The full-world FactoryLines check switches A to polyethylene production after calcination. It saves the running jobs, removes the Thread Hatch and checks that A delivers 216 mB while I holds its progress. Restoring the hatch should let I return exactly five calcite dusts.

## Heat and processing encapsulation

Connect heater and consumer with copper heat pipes. A valve closes the path by redstone, and a screwdriver inverts it. A network has up to 256 nodes in loaded chunks. A boiler checks for room for the steam before it uses water. Test: `gto_heat_network`.

**Encapsulation** runs several machines as one:

1. Use a GregTech data stick on the access port of a running chemical plant, reaction furnace or polymerization reactor.
2. Use the stick on a terminal of the powered encapsulation center. Terminals run from bottom to top, then north to south, then west to east.
3. Link the center to the execution module with the stick.

The machines must be loaded and of one team. The module takes the outside inputs and passes products from step to step. A blank AE2 pattern asks for an encoded one. Steps with chances or unusual ingredients are refused. GTOLib's rules are private, so these are the port's own. Test: `gto_encapsulation`.

## Rare earth recovery

In the pack, refined samarium comes from [neodymium ore processing](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/gto/OreProperties.java).
Monazite and bastnäsite each have a wet Sifter route. The chloride line offers two ways
to spend the same liquid. Use a resin to target one metal, or use the Rare Earth Centrifuge
on enriched and diluted solution to collect a small dust of every oxide. Leave 17 output
slots available for that centrifuge.

All six centrifuge recipes work in the base machine. Each set of eight Amprosium Gearboxes
in the core adds another independent feed. Fit the Rare Earth Cascade and eight tiered
glass windows in the casing after Rare Earth Direct Separation Technology research.
The controller accepts laser power once the cascade is complete. A Parallel Hatch can
limit batch size. See the [capacity table](../../mods/gregtech-chemistry/README.md#expanding-the-rare-earth-centrifuge).

The Laser Engraver and Dimensional Focus Engraving Array each accept a carbon nanite,
a reusable Nether Star lens, 4,000 mB of the chosen liquid metal and 4,000 mB of P507.
The 17 [resin columns](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/reaction/ResinColumn.java)
share three extraction stages. A full run can target three different metals or select the
same metal repeatedly. [Chemistry's guide](../../mods/gregtech-chemistry/README.md#recovering-rare-earths)
lists the feed grades, outputs, timing and resin recovery.

## Electrochemistry

[Chemistry](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/electrochemistry) supplies reaction matching, ion balances, 20 membrane grades and hatch wear. Core handles the pack's controller layouts, energy and research. [Water treatment](../../mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry/machine/water) follows the same division for its eight stages.

**Electroplating bath.** It runs one balanced pair of half reactions per batch. Seen from the front, put input hatches on opposite sides of the top layer, and outputs and one membrane hatch in the center strip. The basic hatch holds one membrane. The advanced one holds nine and picks the right one.

For a first run, split 1,000 mB of water in an Electrolyzer. Put the resulting 2,000 mB of hydrogen on one side of the bath and 1,000 mB of oxygen on the other. Install a proton exchange membrane. The bath returns **1,000 mB of water**. Keep the oxygen side free of liquid water to select the acidic route.

| One side | Other side | Membrane | Output per pair |
| --- | --- | --- | --- |
| 1,000 mB hydrogen | 1,000 mB chlorine | Proton or anion | 1,000 mB hydrochloric acid |
| 1 sodium dust | 1,000 mB chlorine | Cation | 2 salt dust |
| 2,000 mB hydrogen | 1,000 mB oxygen and 1,000 mB water | Anion | 2,000 mB water, including the water supplied |

The two chlorine programs take the same gas. Sodium selects the molten-salt program and needs a cation membrane. Hydrogen selects the aqueous program. For metal plating, supply the matching workpiece on the opposite side. Two rhodium plates supply one batch of palladium plating. If hydrogen drives a turbine rotor coating, supply 2,000 mB per rotor.

The charges set the smallest whole batches. Each side supplies the ions the other requests. Surplus ions combine into water, hydrochloric acid, salt or sodium hydroxide, in that order. On a rotor driven by hydrogen or brine, the 1,000 mB spent bath retains two Animium ions and two H⁺ or Na⁺ ions. Removing that outlet blocks the job. The membrane's material changes time and EU/t. A Parallel Hatch allows more batches. The [electrode guide](../../mods/gregtech-chemistry/README.md#pairing-electrodes) covers organic feeds and salt recovery. The `gto_electrochemistry` test exercises the bath.

**Giant electrochemical workstation.** It needs the research Laser Reaction Condition Control. In plating mode it pools all input hatches. Parallels double per 900 K of coil temperature, from four with Cupronickel. In electrolyzer mode it runs GregTech's recipes without a membrane. A Thread Hatch runs several recipes at once: 4 at UV, twice as many per tier, up to 256 at MAX. It needs a Parallel Hatch of its own tier. Changing the mode only affects new recipes. Test: `gto_electrochemical_workstation`.

**Membranes** wear at the start of a run, by the square root of the batches in the basic hatch and the fourth root in the advanced one. What is left of the membrane limits the batches.

**Nafion** comes from a [Large Chemical Bath](../../core/src/gameTest/java/dev/gtoceum/core/MembraneBathTest.java)
with UV power and a cleanroom. Supply one Perfluorosulfonic Acid Polytetrafluoroethylene
Copolymer Ion Exchange Membrane, one small pile of Amprosium dust, 1,000 mB of sulfuric acid
and 1,000 mB of distilled water. One charge produces one Nafion in 1,200 base ticks.
If a single ZPM energy hatch reports insufficient voltage, install a UV hatch.
A Parallel Control Hatch changes the number of charges the bath can run together.
Replacing it with watertight casing removes that capacity immediately.

**Programmable Hatches** (LV to OpV) each form a separate group of inputs. Put both halves of a reaction into the same hatch. A screwdriver switches between plating, electrolysis and following the controller, and sneaking with it shows the choice. Power, membrane and outputs are shared. Other machines see a normal dual hatch. Test: `gto_programmable_inputs`.

**Flow fuel cell.** Charging takes fuel with its reactants on one side, spent electrolyte
on the other, a fitting membrane and power. The pack has 38 fluid fuels, metallic hydrogen
and six electrolytes. Each reload reads fuel values from the installed generators. A charge
must fill at least 1 mB of electrolyte. If the smallest whole batch exceeds a stack's numeric
limit, the cell skips it without taking feed or wearing the membrane. For example, natural
gas with graphene and antimatter electrolyte would return over six billion mB of water.
Try a less dense electrolyte.

Membrane efficiency changes the charge stored in the electrolyte. For example, a
105% membrane pairs 20 units of positive charge with 21 hydroxide ions. With
hydrogen as the only positive ion, 20 water units form and the extra hydroxide
stays in the charged electrolyte. The machine gives no extra water for that ion.

Switch to discharge while idle. Each run takes 200 mB of charged electrolyte and returns
190 mB spent over 200 ticks. Use an output hatch rated for the full discharge rate. The
`gto_flow_fuel_cell` test covers both directions and a blocked outlet.

**Chemical Energy Devourer.** It takes air through an open intake and 10 mB of lubricant every 72 ticks. From UV, 320 mB of liquid oxygen doubles the power, and 480 mB of dinitrogen tetroxide on top quadruples it. Test: `gto_chemical_energy_devourer`.

## Leaching Tank

Assemble the EV tank with two EV circuits and two EV pumps. It accepts surplus stock in both fluid inputs.
The rhenium route draws 30,000 mB of flue gas and 2,500 mB of water per batch. The optional rear extension
doubles parallel capacity. The base machine already meters the fluids.

To digest solids, fit the IV lid, four robust tungstensteel corner casings and eight matching floor coils.
Select digestion mode. The block above the roof vent deals heat damage. A Leaching Manifold unlocks the
advanced ports, independent feeds and coil scaling after laser reaction adjuster research. Its Assembly Line
craft uses pumps, motors, regulators, robot arms and a field generator directly. It retains the two plasmas,
the solder and the high durability compound steel. See the [placement guide](../../mods/gregtech-chemistry/README.md#fitting-the-leaching-tank).

## Fuel Refining Complex

The [twelve refinery grades](../../mods/gregtech-chemistry/README.md#refining-fuel) all use
the same controller. Fill at least 42 of the 168 Electrolytic Cell positions. Clean Stainless
Steel Casings can fill the others. Capacity is one eighth of the coil limit at 42 cells,
one quarter at 84, one half at 126 and full at 168. Each voltage tier above MV still adds
100 K. Adding a Thread Hatch in the side extension allows different jobs at the same time.

## Crystallization Chamber

Use the [growth table](../../mods/gregtech-chemistry/README.md#growing-crystals) to choose the seed,
melt and coil grade. Cupronickel handles the first silicon boule on circuit 1. Ruby and Sapphire
need at least 2,400 K. Increasing voltage cannot replace the coil upgrade.

Replace the middle steel block on the roof with a Precision Cooling Section for up to four
simultaneous charges of one recipe. A Parallel Hatch in the ordinary casing sets the limit
on the upgraded chamber. Leave the energy and hatch extension in place if you already use it.
A paid batch waits if the coils become too cold or its parallel capacity falls below the
number of charges in progress. Repair the chamber to continue. Four cooling sections also
go into the Crystal Builder.

## Industrial Flotation Cell

Supply 64 milled ore or mixed-metal dust and the matching collector. Thirteen feeds each
offer three recipes. A solid xanthate with turpentine or glycol yields 1,000 mB of froth.
Liquid dithiophosphinate with glycol yields 1,750 mB. Every 4,000 mB feeds one dryer batch.
Use a tank between machines to keep the remainder.

Install up to four extra cells and one [High-Capacity Aerator](../../mods/gregtech-chemistry/README.md#floating-milled-ores)
in the roof. The aerator requires Laser Reaction Condition Control research and the original
Industrial Flotation Cell as a reusable Assembly Line input. The side extension works with or
without roof upgrades.

## Vacuum Drying Furnace

Use one furnace for both vacuum drying and dehydration. Place a pump beside the controller
or its Vacuum Interface. With no upgrades, a tier 1 pump dries one batch of froth and
dehydration runs without vacuum. Keep the two fluid outlets free for residue and water.

| Research | Upgrade | Effect |
| --- | --- | --- |
| Laser high-temperature thermal processing | Drying Tray Bank | Up to three banks. Each adds a set of coil parallels and one required vacuum tier. The first bank unlocks trinium drying. |
| Laser Crushing and Rotating Processing | Molecular Vibration Unit | Doubles dehydration parallels and needs vacuum tier 2. |

See the [placement and yield guide](../../mods/gregtech-chemistry/README.md#drying-froths-and-solutions)
for examples. The FactoryLines test removes both a tray bank and the vacuum supply during
one pyrope charge and checks for exactly one set of products after repairs.

## Processing tanks

**Samples from Glacio.** Far Orbits has no Glacian Rams. A World Data Scanner on Glacio turns 20 Glacio stone and a reusable Glacio record into a spirit. A spirit and 16 gold ingots, gilded blackstone, raw porkchops or gunpowder give the Pygro, Pygro Brute, Mogler or Sulfur Creeper sample.

- **Extraction tank:** the first 400 ticks give nothing. Supply concentrated cloud seed at tick 100, fire water at 300 and vapor of levity at 400, and only that one. Nutrient distillation is due every 20 ticks. The tank waits up to 100 ticks for ME parts.
- **Pigment mixer:** perfect overclocking.

Tests: `gto_processing_tanks`, `gto_pigment_mixer`.

## Extraction

The World Data Scanner records the dimension it stands in. Vanilla dimensions need their own dust and air, others stone dust, air and the circuit that the recipe viewer shows. Each record takes a data stick and PCB coolant.

- The **Void Fluid Drilling Rig** takes a dimension record, drilling fluid and the circuit of a deposit. The infinite fluid rig draws from the local deposit without using it up, at 256 times the yield at ZPM and 384 times at UV.
- **Advanced infinite drill:** surveys 5×5 chunks. It needs a drill head and blaze or blaze cube fluid to reach 2,000 K. A neutron head yields more with heat. Distilled water, liquid oxygen and liquid helium cool it. The best drilling control center within 16 blocks adds 50% per tier above IV.
- **Ore miners** use [finite work orders](mining.md) with a shaft or a terraced pit. Digital miners accept an item filter on the controller. An empty bucket switches between ignoring, collecting and voiding fluids, and a fluid filter limits them. Sneak with an empty hand to take the filters out.
- **Infinite Intake Hatch:** 8,000 mB of local air a second through a free face.

The focused GameTests are `gto_void_extraction`, `gto_infinite_drilling` and `gto_digital_batch`.

## Energy and heat exchange

The [Heat Exchanger](../../mods/gregtech-chemistry/README.md#recovering-heat) cools sodium-potassium
in ten-second cycles. Every 1 mB of alloy needs 160 mB of water, distilled for the supercritical feed.
It returns the alloy and **one steam grade**. Supply separate output space for the coolant and the
two grades so the machine can switch after four uninterrupted cycles. Parallel charges warm up at the
same rate. If the machine runs out of feed or outlet space, the next charge starts cold.

- **Magnetic fluid generator:** laser and glass tier limit its parallels. The accelerator adds parallels and fuel time.
- **Artificial Star:** gives power through a laser or an ME interface.
- **Reactors:** a blocked cooling output keeps the input. Too much damage shuts the reactor down but does not blow it up.
- **Compound extreme cooling unit:** needs its wings to condense plasma.

`gto_heat_exchange` checks both steam choices and `gto_reactors` checks reactor behavior.
[FactoryLines](../../core/src/gameTest/java/dev/gtoceum/core/api/pattern/FactoryLines.java)
checks the fifth cycle and the first charge after an idle stop for both coolants.

## Maintenance drones

A charged HV, EV or IV drone in its hatch services the team's maintenance hatches within 64, 256 or 512 blocks and empties mufflers into an output bus. A drone in the hand can be deployed and recalled, with a range of 32, 96 or 288 blocks. Both only pay for work done. Test: `gto_drones`.

## Block conversion

The room converts the blocks below its controller each second. With a block bus and a Conversion Simulation Card on the controller, it converts items instead. The small room does up to four times the voltage tier minus seven blocks, the large one 64 at MV and twice as many per tier above UHV. Test: `gto_block_conversion`.

## Arrays

Use a stack of equal machines on a formed controller to install or swap it, or use the Machine Access Interface, which pipes can reach too. A running array locks its stack, and a broken controller drops it.

- **Processing Array:** 16 single-block machines at IV, 64 at LuV. The lowest glass tier limits their tier. They set recipe type, voltage and parallels.
- **Processing plant:** takes one machine of its tier. The extension raises the parallels from four to eight times the tier. Only a [cleanroom](machines.md#cleanrooms) around it gives it a clean environment.
- **Generator Array:** four generators of one kind at 1.3 times their voltage. It throws side products away. Use an ME dynamo for wireless output.

Tests: `gto_processing_array`, `gto_threaded_wiremill`.

## Optical fiber

The drawing tower has 16 to 96 layers. Hotter coils and a taller tower save time, and above 10,000 K the coils add parallels. Each run uses the spool in its hatch: circuits 1, 2, 3, 14 and 15 select micro to jumbo, and the two largest need vacuum tier 4. Silica tube and preform remember their step. Test: `gto_drawing_tower`.

## Plasma, fusion and batteries

- **Catalysts:** the plasma forge makes the Infinity Catalyst from exotic matter, essentia matter, infinity and high-energy quark-gluon plasma. With 1,000 mB of spacetime an autoclave turns it into the Spacetime Catalyst, which the forge reuses for Spacetime Continuum.
- **Fusion at UHV and UEV:** GregTech's ring with MK IV or MK V casings and coils. Sixteen hatches store 1.28 or 2.56 billion EU for the start.
- **Hyperdimensional Plasma Fusion Core:** use one kind of coil. Uruium does stellar forging and plasma up to 32,000 K, Infinity up to 36,000 K.
- **MAX batteries:** five, from UEV to MAX, with 9,223,372,036,854,775,807 EU each.

Tests: `gto_plasma_forge`, `gto_stellar_forge`, `gto_high_fusion`.

## Nanites

- **Nanite processing center:** carries controllers for ore extraction, bioengineering and polymer twisting, all of one team. Use a stack of booster nanites on it. Each adds 1 percentage point (iron, ZPM) to 1.6 (eternity, OpV) to the chance to keep the nanites of a recipe clean.
- **PCB Factory:** gold, orichalcum or enderium nanites for tiers 1 to 3. Tiers 2 and 3 need their extension and 30,720 or 491,520 EU/t.
- **Nano Forge:** carbon, amprosium and draconium. The lower of structure and nanite tier counts. Each tier above the recipe's doubles the parallels with perfect overclocking.
- **Assembly lines:** the Component Assembly Line checks its casing tier and has [bulk recipes](recipes.md#gregtechs-own-recipes). The Advanced Assembly Line has 3 to 15 layers and follows GregTech's setting for ordered inputs.

Tests: `gto_nanite_module`, `gto_swarm_tiers`, `gto_industrial_machines`, `gto_max_production`.
