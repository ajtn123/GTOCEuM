# Research route

How research keeps up with production. [Research](../core/research.md) explains the machines and the tree itself.

The pack has one preset, normal. GTOCore's expert costs and recipes are not in it. All 153 nodes keep GTOCore's prerequisites, carriers, points and computation, including the discounts after a scan. `.\dev.ps1 audit-research` compares them with the checkout and the loaded recipes.

One thing to scan differs. Cybernetic exoskeleton asks for a bioware processor instead of a prototype heart, because the pack has no [organs](../core/organs.md).

Every scan that lowers a cost can be made before the node is unlocked. `.\dev.ps1 audit-discoveries` locks each node and looks for a way to its sample.

## First production

- Points belong to the team and add up. Each kind of material pays more on the first scan.
- A scan that removes all the work of a node can open a branch before the team has a data center. One that only lowers it cannot.
- Without discounts, all nodes together take 71,968,057,040 CWU. With every discount it is 19,297,364,021.
- A newly surveyed planet gives two to the power of its tier in Interstellar Engineering, once. Pelara gives nothing. The first Space Elevator takes 400.
- **Wetware:** its Biology points need a scanner above ZPM, and the usual UV scanner contains a wetware mainframe. A ZPM assembler can make a UV scanner from two ZPM scanners, a UV hull, two ZPM sensors and emitters, eight UV crystal mainframes, two YBCO cables and 1,152 mB of Indalloy 140 instead.
- **UHV scanner:** the first biology cluster and the laser diode need more voltage than a UV scanner has. Two UV scanners can be rebuilt into a UHV scanner before UEV circuits exist.
- The first biology cluster needs 81,920 bytes and pays 20 Biology, then one each time. Reaching 128 this way takes 109 scans. The laser diode needs 131,072 bytes and pays two Optics once. Both fit an MK II crystal.
- **Crystals MK IV and V:** GTOCore only has the last step of their recipes. Core adds the components, from the exotic and cosmic circuit boards.

## In the game

The research tree names missing prerequisites, missing points and what to scan. Gold numbers are points that can still be earned while the computation runs. `/gto_research tree <node>` opens a node, and in JEI the research line of a recipe shows the same. [Quests](../pack/quests.md#authoring-tasks) can ask for a node.
