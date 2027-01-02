# Machines

`.\dev.ps1 port-machines` converts GTOCore's machine definitions, about 1,210 machines. It lists [what it leaves out](../generated/left-out-machines.md), with the reasons. Machines that need Botania are written by hand ([magic](magic.md)), like the [space](space.md), [ME](ae2.md) and arcade machines. Tests: `gto_machines` builds every structure, and most machines below have a test of their own, such as `gto_turbines` or `gto_isa_mill`.

## How they are built

GTOLib is private, and GregTech Modern 8 lacks the structure API of GTOCore's GregTech fork. Core has stand-ins with the same names, written from how GTOCore uses them:

| Package | Contents |
| --- | --- |
| `api.pattern` | Structures as GregTech Modern 8 patterns, a reader for GTOCore's 234 `.mbs` files in `gtoceum_core/pattern/`, block predicates and optional structure modules |
| `api.registry` | Builders for multiblocks and single blocks, and GTOCore's registration helpers |
| `api.registry.model` | GregTech's model generators in place of GTOCore's renderers. A machine whose art is missing looks like GregTech's hull. |
| `api.machine.multiblock` | Base classes: electric, coil, cross-recipe, parallel and tier-casing multiblocks |

**Optional modules.** A named piece joins at matching ports, and the base structure stays valid without it. Re-form the controller after adding one. The preview shows the base shape.

**Models.** GregTech Modern 8 makes machine models in a data run. `port-machines` runs it, copies the files into core's resources and removes the output of the run. The mixins `ModelProviderMixin` and `ExistingFileHelperMixin` only serve that run.

**Limits on predicates.** The converter marks unions of predicates `recursive()`, so that a limit counts for each predicate as in GTOCore.

## Speed and parallels

- **Parallel Hatch:** large electric machines run as many recipes as the hatch allows. Core adds the hatches from UHV to MAX.
- **Coils:** parallels double for every 900 K. Machines refuse recipes hotter than they are. If their tooltip says so, each voltage tier above MV adds 100 K. Three take any temperature, as in GTOCore: Crystal Builder, Chemical Vapor Deposition and Integrated Vapor Deposition System. Test: `gto_machine_heat`.
- **Glass and casings:** a glass-tiered machine runs 4^(glass tier) recipes. The lowest tier in the structure counts, because GregTech Modern 8 does not report mixed tiers. A recipe that needs a higher tier says so.
- **Several recipes at once:** cross-recipe machines take a Thread Hatch. Each job picks its own inputs, mode and recipe.
- **Repairs:** electric and coil machines keep paid work while the structure is repaired and go on with the same output. Stopping or removing the controller ends the work.
- **Power amplifier:** one cover from LV to LuV makes an electric machine 1.5 to 4 times as fast for as much more EU/t.
- **Speed and energy modules:** used on a machine, they lower its duration or EU/t for good, down to 50%. Each use needs level 10 and up to 30,970 XP. Higher levels up to 100 give better results.

[ProductionModifiers](../../core/src/main/java/dev/gtoceum/core/api/machine/multiblock/ProductionModifiers.java) holds the bonuses of these machines. GTOLib's formulas are private, so the lowest values are choices of the port.

| Machine | Bonus |
| --- | --- |
| Chemical plant, polymerization reactor | 5% less time and EU/t per coil tier above Cupronickel |
| Physical vapor deposition | Time falls with the square root of the glass tier |
| Chemical vapor deposition | Time falls with coil temperature, down to 20% |
| Giant sintering array | Time × ln 900 ÷ ln (coil temperature): 91% at 1,800 K, 59% at 96,000 K |
| Thermo press, plasma condenser | Time ×0.9 per hermetic tier, or ÷1.1 per glass tier |
| Engraving laser plant | Parallel Hatches, and welding five times as fast. Precision engraving runs once at a time. |
| Vacuum drying furnace | Blast furnace heat bonuses while vacuum drying |
| Swarm core | Nano forge jobs in 5% of the time, then perfect overclocking |

