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

Run `./dev.ps1 verify-core gto_utility_covers` to exercise the live network, machine recipe condition, directional signal, blocked intake, filtered transfer and canceled harvest. The temporary icons use existing Minecraft and GregTech models. The [machine coverage review](machine-coverage.md) describes the travel staff, charger covers, permanent upgrades, power amplifiers and monitoring tools.
