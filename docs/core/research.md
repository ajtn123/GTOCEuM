# Research

Core has GTOCore's tech tree with 153 nodes at the normal preset. `port-recipe-types` and `port-recipes` convert it into `ResearchBranches.java` and the conditions of the recipes. The [research audit](../progression/research.md) checks that every node can be reached. Tests: `gto_research`, `gto_research_queue`, `gto_research_branches`, `gto_research_export`, `gto_research_yield`, `gto_storage_research`, `gto_thermal_research`, `gto_energy_sampling`, `gto_optical_samples`, `gto_automated_scanning`.

## Scanning and points

1. Put a Sample Crystal and an item or 1,000 mB of a fluid into a GregTech scanner. A scan takes 400 ticks at 8 EU/t plus 8 EU/t per byte. Crystals hold 4 KiB to 4 GiB.
2. A Sample Analysis Station uses up the crystal and gives its points to the team, for EU and computation. Its holder must face the same way as the controller.

Forms of the same material share their first scan. A repeat gives one sixteenth of the points, rounded down. Scan the EV Data Access Hatch for the Data Bank and the LuV Scanner for the Sample Analysis Station.

Progress belongs to the FTB team, or to the player without one, and is saved with the world. The intelligent scanning platform reads one unknown sample per cycle, and its ME proxy skips known ones. The analysis and research center takes half the time.

Outputs of assemblers, circuit assemblers, assembly lines and the assembler module give four assembly points where GTOCore names no other reward. Component casings need the research of their components and the casing before.

**Commands:** `/gto_research` shows points and data centers, `/gto_research <page>` the nodes. `/gto_research tree [node]` opens the searchable tree, `/gto_research info <node>` shows what a node needs and gives. [Research quests](../pack/quests.md) and JEI open the same view.

## Research data centers

The Research Data Center needs a scan of the Data Bank, 14 data storage points and 120 computation points. Computation points come from a Computational Sampling Holder in a running High Performance Computation Array (HPCA): every five seconds the square root of its active capacity.

`/gto_research start <slot> <node>` assigns a formed center, `/gto_research cancel <slot>` releases it. A center needs computation, power and 100 mB of PCB coolant every 20 ticks. Unloading it pauses the work, breaking it frees the slot, and the team keeps the finished part.

- **Limit:** 16 CWU/t with LuV glass, doubled per glass tier.
- **Data:** bio, black hole and virtual universe hatches have 25, 36 and 49 slots. Each different GregTech recipe on their carriers adds 1% to the limit.
- **Overclocking** (needs Bioware Supercomputing): a center with a limit of 16 can take 32 when the network offers 48, or 64 when it offers 144.
- **Discounts:** scanning the fusion reactor of the tier before saves 92% of the work for tiers II and III. A team can always pay the full price.

GTOCore's bonus for the cached load of a computer is not ported.

## Assembly line templates

A team that knows a technology still needs its recipes on a carrier in the assembly line's data hatch.

1. Scan an IV field generator to unlock basic assembly line components, and build the IV Recipe Exporter.
2. Put a blank data stick into the powered exporter. Look at it and run `/gto_research export electric_motor_luv`. Tab completes the names. It takes 600 ticks. With a formed Research Data Center, hold one blank carrier and use the same command for an instant copy.
3. Put the carrier into the data access hatch. Carriers from the data module up only work in a data bank with an optical or [wireless](#wireless-data-and-computation) connection.

Carriers go from data stick, orb and module to Neural Matrix, Atomic Archives, Obsidian Matrix, Closed Timelike Curve Guidance Unit and Microcosm, which the Quantum Force Transformer makes. Each holds one recipe. A scanner copies it to a blank carrier of the same kind. Teams can share carriers, and machines of a removed or unpowered one start no new recipes. The nine MAX components have long names such as `suprachronal_assembly_line/max_electric_motor`.

With GregTech's research switched off, the unlock of the owner's team is enough. Other recipe types always check the team.

## Sampling

Sampling holders collect points of a domain for one team while a machine works:

| Domain | Machine | Condition |
| --- | --- | --- |
| Computation | HPCA | Active capacity |
| Energy | Mega turbines, large and hyper reactors | Runs above 4,194,304 EU/t after 900 ticks without a break. The holder needs a power output of its own. |
| Catalysts | Chemical plants and complexes | Catalysts in use |
| Interstellar | Space Elevator engineering module | Its batch work |
| Biology | Space Bio Research Module | Its recipes. Scanning stem cells gives points too. |
| Optics | Optical Resonance Testing Platform | A beam |

**Data Storage Testing Plant.** It uses up an AE2 cell component on circuit 1. Give it a network of its own: **items it takes in are destroyed.** Analysis takes 400 ticks and 20 more per unit of fragmentation. Points grow with the kinds of items, the fill level and the capacity.

**Thermodynamic Analysis Platform.** Fill both heat hatches with at least 1,000 mB, start within 10 K of balance and change the difference before the 600 ticks end. Basic hatches stop at 850 K, advanced ones at 3,600 K. A hatch beside a machine also meets the heat conditions of recipes. Liquid helium at 4 K serves the two fuel recipes below 10 K.

## Wireless data and computation

Put a transmitter into a data bank or computer and a receiver into the machine. Both must be loaded, formed and of one team. A screwdriver goes through 16 channels, sneaking goes back. The data bank needs power, and computation is what the provider has at that moment.

## High-performance computing

NICH, GWCA and Stellar parts go into GregTech's HPCA. Four parts of one grade make one of the next, from advanced computation components and active coolers on. Processors also take two field generators, four data modules and solder, coolers four pumps and PCB coolant.

| Grade | Assembler | CWU/t per processor | Idle / peak EU/t | Cooling per pair | Peak PCB coolant per cooler |
| --- | --- | ---: | ---: | ---: | ---: |
| NICH | UV | 64 | 30,720 / 491,520 | 16 | 16 mB/t |
| GWCA | UHV | 1,024 | 491,520 / 7,864,320 | 256 | 64 mB/t |
| Stellar | UIV | 16,384 | 7,864,320 / 503,316,480 | 4,096 | 512 mB/t |

Use one cooler of the same grade per processor. It draws the idle power of the processor. Three Stellar pairs give 49,152 CWU/t for 1,533,542,400 EU/t and 1,536 mB/t of coolant and leave three places for heat sinks or a bridge. Larger networks need bridges and network switches. The test `gto_optical_grid` runs 36 such arrays.

The supercomputing center takes GregTech's components with cooling and casings of the same tier. Leave room for its spent thermal conductors.