[Mining controllers](mining.md) allocate work to individual sites. Their capacity depends on the number of heads, available power and the common server limits.

## Cleanrooms

Levels 1 and 2 are GregTech's cleanroom and sterile cleanroom. Level 3, the law cleanroom, is a GregTech cleanroom with law filter casings. Each level includes the lower ones. The sterile and law cleaning maintenance hatches give theirs to one multiblock.

For cleanroom recipes, the processing plant needs a cleanroom around it. It does not form with a cleaning maintenance hatch. In GTOCore it forms, but the hatch has no effect. Cleanrooms refuse the cleaning maintenance hatches and accept the environment control hatch. Test: `gto_plant_cleanroom`.

## Vacuum and gravity

- **Vacuum tiers** come from a part of the multiblock or a machine beside it. Electric pumps reach their tier plus one while they work. Steam pumps reach tier 1 after a minute, or 30 seconds at high pressure, which reaches tier 2 after another. The Vacuum Maintenance Hatch gives tier 4.
- **Gravity** comes from the Gravity Maintenance Hatch, which switches between 0 and 100.
- [Orbits and stations](space.md) can satisfy both.
- Sneak-use an open vacuum tube on a running pump to seal it.

**Maintenance hatches.** The load regulating ones change the recipe duration by a factor of 0.8 to 1.2, after overclocking. The environment control hatch has slots for a heater (273 to 4,800 K), a gravity hatch, a vacuum hatch and a cleaning hatch. The cleaning hatch has no effect in a processing plant. Without a heater it takes heat in through its front.

## Early industry

| Machine | How it works |
| --- | --- |
| Wind Mill Turbine | ULV to HV. Install a wood, iron, steel or carbon rotor by hand and keep 5×5 blocks behind it free. Height and weather matter. The rotor wears. |
| Large Steam Solar Boiler | Five blocks wide with 3 to 29 rows. Each open panel makes 15 mB of steam per tick in bright weather. |
| Leap Forward One Blast Furnace | Each of 2 to 32 layers adds two parallels. Heat builds up during work and shortens recipes above 400 K. It doubles, triples and quadruples the parallels at 1,000, 1,500 and 2,000 K. The chamber burns whoever is inside. |
| Large Steam Circuit Assembler | Put 16 equal circuits in a bus and sneak-use it to engrave. Sneak-use it with an item for double output at four times the time and steam. |
| Primitive Distillation Tower | Put a bucket in each heat hatch and keep the lower bath at 400 K or hotter. Fit an outlet on each product’s own floor, starting just above the controller. A blocked floor holds the whole batch unless you enable fluid voiding. |
| Steam Cracker | Fit two outlets and keep at least 1,000 mB in the heat hatch. The split ranges from all mild at 450 K to all severe at 1,200 K. Yield climbs from 400 to 950 mB per bucket over 40 uninterrupted batches. A replacement steam hatch must support the overclock already in use. |
| Steam multiblocks | 8 parallels at 1.5 times the duration, large ones 32 at 1.2. A large steam hatch allows recipes of 4, 16 or 64 times the usual EU/t, and up to 2, 4 or 6 overclocks on large machines. |
| Thermal Generator | ULV to MV. Burns furnace fuel, lava or creosote at 8 EU/t each, as many at once as its voltage allows. It takes no buckets. |
| Huge Item Import Bus | One kind of item. Recipes see the eight working slots, which refill from the reserve. |
| Integrated Ore Processor | Circuit 1 runs dry, 2 to 4 with distilled water, 5 to 7 with chemicals and 8 with magnets. The extension allows eight jobs. Sneak-use toggles duplicate recipes. |
| Large Algae Farm | Seed algae, colored halide lamps and biomass. Lamp color, seeds, glass and voltage set the growth. |
| Thermal Power Pump | Turns steam into as much water, by the biome and more in rain. Not in the Nether. |

## Water collection

