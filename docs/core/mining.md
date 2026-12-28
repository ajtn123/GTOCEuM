# Mining

A mine removes blocks from a finite area. Shafts leave most of the surrounding rock in place.
An open pit removes the rock between the surface and the ore, so plan for a much larger volume of spoil.
Both methods can recover native ores, named varieties and specimens when the head reaches them.

## Start a mine

1. Use a **regular compass** on a powered miner or a formed controller. Keep the compass in your main
   hand while using the planning screen.
2. Choose **Shaft** or, from MV on a suitable machine, **Open pit**. The shaft follows the drill axis.
   A reversed large miner can drive a raise upward. The default pit starts one block below the controller,
   with its near edge two blocks in front.
3. To choose a pit centre, sneak-use the compass on the ground first, then select **Marked site**.
   The marked block is the centre of the first layer. Mark it again to clear the selection.
   Remote controllers require a mark for either method. The latest mark lasts for the play session.
4. Set the radius, depth and optional limit on ore blocks. **Review plan** saves the order without
   removing any blocks. **Outline** shows the boundaries for ten seconds in the target world.
5. Use **Survey** to sample the site, then **Report** to review the results. **Start** authorizes
   excavation. The machine exports spoil and actual drops to its normal output. Keep that output clear.
6. **Pause** stops a job at its current position. An ore limit pauses after the chosen number of ore
   blocks, independent of Fortune or spoil. Increase the limit or clear it before resuming.
   **Forget site** permanently discards its record, including any remaining backfill.

A shaft opens a vertical access column. Each horizon gets connected galleries to the ore encountered
by the scanner. A digital miner's filter controls which targets it seeks. A filtered ore directly
in the way stops the head, as does a liquid it cannot handle. Clear the obstruction, change the filter
or pump the liquid. An empty bucket changes a digital miner's fluid mode.

## Open pits and backfill

Each bench is four blocks deep. The next bench steps in two blocks on every side. The gantry travels
back and forth along rows, then moves down one layer. The moving parts are a client-side indication
of real cuts. They have no collision or block footprint.

For example, radius 8 and depth 12 give three benches 17, 13 and 9 blocks wide. A solid site contains
**2,156 blocks**. If the pit crossed six air cells and the player placed two blocks in the cut
afterward, full restoration would consume **2,148 blocks**.

- Put a chest, barrel or other item inventory directly against the controller. In the planning screen,
  cycle **Feed** to the side touching that inventory. Directions are absolute. The default is the top.
  For a remote job the inventory stays at the controller.
- Supply any mix of placeable single-cell block items. The machine uses one item per successful
  placement. It tries other slots when a block cannot go in that cell. A gravity block needs support.
  Multi-cell placements are rejected. Refill the inventory or substitute a suitable block to continue.
- Select **Backfill when done** to restore the pit on exhaustion, or **Leave open** to keep it.
  **Backfill** can also close a partly excavated pit. Confirm **End cut** to stop digging permanently
  and begin restoration. A quota pause by itself does not close the pit.
- Backfill works from the bottom up, using the exact record of successful removals. It skips natural
  cavities and occupied cells. It never recreates the original ore. Power and the rig's normal
  drilling inputs are still required. A blocked placement leaves its item and work position intact.

## Finding deposits

| Equipment | Information |
| --- | --- |
| Surface indicators and prospectors | Follow clues on the ground and look for actual nearby ores. |
| Steam miner | A sample down the central column lists the minerals encountered. |
| LV and MV | Survey the whole planned envelope for mineral names. |
| HV and above | Estimate the initial deposit from loaded chunk records, then survey live ore and rock counts and an 8 × 8 density map. |
| IV and above | Switch between eight depth slices. The first slice starts at the top of a pit or at the entrance to a shaft. |
| ZPM Satellite Control Center | Use a compass at the formed, enabled centre. Hold a destination chip or Dimension Data in the off hand, or leave it empty for the local world. |

The satellite looks in the surrounding nine 768 × 768 cells, using a matching mark as the search
centre when available. It predicts [industrial deposits](ores.md#distribution) from geology alone.
Terrain can interrupt the bed and previous visitors may already have mined it. It cannot authorize
excavation. A survey is a snapshot and lists up to twelve major minerals. The report, initial
counts and satellite leads omit collectibles. Ores are checked again at the moment of extraction.

## Capacity and supply

| Machine | Sites | Simultaneous heads | Maximum radius | Inputs |
| --- | ---: | ---: | --- | --- |
| Low / high pressure steam | 1 | 1 | 4 / 6 | Steam and a free vent |
| LV / MV / HV electric | 1 | 1 | 8 / 16 / 24 | EU |
| LV / MV / HV digital | 1 | 1 | 16 / 32 / 64 | EU |
| Large miner | 1 | 1 | 24 / 40 / 56 | EU and drilling fluid |
| Digital multiblock | 1 | 1 | 128, limited by the framework and energy tier | EU |
| Deep Geological Drill | 1 | 1 | 16–128 by effective tier | EU, shaft only |
| Remote Mining Controller | 2 | 1 | 48 | EV or higher and 10 mB/t drilling fluid per working head |
| Regional Mining Controller | 8 | 2 | 96 | ZPM or higher and 25 mB/t drilling fluid per working head |
| Planetary Mining Network | 24 | 4 | 128 | UHV or higher, no drilling fluid |

A controller and its targets can be in different worlds. Keep reusable **Dimension Data** for each
remote world in an item input bus. Make it in a World Data Scanner in that world. The local controller
must remain loaded and enabled. Mark, review and start each additional site separately. The queue
can move another site to the front. A stalled order allows other active sites to advance.

The controller saves a key. Per-dimension [mine records](../../core/src/main/java/dev/gtoceum/core/api/mining/MineBook.java)
store the actual orders. A normal unload preserves progress. If the owner's team replaces a controller
at the same coordinates, opening it with the compass recovers its orders paused. Recheck the machine,
supply and footprint before resuming.

The planning screen gives the maximum rate per head. At 20 TPS a low-pressure steam miner can cut
half a block per second and a high-pressure miner one block per second. A standard MV miner can cut
two shaft blocks or eight pit blocks per second. The pit spends most of its work on overburden.
Digital machines double the basic rate at the same tier. A full output or a buffered ME delivery
stops excavation before the next block is removed.

[Server limits](../../core/src/main/java/dev/gtoceum/core/api/mining/MineBudget.java) cover all dimensions
together. Each tick allows up to 16,384 inspected positions, 128 edits and two new temporary chunk
requests. IV and higher machines and remote controllers can request a working chunk. Earlier local
machines wait until players or a loader supply the chunk. The temporary tickets expire after 80 ticks.
Protected cells, unbreakable blocks, block entities and unknown building materials stop the cut.
Additional natural ground can be included in the [overburden tag](../../core/src/main/resources/data/gtoceum_core/tags/block/overburden.json).

## Other ore sources

- [Ars Meteorites](../forks/ars-meteorites.md) builds a physical meteorite paid for with Source.
  A compass opens the size and target controls. Planetary mixes require the reusable attunement
  and matching Dimension Data on two separate Arcane Pedestals touching the brazier.
- The [Space Elevator](space.md#space-elevator) can return five specific ores. All lifts together
  deliver at most one shipment per team per 6,000 ticks.
- The [Eye of Harmony](space.md) retains its late-game dimension simulation and resource rewards.

The mineral shop offers and vein essences have been removed. Orechids turn rock into other rock.
The Extra Botany infusion takes an iron ingot and gives quartz. Fluid wells, gas collectors and
ordinary processing of mined material follow their own rules.
