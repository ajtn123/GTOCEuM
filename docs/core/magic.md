# Magic

Core connects GregTech with Botania Revived, Extra Botany, Masterful Botany, Ars Nouveau and Apotheosis along GTOCore's progression. The mods keep their own recipes, apart from the [three overrides](../../core/src/main/resources/magic/source) for Source Gems, and GregTech's machines are a parallel route. The [survival audit](../progression/survival.md) reaches everything here except the Magebloom mesh, which GTOCore cannot make either. The tests need the staged pack: `.\dev.ps1 verify-pack mana_ports` and the others named below.

## Mana, Source and EU

One mana is worth one Source and one EU.

- **Recipes** take mana with GregTech's capability `gtceu:mana` in 64-bit amounts per tick, and Source hatches use the same one. Mana recipes do not overclock, because a shorter recipe would change the total. Parallels scale the rate.
- **Mana Input Hatch:** takes bursts and dominant sparks. It tells Botania that it holds no mana, so sparks and flowers do not take from it. **Mana Output Hatch:** supplies sparks and fills the pool in front.
- **Source hatches** work with Ars Nouveau's jars and relays in one direction each.
- **Mana Extract Hatch:** takes mana or Source from the pool, jar or tank in front of it, up to four times the voltage of its tier per tick.
- **Mana Generator** (ULV to HV): turns EU into mana, fed from any side but the front.
- **Primitive Magic Energy absorber** (LV and MV): turns mana into EU. It needs an End Crystal on the obsidian above it, and a soft mallet switches it on.
- **Mana-to-Source Converter** (LV): 32 mana per tick into the Source Jar in front. There is no way back.

Tests: `mana_ports`, `mana_conversion`.

**First steps.** A GregTech hull with bronze (ULV), Manasteel (LV) or Terrasteel (MV) makes a Mana Machine Hull, which only passes EU on. With Endoflames it becomes a generator, with a Mana Pool or Spreader and a GregTech fluid hatch a mana hatch. Source hatches add jars and Source Gems. HV parts need Elementium, the MV absorber a Mana Bomb with Gaia Spirits. LuV and ZPM hulls use Orichalcos and Naquadah.

All 13 tiers from LV to OpV have five kinds of hatches. From ZPM on, the recipes use **Stopgap Measures**, eight Nether Stars around a diamond.

**New controllers with mana.** Neither the Overclock nor the Acceleration Hatch may change a mana recipe. Check `ManaRecipeCapability.hasTickMana` as `ProductionModifiers` does before you allow them.

## Mana in AE2

Mana is a key of its own in ME networks (`gtoceum_core:mana`).

- **Mana Storage Cells** from 1k to 256k hold 500 mana per byte.
- **Buses** move mana between the network and pools or mana hatches. Right-click a filter with a Mana Tablet to choose mana. Use a Storage Bus or an import and export bus on a block, not both.
- **ME Interfaces** take bursts, and spreaders next to them take configured mana.
- **Processing patterns** can use mana. The hatch only takes the mana, so supply the items separately.
- **Mana P2P Tunnel:** shares its input evenly between the outputs. Attune it with a mana item.
- **ME Mana Interface:** a large tank that the network sees as mana and as Source. GTO has a wireless mana network per team instead.

Tests: `ae_mana`, `ae_mana_network`.

## The route to Laureril