All four machines use the biome at the controller and the same precipitation check. The first matching group sets the share of rated output.

| Biome | Share |
| --- | ---: |
| Nether | 0% |
| Ocean, beach, river | 100% |
| Jungle | 35% |
| Swamp or wet | 80% |
| Snowy | 30% |
| Plains or forest | 25% |
| Cold | 17.5% |
| Sandy | 17% |
| Other | 10% |

Local rain or snow multiplies the result by 1.5. The Primitive Water Pump rates 1, 2 or 4 buckets/s depending on its hatch. The Thermal Power Pump has a base output of 16 buckets/s and needs one mB of steam for each mB of water.

The MV Atmospheric Condenser collects up to 4 buckets/s before precipitation at 16 EU/t. It has a 16-bucket output tank. At full rate it uses 80 EU per bucket. In plains it collects 1 bucket/s in dry weather and 1.5 buckets/s during precipitation.

Build the Large Water Intake Station over nine water sources in a 3×3 square. Its 3×3×3 body takes one energy input, one maintenance hatch and one fluid output. The water sources stay in place. Insert an EV to MAX electric pump in the controller. Its tier sets the rated flow to one matching single-tank output hatch per second. An EV pump rates 128 buckets/s, yielding 32 buckets/s in dry plains or 48 during precipitation.

The station delivers every 5 ticks. It limits each batch to the space available and charges 10 EU per bucket, rounding power up to whole EU/t. Both electric machines pause when the output is full. The pack disables the Functional Storage water generator upgrade recipe and its unlock advancement.

## Parts

- The **steam vent hatch** holds the next recipe while its front is blocked.
- **Void output** parts delete what they take. Outputs go to the part with the highest priority first. The filtered ones take a GregTech filter.
- Feed water through an ordinary fluid input hatch. An EV single input holds 128 buckets. A separate EV Super Tank holds 32,768 buckets and can keep the hatch supplied through pipes. Each recipe still needs enough water in the machine when it starts. The Infinite Parallel Control Hatch and the Void Energy Hatch have no recipe.
- The **IO Mirror Hatch** copies an item, fluid or dual hatch of the same team in the same dimension. Link it with a data stick.
- The **rotor hatch** refills empty rotor holders of an idle mega turbine.
- The **Exhaust Fan** is a muffler that needs three free blocks in front.

## Generators

**Turbines.** GTOCore's large turbines give 2 times the voltage of their tier, rocket turbines 2.5 times and mega turbines 4 times that. A mega turbine needs rotors of one material. High speed mode triples the output, wears rotors ten times as fast and brings maintenance problems eight times as soon. With the auxiliary array, a large turbine makes twice and a mega turbine three times the power, and fuel lasts 1.2 or 1.3 times as long. All large turbines repair rotors with a magical coating and Mending from experience fluid.

**Large Semi-Fluid Generator.** It gives 2 times the voltage, or 4 times when boosted, and takes in 8 buckets of air a second through free intakes. The auxiliary chamber makes four times the power from three times the air. GregTech's own combustion engines need the air piped in.

**Lightning Rod.** EV to LuV. It catches strikes from a vanilla lightning rod on top and gives 256 A one tier lower. A strike at full charge overloads it.

**Bio-Oscillation Generator.** It takes a cluster or heart and a medium of the same or a higher tier, up to 64 items and a billion mB, and runs in cycles of 20 ticks. The machining tier limits the fuel. Energy control tiers 2 and 3 give 1.2 and 1.5 times the power. Connecting rods last 1,350 to 86,400 cycles. The Electric Stimulator spends points to boost it. Fuel only ages while the generator works.

### Thermal reactors

A reactor runs one load of fuel and multiplies its power. The multiplier is one over the share of energy it loses, half without a coolant.

