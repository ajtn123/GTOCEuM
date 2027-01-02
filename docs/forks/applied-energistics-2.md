# Applied Energistics 2

`mods/applied-energistics-2` is AE2 26.1.16-beta with GTO's gameplay and the hooks that core needs. The pack uses the branch `26.1.2-gto`. `stage --published` takes the released AE2 instead. ExtendedAE, the wireless terminals and the card add-ons are [released builds](../pack/ae-addons.md).

The rules are those of the [GregTech fork](gregtech-modern.md#rules). GTO's old fork needs EMI, FastCollection and its own libraries. This one keeps AE2's guide, job tracking, pausing and pattern selection. [AE2 in core](../core/ae2.md) has the machines, recipes and progression.

The pack fork requires GregTech Modern 8 at runtime. Its silicon definition, researcher trade
and common tag all refer to `gtceu:silicon_ingot`. The [processor recipes](../core/ae2.md)
use silicon plates in the laser engraver.

## Storage

- **Cells:** a configurable number of types, stack multipliers and 64-bit amounts. The ten standard cells have twice the bytes.
- **Infinite resources:** the I/O port asks whether a key is infinite and leaves it, but moves the rest.
- **Storage buses:** `MEStorage.requiresLiveAvailability()` turns off their cached list. [Mana pools](../core/magic.md#mana-in-ae2) need this, because several buses can face the same pool. `StorageBusPart.partitionAllows` tells core what a bus lets through.
- **Mounts:** the network counts storage that comes and goes, for [Jade](../pack/mods.md#me-details-in-jade). Changes during a transfer wait until it ends, also when it fails.
- **Interfaces:** import and export devices, inscribers, assemblers and P2P tunnels insert through `ae2:me_storage_insert`. An online interface without a configuration passes everything into its network and buffers the rest. A configured or offline one uses its own slots.
- **Creative Energy Cells** made by players carry `gto_crafted=true` and give no power. The recipe is in core, and `gto_me_power` checks both kinds. Released AE2 ignores the mark.
- **Transfer speed:** [`TransferSpeed`](../../mods/applied-energistics-2/src/main/java/appeng/api/upgrades/TransferSpeed.java) holds the rates of speed cards. Core adds [higher tiers](../pack/ae-addons.md).

## Pattern providers

- **Returns:** a machine can put results straight into the provider. The crafting lock opens when all of it is in the network.
- **Own network:** a provider pushes into an unconfigured interface of its own network, unless the two touch. A routed target never leads back into the provider's storage.
- **Blocking** has four modes: off, block on pattern inputs, wait until empty, and allow the same pattern again. The last one compares the pattern itself, remembers each side across saves and forgets the others when a new pattern goes out. A side with unknown contents waits until it is empty.
- **Routing:** a machine can offer several targets with `ae2:pattern_provider_targets`. An empty list pauses, null means the ordinary neighbor. Inputs on their way keep their target across saves. Core's Advanced Tesseract uses this.
- **Batches:** the CPU offers one set of inputs at a time through `CraftingBatch` and pays per accepted craft. Rejected inputs go back. Providers opt in with `pushPatternBatch`.

## Crafting CPUs in machines

A machine with the node service `ICraftingCpuProvider` can hold several CPUs and offer a new one when a job fits no other. The machine with the most co-processors gets the job, or the one with the fewest if the request does not ask for speed. It saves each CPU and restores jobs before it reconnects. Core's ME Super Computer Core and Crafting CPU Interface use this.

## Terminals

- **ME Facility Management Terminal** (`ae2:facility_terminal`): lists buses, interfaces and level emitters with their status, configuration and transfers of the last ten seconds. Search by name, resource or place, filter by icon, or freeze a selection. Click a name for its controls, right-click for a highlight, Shift-right-click for a [map pin](../pack/mods.md#what-core-adds-to-other-mods). Machines join with the node service `IFacility`.
- **ME terminal:** freeze the list, and pin an entry with Alt-click.
- **Crafting plans and jobs** can be searched. If a missing input depends on itself, the planner names the loop of up to 32 steps in chat.
- **Pattern Access Terminal:** moving many patterns keeps what does not fit.

## Hooks and world

- `QuartzGlassModel.setFrameRenderer` lets the [Fusion renderer](../pack/rendering.md#connected-textures) draw the connected borders on both types of quartz glass.

- `WirelessTerminalAccessEvent` runs when the server checks a wireless link, `InterdimensionalLinkEvent` before a link between dimensions. Core uses them for access rules and solar storms. A blocked link splits the network until it is allowed again.
- The brushable `ae2:suspicious_sky_stone` is here, its loot and [the Pelara Mirror](../core/ae2.md#pelara-mirror) in core.
- The Spatial Anchor's overlay is drawn by code of the fork. Upstream's comes from PneumaticCraft, whose GPL [does not go with core](../LICENSING.md#adding-a-file).

## Tests

In `mods/applied-energistics-2`, run `.\gradlew.bat test` for the unit tests and `.\gradlew.bat runGameTestServer` for providers, routing, CPUs, storage and the Facility Terminal with stand-ins for GTO's machines. `verify-pack` tests with the real ones, and `verify-logins` with two players.
