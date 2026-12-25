# Item and block behavior

The normal preset uses GregTech Modern, AE2 and the installed space mods alongside the core registry. An entry in the item converter’s omission list can have a working equivalent in a fork or another registry. The same is true of plain data items whose behavior belongs to their machine.

## Field tools and covers

| Item | Player action | Result |
| --- | --- | --- |
| Grass Harvester | Craft with three flint and two sticks. Use on short or tall grass, seagrass or ferns. | Each harvest spends one of 128 uses. Wheat seeds have a 90% chance, beetroot seeds 10% and melon seeds, pumpkin seeds, potatoes and carrots each 0.5%. A blocked harvest leaves the plant and tool intact. |
| Cover Inspector | Sneak-use on a machine or GregTech pipe. | Shows installed covers by face, including the current temperature of an attached Heat Interface. |
| Air Vent | Place on an exposed face of a fluid input. | Collects 200 mB of local air once per second. It stops if the face is blocked or the gas collector has no atmosphere for that dimension. |
| Steam Pump | Attach between fluid handlers. | Transfers up to 1,000,000 mB/t of GregTech steam. It uses Modern’s pump controls. Its automatic transfer filter can further restrict the steam flow. |
| Heat Interface | Assemble two steel plates with circuit 17. Attach one to a machine and connect its face to the thermal network. | The machine checks the contact temperature for heat conditions. The port shares the source’s transfer budget, loses heat while idle and retains its heat on disk. An interface is also needed for the basic heat hatch. |
| Heat Detector | Assemble two steel plates and red alloy dust with circuit 18. Place on a thermal machine, heat hatch or machine with an interface. | Emits a strength of 0–15. A screwdriver inverts the signal. A disabled detector emits zero. |

Run `./dev.ps1 verify-core gto_utility_covers` to exercise the live network, machine recipe condition, directional signal, blocked intake, filtered transfer and canceled harvest. [Core draws](rendering.md) the field tools, cover icons and mounted plates. The Steam Pump has separate import and export faces. The [machine coverage review](machine-coverage.md) describes charger covers, permanent upgrades, power amplifiers and monitoring tools.

## Equipment and special blocks

| Group | Normal-preset behavior | Evidence |
| --- | --- | --- |
| Heat insulation | Surround each chainmail piece with four brown wool, a dust of asbestos and three stone plates. Each correct slot reduces GregTech heat by 25% and machine heat waves by 15%. Four pieces block heat and absorb 60% of a heat wave. Each use costs durability. | `gto_items` checks each slot, damage, wear and unrelated damage. |
| Advanced armor | Use the Equipment Foundry for batteries, movement and flight. A Stellaris oxygen helmet works with NanoMuscle and QuarkTech. The Saturn Ring and Solar Surface consume chestplate EU. Warden armor requires the removed Deeper and Darker. The port retains powered flight and World of Silence progression. Unlimited phasing and Otherside access are excluded. | [Transportation](transportation.md), [space hazards](core-port.md) and `SpaceTravelTest` |
| Batteries and energy storage | Five MAX batteries and the ultimate drone battery use GregTech electric components. The charger checks the actual ME grid. ME arrays store surplus EU. Their old tower parts do not create a wireless network. | `EquipmentStorageTest` and `GridLoginTest` |
| Research and survey media | Scanner, crystal upload and template handlers own the data on the stack. Blank dimension records fail the void rigs. Component and element programs select exact outputs. | `MachinePortTest`, `SpaceProgressionTest` and `GeneratedRecipeTest` |
| Industrial materials | Tool durability controls disposable batches. Rotor materials determine electrochemical half reactions. GregTech handles ordinary tool, wire, pipe, recycling and polarizing forms. | [Recipe parity](recipe-parity.md) and `GeneratedRecipeTest` |
| Controller and display interaction | The terminal forms structures from carried and permitted storage. Anchors, personal crafting storage, drawer and vault controllers, performance monitors and optical networks have dedicated interactions. The pack uses GT fluid pipes, ME transfers and bounded heat pipes. | [Machine coverage](machine-coverage.md), `UtilityMachinesTest`, `VaultTest`, `HeatNetworkTest` and `PortableSupplyTest` |
| Biology | The heart and cell components support incubation and power generation. The pack omits [organs and implants](organ-system.md) and uses a Bioware Processor for the corresponding research scan. | [Research audit](research-audit.md) and `OscillationTest` |
| Monitor displays | Not ported. GTOCore's monitor bus holds dyed cable, display panels and controls in one block. Same-colour displays in one plane form a screen, and a screen editor arranges components on it. ME, machine and redstone controls read and operate the block in front. Share and download controls fill player HUDs through the Mind Implant. The behavior lives in the private GTOLib, and the monitor system is [All Rights Reserved](core-port.md#decisions). A replacement needs its own design, code, texts and art, or GregTech Odyssey's permission. | [Recipe report](core-port-recipes.md#package-monitorregistries-does-not-exist) |
| GTMThings items | Left out with GTMThings, which the pack does not include: the wireless energy terminal, the wireless item and fluid transfer covers, the virtual item and fluid providers, the Virtual Ingredient Provider made from them and the deprecated virtual item supply machine. The [ME power network](core-port.md#wireless-energy) and AE2 handle wireless energy and transport. | [Recipe report](core-port-recipes.md#mod-gtmthings-not-in-the-pack) |
