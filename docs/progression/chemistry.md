# Choosing a chemical production line

Count complete charges and keep any remainder for the next run. The tables use recipe EU and
the sum of the machines’ working ticks before overclocking, discounts and parallel execution.
A pipeline can finish sooner by running different machines at the same time. The totals omit
machine construction, idle power and production of the listed starting materials.

The [line tests][line], [bauxite test][bauxite] and [factory comparisons][choices] use the actual
catalog batches. They debit inputs before crediting outputs, track the stock needed to start
and give no credit for chance products. The [route audit][audit] covers the recipes that are
actually installed, their conditions and their automatic copies.

## Updating existing batches

Check the quantities shown in JEI before reusing a stocking pattern. The ordinary
Chemical Reactor and its automatic large copy use the same charge.

| Recipe | Check in the installed line |
| --- | --- |
| Acetylene | Three calcium carbide dusts and 2,000 mB of water yield 1,000 mB of acetylene and three calcium hydroxide dusts. The old byproduct count was five. |
| Ethylene sulfide | Supply 14 phosphorus pentasulfide dusts, 10,000 mB of acetyl chloride and 10,000 mB of succinaldehyde. The doubled batch takes 420 ticks at 480 EU/t. Allow space for 14 phosphorus pentoxide dusts, 10,000 mB of product and 20,000 mB of diluted hydrochloric acid. |
| Rhodium triphenylphosphine chloride catalyst | Load 16 dusts onto one base in a cleanroom. The Assembler takes 32 ticks at 120 EU/t with the updated material composition. |
| Terephthaloyl chloride | Provide two output slots for the 112 dusts. One holds 64 and the other 48. |

## Soda ash and bauxite

The two soda ash routes spend five calcite and four salt dust to make six soda ash and three
calcium chloride dust. The split line needs a starting stock of 2,000 mB each of ammonia and
water plus 1,000 mB carbon dioxide. Recycle them through the line. The furnace requires
1,500 K and combines the work.

| Scope | Retorts and reactors, ticks | EU | Blast furnace route, ticks | EU |
| --- | ---: | ---: | ---: | ---: |
| One soda ash cycle | 1,220 | 137,400 | 120 | 14,400 |
| One 16,000 mB bauxite cracker charge through recovery | 22,500 | 4,175,680 | 13,700 | 3,191,680 |

For the second row, eight cycles supply four slurry mixes. Either 128 crushed bauxite or
128 washed bauxite gives 96 aluminium dust, 80 rutile dust and a net return of 2,000 mB
water. The line requires all 40 calcite dust up front. Keep space for their return. The
three gallium rolls per sludge charge remain independent. The integrated route saves
984,000 EU on this comparison. The split route also makes its intermediate products
available to other machines.

The [steel reactor test][steel] takes two salt dust and 1,000 mB each of ammonia, water and
carbon dioxide at 350 K and 300 kPa. The pressure limit changes the bicarbonate step from
400 ticks at 120 EU/t to 475 ticks at 98 EU/t. That is 46,550 EU for six sodium bicarbonate
and two ammonium chloride dust. Allow 150 extra ticks for the two charges in one split cycle.

Coils change the bill again. With Eternity coils and no overclocks, both the Cracker and
Large Cracker draw 96 EU/t for 500 ticks on the slurry stage. That is 48,000 EU instead
of 240,000 EU. Both still need 1,000 mB of steam and return 16,000 mB of cracked slurry.
The [same test][coils] checks the Electric Blast Furnace on aluminium with those coils.
It needs at least 1 EU/t and cannot start on an empty energy hatch.

## Upgrading a Cracking Unit or Large Chemical Bath

Choose a layout in the controller preview or Construction Terminal. Place the fitting directly
behind the controller, one block into the structure. Build the entire shell shown for that
layout. The controller checks the fitting and shell together.

| GT8 controller | Fitting | What the line can run |
| --- | --- | --- |
| Cracking Unit | Large Cracking Bank | Cracking with a Parallel Hatch. Hotter coils reduce power draw to a minimum of 20% of the original rate. |
| Cracking Unit | Cracking and Pyrolysis Hub | Cracking and pyrolysis together. Coil temperature sets the parallel limit. Use a Thread Hatch to run independent jobs. |
| Large Chemical Bath | High-Capacity Washing Section | Chemical bathing and ore washing together. A Parallel Hatch increases the batch size. A Thread Hatch adds independent jobs. |

For two independent jobs, use two programmable input hatches and set each to its own
recipe type. Give both jobs output space and enough power to run at the same time.
The Hub uses its coils for parallel work. Budget the full recipe power for each parallel.
The ordinary Cracking Unit and the Large Cracking Bank share the coil discount.