| Reactor | Coolants: multiplier, most mB per second | Confinement plasma |
| --- | --- | --- |
| Large Naquadah | Liquid Helium ×16.7, 20. Sodium Potassium ×66.7, 10. Liquid Glacio Air ×250, 40. | None |
| Hyper | Liquid Glacio Air ×16.7, 40. Taranium-enriched Liquid Helium-3 ×66.7, 2. Gelid Cryotheum ×250, 2. | The one for the fuel, ×4 on top, peak 160%, 1 mB per ×16: Orichalcum for UEV, Enderium for UXV, Infuscolium for OpV, Metastable Hassium for MAX |
| Advanced Hyper | Taranium-enriched Liquid Helium-3 ×66.7, 4. Starlight ×250, 4. Cosmic Element ×1,000, 4. | Starmetal ×2, peak 145%, or Dense Neutron ×4, peak 175%, 1 mB per ×32 |

- Each second a reactor uses the strongest coolant of which it has enough. Helium, Sodium Potassium, Glacio Air and Helium-3 come back through an output hatch or are vented. Plasma for the whole cycle is taken at the start.
- Efficiency starts at 60% and reaches 100% at 40% heat. From 70% heat it climbs to its peak, 135% without plasma, between 80% and 90%, and then falls back to 100%. At the rated multiplier the core settles at 85%. Overheating does no damage.
- The output hatches and a cap in the window limit the power. A lower multiplier needs less coolant. A higher cap overdrives the reactor by up to 25% and overheats it.

Multipliers, flows, peaks and plasma are GTOCore's. The heat curve, warm-up time and overdrive limit are choices of the port.

## Processing

| Machine | How it works |
| --- | --- |
| Precision Assembler | Glass sets the parallels, casings cap the voltage. |
| Component Assembler | Casings set the highest tier, up to IV, or UV with the assembly module. |
| Nano Phagocytosis Plant, Molten Core | A module unlocks the other recipe types. |
| Bedrock Drilling Rig | Needs bedrock nine blocks below and breaks it in one of ten recipes. |
| Isa Mill | Needs the grind ball the recipe names, which wears with the parallels. The hatch hurts whoever opens it while the mill runs. |
| Blaze Blast Furnace, Cold Ice Freezer | 64 parallels in half the time. They use 10 mB of blaze or ice a second, twice as much per tier above MV. |
| Neutron Activator | A taller tower is faster but less efficient. Accelerators turn EU into 10 to 20 eV each. A recipe needs a kinetic energy inside its range. Graphite or beryllium dust takes away 10 MeV. Above 1,200 MeV it explodes. Sensors give a redstone signal. |
| Neutron Vortex | Checks the same range without using energy up. With the receiver it can run on EU: a fifth of the time at five times the sum of both limits in EU/t. |
| Biochemical reaction room, incubators | Run while the radiation hatches are within 5 Sv of the dose. A hatch uses a radioactive rod, a setting lowers the dose, and a redstone pulse clears it. Filters set the incubator's cleanroom level. |
| Flotation cell | Perfect overclocking, and eight jobs with the extension. |
| Large coke oven, steam tank | 8 parallels with a 32,000 mB tank, and 2,147,483,647 mB of steam. |
| Tree Growth Simulator | Sneak-use it with a GregTech axe or chainsaw. Speed, level and Efficiency save time, Fortune and chainsaws add yield. |
| Slaughterhouse | Circuit 1 for animals, 2 for monsters, or a spawn egg as target. Glass and voltage limit the loot. It makes experience fluid and leaves living mobs alone. |
| Boss Summoner | Asks Apotheosis for an invader at the world tier of its owner. |
| Rarity Forge | Turns four pieces of Apotheosis salvage and gem dust into the next grade, and upgrades pairs of gems. |
| Recycler, mufflers | A scrap box gives one result. Nine machines recover a product through their muffler. |
| Molecular Assembly Factory | One job at ULV and four per tier from LV. Its hatches hold 18 patterns. One takes AE crafting jobs, the other keeps a stock. |
| Advanced Fusion Reactor MK I | Stores 10 million EU per energy hatch, doubled by each of four modules. It keeps its startup heat between jobs. |

