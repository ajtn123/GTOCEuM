# GregTech recipe parity

The normal preset uses the GregTech Modern fork on 26.1.2 together with core overrides from GTOCore-Main at `a5e871ef`. The review compared the 34 source files under `data/recipe/gtm`, generated families and the active server data. Literal recipe IDs are a starting point. A loader can move a recipe, generate the ID from its material, use a different machine or supply another way to obtain the same output.

## Production routes

| Upstream family | What players use in this pack |
| --- | --- |
| Chemistry | Modern supplies fuel chains, polymers, most chemistry and the renamed tungsten carbide, tungsten steel and vanadium steel mixes. Its ruby and sapphire slurries accept crushed and washed ores. Material decomposition handles zeolite. Core adds the specialty alloy mixes, Io ash and celestine. |
| Water and dyes | A cleanroom brewery can downgrade 1,000 mB of any grade 2–8 water to any lower purified grade in 20 ticks. Select the desired grade on a reusable circuit. An ULV chemical bath makes a glow ink sac from an ink sac and 144 mB of glowstone. |
| Casings and machine parts | Check both welder and assembler recipes. Core supplies GTO casings and machine-specific components. Optional warning signs, arcade parts and mana prospectors have no role in the normal industrial path. |
| Circuit cutting and batteries | Modern supplies the battery families. Core adds SiC and germanium boule cuts, IGBT and FPGA cuts, crystal components and the GTO scanner station. The native research station and object holder retain their GT data-carrier checks. |
| Crystal, wetware and energy | The UV crystal mainframe, both wetware computers, active transformer and UHV energy hatches use GTO research. The native assembler shortcut and the two alternate hatch IDs would skip research. Core removes them only when their replacements load. See [first production](research-audit.md#first-production). |
| Component Assembly Line | The ordinary LV–IV assembler recipes stay with Modern. Each of the five tiers also has eight 16-part bulk recipes at its own voltage and casing tier. MAX has nine 64-part recipes at 2,013,265,920 EU/t for 12,000 ticks with MAX casings. Obtain the first MAX parts through suprachronal assembly. |
| First circuits | Craft a raw vacuum tube. Sneak-use it on a running steam vacuum pump to seal it. The old finished-tube pattern used exactly the same inputs. |
| Superconductors | [Direct wire recipes](balance-review.md) give way to bases and finishing. Repacking existing wires and making fine wire remain available. |
| Material forming | Use circuit 1 for foil and circuit 3 for curved plates in the bender. Previously 46 materials shared an identical selection. The block and ingot forms of netherite also have one active conversion per machine. |
| Crafting and vanilla | The pack keeps the configurable Modern recipe additions. The AE2 Matter Condenser interchanges glass and iron positions so the Stellaris tier 1 tank stays craftable. The cost of each stays the same. |
| Storage and add-ons | The drawer recipe uses empty containers to avoid losing contents. Modern storage, the ME interfaces and the pack’s portable cells cover the main storage uses. [Removed mods](mod-compatibility.md) have no mandatory recipes or progression targets in this path. |

## Generated recipes

The core scanner writes separate programs for 108 solid elements, 16 fluid samples and each printable component. A blank disc and the actual sample are consumed. The Element Copier retains the matching disc and spends one mB of UU-Matter and one tick per unit of mass at UXV. A fluid scan covers a bucket and a solid scan covers one dust. The supply reports track the encoded program so copying requires the first sample.

The 3D Printer accepts eight disposable tool molds. Use 72 mB of a molten material that has the corresponding GregTech tool. The yield uses the material’s base durability divided by the tool’s wear cost, rounded down. The mold stays in the printer.

The GregTech fork exposes parsed recipes after removals and tag binding. Core derives Disassembly jobs from assembler, assembly line, circuit line and machine laser-welding recipes. Only unique, deterministic, single-product jobs are eligible, subject to upstream exclusions. An ordinary recipe takes priority over a circuit-line copy. Return the full batch with no custom components. The machine returns guaranteed concrete ingredients, universal circuits for tier tags and unambiguous fluids. It skips molds, random chances and ambiguous alternatives. The forward supply audit excludes salvage so it cannot establish first production.

## Removal and verification

[CoreRecipes](../core/src/main/java/dev/gtoceum/core/api/recipe/CoreRecipes.java) records IDs during each reload. Core replaces an identical GregTech path after successfully registering its own recipe. Renamed paths need an explicit replacement check. This also covers wheat, treated wood, tin, rocket fuel and the sapling extractor. The public reference calls `RecipeFilter.init()`. No caller of its separate `getJsonFilter()` list was found. The port leaves working vanilla, food and ore paths alone unless a specific replacement or progression gate requires a change.

Run `./dev.ps1 verify-pack` with each Stellaris profile. The recipe GameTest checks actual crafting output, the 28 purified-water conversions, gates, registered inputs, quantities, recipe slots and reloads. The vacuum test runs a real steam pump and seals the item. The [survival audit](survival-progression.md) compares every loaded GT ingredient with its resolved alternatives. It rejects empty ingredients and exact cross-loader matches on machine, ingredients, amounts, chance and programmed circuit. This comparison cannot decide every subset match or arbitrary custom ingredient predicate. The targeted GameTests exercise the known ambiguous cases.

Use the [recipe inventory](core-port-recipes.md) for compiler omissions and the [supply report](supply-sources.md) for reachability. Those serve different purposes. The pack does not promise a one-to-one copy of dynamically generated IDs, old menus or optional decorations.