1. **Well of Wisdom water:** infuse a Horn of the Grass into a Gjallar Horn, fill it in a Yggdrasil Branch with mana and extract 250 mB in an LV Extractor, which returns the horn.
2. **Mana Infuser:** a 3×3×3 of Manasteel Casings with an MV Mana Input Hatch and buses for seventeen stacks. It makes Infused Gold, Original Bronze, Livingclay, Runerock and Thaumium.
3. **Other ingredients:** Livingsteel from the Arc Furnace, White Wax from the Mixer and a furnace, Herbs from the [cauldron](#alchemy-cauldron).
4. **Large Perfusion Device:** a 3×3×3 of Source Stone Casings. Circuit 5, a Runerock plate, Thaumium, White Wax, Infused Gold and Herbs give Laureril for 400 mana/t over 25 ticks.

Both structures and their MV recipes are smaller and cheaper than GTOCore's, so that they can be built before any mana assembler. There is no Ars Nouveau recipe for Laureril. Livingclay gives one dust per dirt. Tests: `laureril_infusion`, `well_of_wisdom`.

## Elves, Gaia and Ego

- **Elven trade** in Botania's portal gives Elementium, Dragonstone and Pixie Dust, and sixteen Colorful Mystical Flowers for four Floral Fertilizers.
- **Industrial Altar** (HV): makes Gilded Potatoes, Photonium and Shadowium with GregTech buses on circuit 1.
- **Gaia Spirits** first come from the Guardian of Gaia, and every player who hits it gets some. The audit fails if another route needs no fight. For more, an Imbuement Chamber makes a Gaia Core, the cauldron an Unstable Gaia Soul at 1,600 K, and a Mana Pool Station or Mana Infuser turns it into spirits.
- **Ego:** charge a Nature Orb to 200,000 on a pedestal with four Natura Pylons and sneak-use it on the beacon of a Gaia ritual. Ego has 600 health per player and always drops a Hero Medal in its box.
- **Orichalcos:** Runic Altar with the Hero Medal, two Gaia ingots, four Gaia Spirits and Mashed Gilded Potato.
- **Aerialite:** Ender Air, caught with a bottle in the End, with Dragonstone and a Phantom Membrane on the Terrestrial Agglomeration Plate.
- **Gaiasteel:** nine realm runes, three Alfsteel and three Runerock on the same plate for 2,500,000 mana make three. It is GTOCore's own alloy and the only one with a recipe in Botania, because the Mana Condenser needs it first.

Tests: `gaia_guardian`, `elven_trades`, `industrial_altar`.

### Elven Portal Station and Elf Exchange

The station (IV) runs all trades of the pack for 500 mana each, and data packs change both. With circuits 1 to 7 it trades Hero Medals for Pandora's Boxes, reward bags and the Philosopher's Stone, at GTOCore's prices. The Elf Exchange does it in parallel, and in the Nether it barters gold with Piglins for 1,200 mana per ingot. Circuit 2 refuses enchanted items there.

The Philosopher's Stone makes the Transmutation Catalyst and the slot enhancer, which adds a charm, necklace or ring slot for 2,000 experience points per slot the player has.

### Entering Alfheim

A player must have drunk the **Mead of Kvasir** once. For their first entry they must also carry twelve relics: the six from the Dice of Fate, Mjöllnir, Excalibur, Failnaught, the Rhein Hammer, the Achilles Shield and the Void Archives. That holds for every way in, except for creative players and spectators. Masterful Botany's `lockAlfheim` and `enableAlfheim` change the rules of its own gate.

An Elven Portal Station in Botania's portal frame opens a gate for 200,000 mana and 500 per tick, from its buffer and the pools under Natura Pylons within five blocks. Standing in it for six seconds travels once. The way back leads to where the player stood.

Mineralogy supplies [six Alfheim veins](ores.md) with 18 livingrock ores, such as Dragonstone, Mana Diamond, Thaumium and Source Gem. A separate draw places Masterful Botany's dragonstone, elementium or gold ore. Golden Fields adds a fourth candidate for extra gold. The tests are `alfheim_gate`, `alfheim_entry` and `alfheim_ores`.

## Mana Condenser

It needs an IV Mana Machine Hull and 288 mB of molten Gaiasteel. The structure is GTOCore's, with one of two forms behind the controller: the standard form with up to 16 Mana Input Hatches for every dimension but Alfheim, and the Alfheim form with 32 for Alfheim only. It takes a Parallel Hatch.

It makes Terrasteel, Alfsteel, Gaiasteel, Gaia, Aerialite and Thaumium with 144 mB of the molten metal as a catalyst, and Nether Stars, two superconductor wires and seven End Remastered eyes. The Cold Eye needs an item of Ad Astra and only comes from loot. Test: `mana_condenser`.

## Alchemy Cauldron

A compact Manasteel structure with a heat hatch, buses, hatches and a Mana Input Hatch. The liquid in the heat hatch gives the temperature. A Heat Hatch passes on up to 850 K, an Advanced Heat Hatch up to 3,600 K. Lava has 1,300 K. GTOCore tunes some recipes by parameters. Here they give the best yield. Test: `alchemy_cauldron`.

- **Solvents:** flowers and water make Fractal Petal Solvent. With more flowers, Runerock, Dragonstone, Shimmerwood, Shimmerrock, Bifrost and ethanol it becomes Cycle of Blossoms Solvent. Tiny Gaia dust makes Gaia Solvent.
- **Animium:** Spirit Fragment, XP Juice and Well of Wisdom water.
- **Phantomic Electrolyte Buffer:** EDTA dust, Phantom Membranes, a solvent and Animium. With Cycle of Blossoms Solvent it gives 300 mB in half of the runs, with Gaia Solvent always 4,500 mB.
- **Elements:** crystal dusts turn into each other at 400 K on circuits 21 to 28 and into elemental gas at 650 K, or twice as much with better solvent at 800 K.
- **Others:** Final Purifier, Wilden Essence, Blaze Rods, Herbs at 1,200 K and Eyes of Ender.

**Crystals** come from two dikes on Pelara between Y −60 and 20, marked by Perditio Crystals on the surface, and from Alfheim.

**Lenses:** GregTech's Lathe turns plates of Managlass, Alfglass and Bifrost into lenses.

## Leylines

The **Anima Tree Leyline** in the [Pelara Mirror](ae2.md#pelara-mirror) and in Alfheim has Origin Core, Star Blood and Soul Jade Crystals and Remnant Spirit Stone.

**Source Energy Catalyst Crystal**

1. Crush the ores and wash them with 1,000 mB of Well of Wisdom water. Half of the washes give Source Spirit Debris or Star Debris Sand. Pure Origin Core dust gives Holy Root Mycelium in the Electromagnetic Separator (10%).
2. Archwood in the Wood Distillation Plant gives gaseous mana. 100,000 mB freeze to 1,000 mB of liquid mana.
3. Exquisite Mana Diamond and Source Gem with liquid mana make 64 seeds in the Autoclave. The Crystallization Chamber (3,200 K) grows Mana Crystals.
4. Mixers make Source Energy Extract and the Origin Core Energy Body, an EV Autoclave the embryo and the MV Dehydrator the crystal.

**Runerock Nanites** need that crystal, a Mana Glass Lens, the electrolyte buffer and three catalysts:

- Star Vein Catalyst: Reaction Furnace (3,800 and 4,200 K), Leaching Tank with a Digestion Lid, IV Chemical Reactor, Mixer
- Soul Thought Catalyst Core: Arc Generator, Autoclave, alloying, Arc Furnace, Isostatic Press
- Remnant Erosion Catalyst Embryo: Incubator, Mixer, EV Chemical Reactor

The refining line runs simple, standard and, with the [Resonance Flower](#resonance), boosted. Boosted, one ore gives 32 flawless gems. Test: `leyline_processing`.

## Mana machines

| Machine | How it works |
| --- | --- |
| Mana Beam Assembler | A 5×5 with four pools in the corners and a pylon above each. The pylons give 8 (Mana), 32 (Natura), 128 (Alfsteel) or 512 (Gaia) mana/t each. That is both the limit of a recipe and its price: the machine pays for ten seconds at the start. It only runs mana recipes, through buses instead of dropped items. |
| Mana Alloy Blast Smelter | GregTech's recipes in half the time, 16 at once, for EU and 2^tier mana/t. Every minute it asks for a rune by redstone (1 Water, 2 Fire, 3 Air, 4 Earth, then spring to winter). Ten seconds late, the mana cost is four times as high. |
| Rune Engraving Chamber | Nine copies of a rune from Livingrock, Animium and Well of Wisdom water |
| Large Alchemical Device | Cauldron recipes without heat in 40% of the time, or 1% with the extension, for the same mana |
| Mana Distributor | Supplies 16 users within 32 blocks, or 64 within 128 |
| Super Mana Tank | Holds a 64-bit amount, also as an item, and fills its neighbors |
| Stations | Single blocks for Pure Daisy, Mana Pool, Petal Apothecary, Runic Altar, Agglomeration Plate, Pedestal, Imbuement and Enchanting Apparatus, on mana alone |
| Mana Greenhouse | Greenhouse recipes at one mana per EU. More and better hatches are faster. |
| Mana Garden | Eight times a flower's mana for 120 EU/t. Some fuels give more mana than the EU they cost, as in GTOCore. |
| Celestial Condenser | Collects sunlight, moonlight, void flux in the End or starlight in orbit, for Astral Silver, Star Stone and others. Twice as fast in Alfheim, four times in orbit. |
| Pulse Machine Maintenance Pedestal | A burst of 240 mana repairs a fault in a maintenance hatch of the team within 12 blocks. |

GregTech's assemblers make the controllers and hatches at one EU per mana. In some recipes, Mana Infuser and Industrial Altar cost more or less than the block of the mod. Light does not charge Mana Tablets in the Celestial Condenser, because that would make mana from nothing.

Tests: `magic_stations`, `magic_smelter`, `magic_chamber`, `magic_greenhouse`, `magic_garden`, `magic_distributor`, `magic_tank`, `magic_crusher`, `magic_alchemy`.

## Resonance

- **Star Stone** has twelve grades. The Celestial Condenser makes the first from Shimmerrock and raises it. Grades VIII to XII need starlight, which only an orbit has.
- **Resonance Flower:** wants an extra item at a steady beat, however many recipes run. It remembers its last ten recipes. Each level makes a recipe faster, up to ten times from level 64. A finished recipe changes time and amount at random, unless stable operations are left: use Nether Stars (5) or Stabilizer Cores (10,000,000). Circuit 32 rolls again cheaply.
- **Cosmic Celestial Spire of Convergence:** runs condenser recipes in parallel with 100 times the light and no open sky. Sneak-use it for up to four levels, each with 32 times the light for 16 times the mana.
- **Magic Reconstruction Module:** the fourth module of the [nanite center](production.md#nanites). It turns Runerock nanites into contaminated ones and Unstable Gaia Souls. GTOCore has no recipe for it, so the pack adds one like the others.
- **Primordial Reconstructor:** works on Apotheosis equipment. The circuit selects one of 14 modes:

| Circuit | Mode |
| --- | --- |
| 1 to 4 | Take equipment, books, canvases or essences apart |
| 5, 6 | Write and merge enchanted books, up to level 16 |
| 7 | Write an affix on an Affix Canvas |
| 8, 9 | Purify or crush gems |
| 10 to 14 | Enchant, engrave, raise the rarity, add a socket, insert gems |

An item can take ten enchantments, even conflicting ones, and eight sockets. An affix works once the rarity is high enough. Apotheosis has no ancient rarity anymore, so mythic is the highest. One essence item covers every affix or enchantment, where GTOCore has 157.

Tests: `magic_resonance`, `magic_resonance_levels`, `magic_spire`, `magic_reconstructor_forms`, `reconstruction`, `magica_module`.

## Larger pools and jars

| Block | Holds | Made from |
| --- | ---: | --- |
| Large Mana Pool, 3×3 | 36,000,000 | Four Mana Pools, four Terrasteel, a block of Mana Diamond |
| Laureril Mana Pool | 8,000,000 | A Mana Pool and eight Laureril plates |
| Laureril Large Mana Pool, 3×3 | 288,000,000 | A Large Mana Pool and eight double plates |
| Laureril Source Jar | 80,000 | A Source Jar and eight Laureril plates |
| Laureril Large Source Jar, 3×3×3 | 8,640,000 | A Large Source Jar and eight double plates |

Large pools of the same kind merge when they line up. Clicking the side of one lines up the next. Breaking a cell removes its 3×3 with its share of the mana. A unit has one spark, which moves nine times the usual amount, and works its catalyst under the middle. Large pools infuse nine items per tick, Laureril ones eight and large Laureril ones 72. Jars keep their Source when broken.

The pools are written for Botania Revived and share no code with Botania GTO Edition. Flowers inside a formed multiblock only work once a second, which needs [one mixin](../../core/src/main/java/dev/gtoceum/core/mixin/FlowerTickMixin.java). Tests: `mana_pool_merging`, `mana_pool_working`, `source_jars`, `built_in_flowers`.

## Village Trading Station

- **Trading:** put up to nine Easy Villagers into the top row. The number below selects the trade that runs every 200 ticks and locks the villager. Zero frees them. Payment and output are in the next rows, and the station exports to its back.
- **Stock:** the slot at the bottom left adds one use to an offer per field generator, up to 256. The tier rises every 32 uses, from LV to UV.
- **Speed:** field generators in the boost slot shorten restocking from 2,400 to 600 ticks. Integrated Control Cores from UV to UIV trade 4, 8, 12 or 16 times per use, at the full price.

## Experience Obelisk and food

The obelisk stores experience as 20 mB of XP Juice per point, also from pipes. It repairs equipment with Mending and collects orbs within 14 blocks. It keeps its content when broken.

A Wreath, made from eight flowers around a Colorful Mystical Flower, can give Regeneration II and Luck II and removes a tenth of a GregTech hazard. A polarized Mana Cookie gives two minutes of Saturation.

## Left out

- GTOCore's wireless mana and amplifier hatches, tiered mana assemblers and Mana Heater. Distributors, ME networks, the Mana Beam Assembler, GregTech's assemblers and the Advanced Heat Hatch do their work.
- The Area Destruction Tools, which need GTOLib's explosions, and the Manasteel wing of the [organ system](organs.md)