**Water purification.** The plant runs cycles of two minutes and powers its team's units within 32 blocks. It needs 1,000 EU to start. A unit treats as much water as the energy pays for, up to the limit in its window. The window and the portable scanner show the chance and what the unit wants.

| Grade | Unit | What it wants |
| --- | --- | --- |
| 1 | Clarifier | Works at 70%. Air and water wash its filter. |
| 2 | Ozonation | The more ozone, the better. Above 1,024,000 mB it explodes. |
| 3 | Flocculation | Polyaluminium chloride during the cycle |
| 4 | pH neutralization | Sodium hydroxide and hydrochloric acid to a pH of 7 ± 0.05 |
| 5 | Extreme temperature | Helium plasma above 10,000 K, then liquid helium below 10 K. Each swing adds 33%. Above 12,500 K the run fails. |
| 6 | High energy laser | The next lens when the indicator hatch signals |
| 7 | Degasser | The one fluid that the control hatch's signal names |
| 8 | Baryonic perfection | The pair of catalysts that the controller's signal names |

At the end of a full cycle, each unit holds any product that cannot fit in its outlet.
Empty the affected hatch to let that unit deliver the rest. The saved result survives a
restart. A blocked unit cannot take another charge or roll the same yield again. The other
units can keep treating water.

**Optical paths.** The Beam Access Hatch follows straight paths of up to 64 blocks. Use a hand on a redirector or semi-reflector to pick its side, and sneak-use the reflector to move 5% of the beam. A powered exciter beside a crystal doubles the beam for 2,048 EU per unit. The polarizer turns it by 45 degrees with circuit 1 and a bucket of chloroethoxyethane.

## Utilities

