# Building Gadgets

Not in the pack, which has Effortless Building. This page keeps what GTO does with it, in case it returns.

- **GTOCore:** the Template Manager accepts AE2 patterns. Saving writes a processing pattern whose inputs are the blocks and fluids of the copied area and whose output is a named template, so an ME network can gather the material. AE2's cable buses are left out.
- **GTO's fork** (`2cc26f97`) has the Matter Manipulator, one tool with all five modes:

| Tier | Voltage | Adds |
| --- | --- | --- |
| MK0 | HV | Building and destruction |
| MK1 | IV | Exchange, copy and paste, wireless ME access |
| MK2 | LuV | Cut and paste |
| MK3 | ZPM | Orders missing material from ME autocrafting |

It lays lines of GregTech pipes and cables, and copies directions, circuits, output sides, covers and AE2 parts.

Building Gadgets 2 for 26.1.2 already takes items and fluids from a linked ME network. The pattern feature would go into core. The tool would need the fork's changes moved to the 26.1.2 version.