**Upgrading an existing world.** Leave the former Large Cracker, Cracker Hub or Mega Bath Tank
in its original position. It becomes the fitting. Place the matching GT8 controller one block
in front, facing out. Use an idle controller so it can take over any paid work. Keep the old
shell and inventories. A paid job waits for the layout that started it if you remove the section.
To finish the batch, restore that layout before changing modes or dismantling the line.

The Magnetic Energy Reaction Furnace still gates Cosmic Singularity production. Wood
Distillation still uses its own controller and separate liquid and gas outlets.

## Steam cracking

Keep a full 1,000 mB in the heating bath and leave room for both cuts. The
[Steam Cracker test][steam] runs 42 consecutive naphtha charges at 500 K.
Each 1,000 mB charge takes 200 ticks and 12,000 mB of steam. The first returns 26 mB
severe and 374 mB mild. After 40 completions the combined yield stays at 950 mB.
Running out of feed resets the next charge to 400 mB.

At 693 K the machine takes two charges together. The mild and severe cuts need
separate tanks even for a single charge. If the controller reports insufficient
fluid output space, check both tanks. Even 1 mB of water in one of them can
prevent startup. The machine leaves the naphtha and steam untouched.

Dropping below the starting temperature pauses both charges without spending
more steam, even when the bath could run a new, cooler job.
Restoring the temperature completes the original split for a total of 24,000 mB of steam.
Once the job is fully paid, only the outlets need to clear.

With one overclock on a large steam hatch, one charge takes 100 ticks at 120 EU/t.
Replacing the hatch after ten ticks leaves 21,600 mB of steam to pay. A standard
hatch can hold that much steam, but it cannot run the overclock. Fit a large hatch
to resume. Lowering the overclock setting applies to the next charge.

## Distillation outlets

Install one fluid output per cut, in recipe order from the floor above the
controller. In the primitive tower, give each heat hatch at least 1,000 mB and
keep the lower bath at 400 K or hotter. Distilling 576 mB of water this way
returns 520 mB of distilled water. The tower needs no EU.

Acetone needs two floors. Each bucket yields 1,000 mB of ethenone on the first
and 1,000 mB of methane on the second. With fluid voiding off, removing the
methane hatch holds both products. Empty space elsewhere in the tower cannot
collect the methane. Restore the outlet and clear any incompatible fluid to
release both products once.

## Brine and distilled water

Each option produces two salt dust per 1,000 mB of fresh salt water. Start the evaporator
with 2,000 mB. The press returns 1,000 mB of salt water for the next charge.

| Route | Water collected | Ticks | EU |
| --- | --- | ---: | ---: |
| LV Compact Evaporator at 390 K and 100 kPa, then Filter Press | 1,000 mB distilled | 223 | 4,483 |
| Dehydrator | None | 160 | 4,800 |
| Centrifuge | 1,000 mB ordinary | 51 | 1,530 |

If the feed is already ordinary water, a still processes 2,880 mB in 576 charges, returning
all 2,880 mB distilled for 92,160 EU in 9,216 ticks. Five tower charges take 800 ticks and
96,000 EU, returning 2,600 mB distilled. The other 280 mB are lost.

## First PTFE lining

Use two ordinary reactor charges of chloroform followed by one tetrafluoroethylene charge.
The highest requirement is 240 EU/t, within HV. This part uses 120,000 EU in 640 ticks
and returns 12,000 mB hydrochloric acid. The direct large-reactor route produces the same
net amounts in 540 ticks at 7,680 EU/t. It requires a lining.

In the ordinary reactor, use circuit 1 and 700 K at 600 kPa for the polymer step. Each
144 mB charge consumes 1,000 mB of process gas. From a 1,000 mB batch of monomer, six
complete charges leave 136 mB. Keep that remainder. Both lines cost 148,800 EU in 1,600
ticks including monomer production.

| Gas | PTFE from the first six charges | PTFE from 18,000 mB monomer, 125 charges |
| --- | ---: | ---: |
| Air | 864 mB | 18,000 mB |
| Oxygen | 1,296 mB | 27,000 mB |

## Rare earths

Start with 1,000 mB concentrated rare-earth chloride solution and one bucket of the first
resin. Strip each loaded resin in the Electrolyzer and return it before the next capture.
The first stage leaves enriched liquor, then diluted liquor. Engraving the initial resin
is a separate up-front cost.

| Choice | Guaranteed outputs besides returned resin | Ticks | EU |
| --- | --- | ---: | ---: |
| Same target at all three stages | Three target metal dust, 9,000 mB chlorine | 720 | 243,302,400 |
| Three targets, one resin stock per target | One dust of each metal, 9,000 mB chlorine | 720 | 243,302,400 |
| One capture, then two centrifuge charges | One target dust, 3,000 mB chlorine, two small dusts of each of 17 oxides and 1,000 mB red mud | 160 | 41,779,200 |

