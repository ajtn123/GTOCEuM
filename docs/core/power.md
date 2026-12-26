# ME power network

In GTOCore, wireless energy belongs to a team. Here EU follows the connected AE2 network instead: everything on one network shares its power, and a Quantum Network Bridge carries it across dimensions. Separate networks have separate EU, even for the same owner, so use a subnet for power that must stay private. Wireless data and computation use [channels of their own](research.md#wireless-data-and-computation).

Every machine on the network needs a loaded connection by ME cable or a neighboring ME port and one channel. The [pack defaults](../pack/configuration.md) allow unlimited channels. Tests: `gto_wireless_energy`, `gto_me_power`.

## Using it

1. **Start the network** with normal AE power, or with an ME Grid Power Supply on a network with a charged array. A supply gives up to 1,024 AE per tick, at 1 EU per AE by default. An empty network needs power from outside first.
2. **Feed energy in** with an ME EU Input Interface (up to 16 A at MAX voltage) or an ME Dynamo Hatch on a multiblock. Nothing is lost.
3. **Take energy out** with an ME Energy Hatch on a multiblock, or an ME EU Output Interface from LV to MAX for GregTech cables, which attach to its front. Choose a voltage that is safe for cable and machine. It gives up to 16 A. The recipe takes the 2 A ME Energy Hatch of the tier and an Engineering Processor. The receiver cover draws through the ME connection of the neighboring block.
4. **Watch it** with `/gto_grid` or `/gto_grid map` while looking at a machine, or by using a formed ME Energy Monitor. The map shows the arrays by dimension and can pin them in Xaero's map. `/gto_grid priority <0-4>` sets the order of ports, higher numbers first. All of this needs ownership of the machine or team membership, and permission from the network's wireless access points.

## Energy storage array

The ME Energy Storage Array stores the EU of its network. It has no range of its own and does not connect networks.

**Structure.** A box with an odd width of 3 to 11, a depth of 3 to 11 and a height of 3 to 20. The controller is at the bottom centre of the front. Edges are tower frames, faces tiered glass, and inside are storage units, transfer units or air.

**Capacity.** An LV storage unit holds 9,216,000 EU. A storage unit moves 4 A at its voltage, and transfer units add more: an LV pair moves 128 + 2,048 = 2,176 EU/t. Super units multiply storage or transfer. The lowest glass tier limits which units count. A tower supplies one tier above its highest normal unit, up to MAX.

**Dispatch.** Each tick, ports first pass energy directly to consumers with a fitting voltage. Storage covers the rest and takes the surplus. What does not fit stays in the source, so two powered interfaces work without an array. The Eye of Harmony draws from storage. Deposits prefer higher tiers, withdrawals the lowest tier that is enough.

**The charge belongs to the controller.** It survives unloading, splitting and an incomplete structure. **Empty the array before you break its controller**, because neither the controller item nor the units keep the EU.