| Machine | How it works |
| --- | --- |
| Performance Monitor | Lists the eight slowest machines of the team in 3×3 chunks. Sneak-use it for the devices of the ME grid at its back. |
| Redstone Timer | Wait, pulse length and strength. Mode 0 always runs, 1 needs a signal and 2 none. A soft mallet stops it. |
| Crafting Station | Keeps its grid. One player at a time. |
| [ME Teleportation Endpoint](../pack/transportation.md#me-teleportation) | Travel between loaded endpoints of the same ME network. |
| ME Wireless Connection Machine | Two of them make a real AE cable, across dimensions too. Link them with the configurator. |
| Super Storage Integrator | Holds super or quantum chests and tanks behind a vault hatch. The lowest casing tier multiplies the capacity. Taking containers out can block input but never output. |
| Wireless Charger | Charges the equipment of its team nearby. With an HV field generator it also charges inventories with a charging cover on the same ME network. |
| Energy Injector | Charges one item per job and keeps its other data. |
| Industrial Platform Deployment Tools | 37 layouts, paid with industrial components. Use it to start or pause, and sneak-use it to cancel without a refund. An obstacle or an unloaded chunk pauses the work. |

### Machines without a use

The God Forge turns its ring for 100 mB of water a second and the Large Hadron Collider is only a structure. The Solar Storm Aggregation Reactor, the Plasma Centrifuge and the Plasma Extraction Tank have no recipes. None of the five makes anything or can be crafted, and neither can they in GTOCore.

These can be crafted, but do little or nothing:

| Machine | In this pack | In GTOCore |
| --- | --- | --- |
| Rolling Mills, LV to OpV | No recipes. Only the IV and UHV ones are needed, as parts of the Large and Heavy Rolling Mills. | Make plates, double plates and dense plates |
| Cluster Mills, LV to OpV | One recipe, which makes 4 Mica Insulator Foils from a sheet | Also make foil from plates |
| Large and Heavy Rolling Mills | Only the recipe of the Cluster Mills | Have the recipes of both mills |
| Ion Activity Sensor | No machine takes it. | The same |
| Exhaust Fan | An LV muffler hatch that needs three free blocks in front instead of one | Lets out the smoke that Normal Muffler Pipes bring from the muffler hatches |
| UV Overclock Hatch | Halves the time per fourfold EU/t, as machines do without it. The hatches help from UHV on. | Helps, because machines without a hatch take 55% of the time |

GTOCore's recipe loaders write the recipes of the mills for every material. The pack keeps [GregTech's loaders](recipes.md#gregtechs-own-recipes), which give these parts to the Bending Machine.

## Arcade and trading

A Palm-Sized Bank opens a wallet with 37 technician coins and sells membership cards for 15. A card in a Trading Station lets its holder, and whoever they share it with, trade from that wallet. The first station is crafted from a card. Later tiers are bought in the station.

- **Voltages:** handing in a machine hull unlocks the energy trades of its tier. The LV hull also unlocks the LV Super Tank and Super Chest.
- **Energy** comes from the arrays of the station's [ME network](power.md). A trade moves all of its energy or does not happen.
- **Lunea** must be discovered by the team before it can make the oxygen module. GTO uses a quest for that.
- **Coins** come from loot, games, the weekly check-in and the Virtual Coin Miner. Both slot machines return about 95%.
- **Turkish Blocks:** a new row leaves two to five cells empty, fewer on higher levels. GTO rounds these odds down, so that it almost never leaves five from the 20th row on.
- **Overseer Coke:** jump on a working single-block machine after a drink to advance its recipe. The first tiers are loot. The canner makes the small ones from Lunea cheese, golden apples and cider.

Goods of missing mods are left out. Pipes cannot reach the station, as in GTO, and it has no tanks, because no trade uses fluids.

## Tooltips

Machines show brief tips in a layout of core's own (`api.tooltip`): first the numbers, then what one has to know to build and run them. GTOCore's stories and the details are in the [Machine Catalog](../pack/quests.md#catalogs). The last line says so in the pack, where FTB Quests is installed. The converter moves the wording to `localization/gtoceum_tooltips/`, under [GTOCore's licenses](../../localization/README.md#texts-from-gtocore).

- `BRIEF` in `scripts/port/tooltips.py` lists the lines of GTOCore's tooltips that stay. A tooltip that is not in it keeps all its lines. `LEFT_OUT` has lines that go from everywhere else. Run `port-machines` after a change.
- `localization/gto/<language>/tooltips.yaml` holds the lines that this port words differently, because they are shorter here or the machine works differently. Run `port-lang` after an edit.
- A text with the key `gtoceum_core.machine.<ID>.tooltip` needs no code. GregTech shows it below the name of the machine.
- `VALUES` in `scripts/port/tooltips.py` has the values for GTOCore's difficulty settings.
- 18 multiblocks have no brief tip yet and only show the line about the catalog: Alchemy Cauldron, Analysis and Research Center, Artificial Star, Dyson Sphere Launch Silo, Evaporation Plant, God Forge, Industrial Altar, Large Gas Collector, Large Hadron Collider, Large Perfusion Device, Large Steam Storage Tank, Liquefaction Furnace, Mana Beam Assembler, Mana Infuser, Processing Encapsulator, Pulse Machine Maintenance Pedestal, Rocket Assembler and Rune Engraving Chamber.
- The test `gto_machine_tooltips` checks that every line has a text with the right number of values in both languages, that no tooltip has more than 16 lines and that the catalog has a page for every multiblock.

## Other differences from GTOCore

- GregTech's simple machines and generators keep GregTech Modern 8's overclocking, screens and efficiency.
- Structure previews do not turn rotor holders outward.
- Machines without rotation cannot be turned upwards either.
- The turbines have no multiplier regulator, which belongs to GTOCore's expert preset.
- The slot of a radiation hatch is not an input of its multiblock's recipes.
- The neutron activator shows status lines instead of a flow page and only uses moderator dust when there is energy to absorb.
- A purification unit uses all its hatches together. Clarifier and ozonation only spend their boosting water when a cycle starts.
- [Machine effects](../pack/rendering.md#machine-effects) have simpler shapes.