The centrifuge needs room for all 17 solids at once. Converting oxides to metal costs extra.

## Trinium

At 28 trinium compound dust, two direct Electrolyzer charges return six trinium, six actinium,
eight selenium and eight astatine dust for 35,232,153,600 EU in 1,120 ticks.
The 9,400 K furnace route supplies two 2,000 mB wet charges. Combine the hydroxides on
one matrix and run both Mixer charges. At that point the line has a saturated matrix,
6,000 mB of feed for drying, eight astatine, 24 selenium oxide and 24 sodium sulfide dust.
It has spent 87,427,200 EU in 2,455 ticks. Include the later separation and drying steps
before comparing the price of finished metal.

## Tuff, gallium sulfide and Uelibrium

The Macerator turns one ordinary tuff block into one dust for 300 EU. Electrolyze
three dusts for two ash and one potassium feldspar. This works with the tuff
from the Natural History quest even in worlds without tuff-host ores.

Choose where to send naquadria waste. At 1,920 EU/t the Centrifuge spends
8,000 mB in 1,600 ticks to collect two gallium sulfide dusts. Together these
give one gallium and one sulfur in the Electrolyzer. The same waste pays for
four Distillation Tower batches. Choose the tower to recover 1,000 mB of
naquadria solution and 400 mB of enriched naquadah solution with four
independent 80% chances of trinium sulfide.

Wash Saturn Ring Regolith with sulfuric acid. Centrifuge 16 asteroid fragment dusts
with 1,000 mB of cosmic dust dispersant for 600 ticks at 122,880 EU/t. The
dense fraction yields one Uelibrium dust alongside 15 stone dusts. Smelt the
dust at 7,420 K and cool the hot ingot with liquid helium in a Vacuum Freezer.
For the metals that require high current upstream, see
[power for the last catalysts](survival.md#power-for-the-last-catalysts).

## Rocket fuels

Each row compares the final mixing or refining step at the same finished volume. The Mixer
starts with processed intermediates, while the Refinery consumes a different set of feeds.
The [space guide][space] lists tank sizes and launch costs. The [catalog GameTest][live]
checks the actual fluid accepted by each drive when Stellaris is installed.

| Drive | Grade | mB | Mixer charges | Mixer ticks | Mixer EU | Refinery K | Refinery ticks | Refinery EU |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | Rocket Fuel | 36,000 | 12 | 720 | 11,520 | 5,200 | 1,600 | 3,072,000 |
| 2 | RP-1 | 4,000 | 4 | 64 | 122,880 | 6,300 | 1,200 | 2,304,000 |
| 3 | Dense Hydrazine Fuel Mixture | 8,000 | 8 | 2,560 | 614,400 | 7,400 | 800 | 1,536,000 |
| 4 | CN3H7O3 | 4,000 | 4 | 800 | 1,536,000 | 8,200 | 1,200 | 9,216,000 |
| 5 | H8N4C2O4 | 12,000 | 12 | 5,760 | 11,059,200 | 9,000 | 2,000 | 15,360,000 |
| 6 | Cryogenic | 8,000 | 8 | 2,560 | 19,660,800 | 11,800 | 6,400 | 196,608,000 |

Drives 7 and 8 use Stellar Energy Rocket Fuel. The 14,400 K Refinery charge takes
8,000 mB of CN3H7O3, 12,000 mB of Dense Hydrazine Fuel Mixture and 4,000 mB of
RP-1 alongside the other required ingredients. Including the 24 Mixer charges for
those grades, 40,000 mB costs 59,412,480 EU in 12,704 ticks.

[line]: ../../mods/gregtech-chemistry/src/test/java/cc/aoii/chemistry/reaction/ProductionLineTest.java
[bauxite]: ../../mods/gregtech-chemistry/src/test/java/cc/aoii/chemistry/reaction/BauxiteReactionsTest.java
[steel]: ../../core/src/gameTest/java/dev/gtoceum/core/LargeReactorTest.java
[coils]: ../../core/src/gameTest/java/dev/gtoceum/core/api/pattern/CoilPowerTest.java
[steam]: ../../core/src/gameTest/java/dev/gtoceum/core/SteamCrackerTest.java
[choices]: ../../mods/gregtech-chemistry/src/test/java/cc/aoii/chemistry/reaction/FactoryChoicesTest.java
[audit]: routes.md
[space]: ../core/space.md#rocket-fuel
[live]: ../../core/src/gameTest/java/dev/gtoceum/core/ChemistryCatalogTest.java
