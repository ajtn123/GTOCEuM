# Quests

The quest book has [four groups](../../pack/config/ftbquests/quests/chapter_groups.json5). Within a group, `order_index` starts at zero and the chapter IDs start at one.

| Group | ID | Chapters | Quests |
| --- | --- | --- | ---: |
| Technology | `A00000` | Tech I to XV | 442 |
| Magic | `B00000` | Magic I to XV | 432 |
| Natural History | `E00000` | Mineralogy | 455 |
| Miscellaneous | `F00000` | GregTech, Machine Catalog, Circuit Catalog | 7, 367 and 72 |

## Miscellaneous

The [GregTech chapter](../../pack/config/ftbquests/quests/chapters/gregtech.json5) links six personal equipment advancements to the first team research unlock. The advancements grant the equipment. Repeating a quest or joining a party cannot claim a second copy through the chapter.

### Catalogs

The [Machine Catalog](../../pack/config/ftbquests/quests/chapters/machines.json5) has 352 pages on core's machines and the [Circuit Catalog](../../pack/config/ftbquests/quests/chapters/circuits.json5) 58 on the circuits of GregTech and core. Each page tells a story and has the details of its machine or circuit. The [tooltips](../core/machines.md#tooltips) only have brief tips, and their last line names the catalog.

- **Reading:** All pages are open from the start. A page checks off when the team has had the item. It needs no other quest, gives no reward and never takes the item.
- **Families:** Items that differ in little but their tier, such as all Laser Hatches, share a page. Its [Smart Filter](../../scripts/port/catalogs.py) reads the tag `#gtoceum_core:catalog/<family>`. The tags `catalog/machines` and `catalog/circuits` hold everything that has a page.
- **Scope:** Every multiblock of core has a page, and so does every other machine of core that has more to tell than a tooltip. GregTech's own machines, creative machines and machines without a recipe are left out. The five multiblocks that [cannot do anything yet](../core/machines.md#machines-without-a-use) keep a page, but it is optional.

[`catalogs.py`](../../scripts/port/catalogs.py) writes both chapters and the tags. To add a machine:

1. Put its ID at the end of a section in `MACHINES`, or add it to one of the `FAMILIES`. An ID in the middle would move the texts of all later pages to other machines.
2. Write its texts in English and Chinese under the [ID](#ids) of the page. Texts based on GTOCore's tooltips go into `localization/gto/`, your own into `localization/mit/`. A page can have [a part in each](../../localization/README.md#format).
3. Run `.\dev.ps1 port-lang`, then `packwiz refresh` in `pack/` and `.\dev.ps1 check-tools`. The [catalog checks](../../scripts/tests/test_catalogs.py) find multiblocks without a page and pages that have no tip besides their story.

## Technology and magic

Fifteen tech chapters with 442 quests follow this pack's own recipes from flint tools to MAX voltage. There is one chapter for steam and one for each voltage from LV up. Tech II to Tech XIII each lead to the machine hull of the next voltage. Together they ask for all 15 destinations and 102 of the 153 research nodes.

| Chapter | Voltage | Quests | Covers |
| --- | --- | --- | --- |
| [Tech I](../../pack/config/ftbquests/quests/chapters/tech_1.json5) | Steam | 27 | Flint tools, steam machines, the Primitive Blast Furnace, the Coke Oven, the Brick Kiln, the first circuit and ULV machines. Steam power alone reaches every item in it. |
| [Tech II](../../pack/config/ftbquests/quests/chapters/tech_2.json5) | LV | 20 | The first electric machines, the Electric Blast Furnace and aluminium |
| [Tech III](../../pack/config/ftbquests/quests/chapters/tech_3.json5) | MV | 29 | Silicon wafers, polyethylene, the Pelara Mirror, the first ME network and stainless steel |
| [Tech IV](../../pack/config/ftbquests/quests/chapters/tech_4.json5) | HV | 28 | The cleanroom, large multiblocks, titanium, ME autocrafting and wireless access |
| [Tech V](../../pack/config/ftbquests/quests/chapters/tech_5.json5) | EV | 32 | The first rocket, Pelara Orbit, Lunea, Ravia, Ardis and Vespera, the platinum metals and the first research |
| [Tech VI](../../pack/config/ftbquests/quests/chapters/tech_6.json5) | IV | 29 | The assembly line and its research, naquadah, larger machines and Lithen |
| [Tech VII](../../pack/config/ftbquests/quests/chapters/tech_7.json5) | LuV | 24 | The first fusion reactor, crystal processors, data orbs, lasers, Pyren and Neris |
| [Tech VIII](../../pack/config/ftbquests/quests/chapters/tech_8.json5) | ZPM | 29 | The Research Data Center, special ceramics, wetware, Nivelle, Ambrin, Noxara and the Rings of Velis |
| [Tech IX](../../pack/config/ftbquests/quests/chapters/tech_9.json5) | UV | 30 | Nanites, fibers, circuits by the line, Glacio, Lumen, the Space Station and the Space Elevator |
| [Tech X](../../pack/config/ftbquests/quests/chapters/tech_10.json5) | UHV | 34 | Elevator modules, Viridia, bioware, optical processors and the fourth fusion reactor |
| [Tech XI](../../pack/config/ftbquests/quests/chapters/tech_11.json5) | UEV | 24 | The Stellar Forge, optical computers, antimatter and the Hyper Reactor |
| [Tech XII](../../pack/config/ftbquests/quests/chapters/tech_12.json5) | UIV | 33 | Bedrock, exotic processors, planet drilling and the first Dyson swarm module |
| [Tech XIII](../../pack/config/ftbquests/quests/chapters/tech_13.json5) | UXV | 34 | The Dyson sphere, space probes, cosmic processors and Starmetal |
| [Tech XIV](../../pack/config/ftbquests/quests/chapters/tech_14.json5) | OpV | 33 | Quantum chromodynamic charges, Infinity, supracausal processors and the Road of Heaven |
| [Tech XV](../../pack/config/ftbquests/quests/chapters/tech_15.json5) | MAX | 36 | Antimatter power, the Eye of Harmony, MAX components, the draconic cores, the last research and the first birds in the Pelara Mirror |

Fifteen magic chapters with 432 quests follow [magic progression](../core/magic.md) from the first petal to the pool that never runs dry. They cover Botania with its add-ons, Ars Nouveau, Apotheosis, the twelve eyes and core's own magic. The second column shows the machines that a chapter needs at most.

| Chapter | Machines | Quests | Covers |
| --- | --- | --- | --- |
| [Magic I](../../pack/config/ftbquests/quests/chapters/magic_1.json5) | Steam | 26 | The Lexicon, petals, the first flowers and pools, manasteel, sparks and lenses |
| [Magic II](../../pack/config/ftbquests/quests/chapters/magic_2.json5) | MV | 27 | Archwood, Source, the Enchanting Apparatus, the first spell book, relays, essences, the Wilden Chimera and meteorites |
| [Magic III](../../pack/config/ftbquests/quests/chapters/magic_3.json5) | Steam | 28 | Runes, the Terrestrial Agglomeration Plate, terrasteel, rods, the brewery and the Well of Wisdom |
| [Magic IV](../../pack/config/ftbquests/quests/chapters/magic_4.json5) | MV | 24 | Mana machine hulls, generators and absorbers for LV and MV, the Mana Infuser, livingsteel, thaumium, and mana and Source in ME networks |
| [Magic V](../../pack/config/ftbquests/quests/chapters/magic_5.json5) | MV | 31 | Spells, the Archmage Spell Book, familiars, golems, flasks and rituals |
| [Magic VI](../../pack/config/ftbquests/quests/chapters/magic_6.json5) | Steam | 31 | The portal and its trades, elementium, alfsteel, the Wither and the Guardian of Gaia |
| [Magic VII](../../pack/config/ftbquests/quests/chapters/magic_7.json5) | Steam | 29 | Gems, sockets and reforging, the world tiers, and bookshelves up to the sculk and the Otherside |
| [Magic VIII](../../pack/config/ftbquests/quests/chapters/magic_8.json5) | Steam | 37 | Sixteen eyes, twelve of which open the End, then aerialite, Corporea and the dragon |
| [Magic IX](../../pack/config/ftbquests/quests/chapters/magic_9.json5) | HV | 24 | The Alchemy Cauldron, elemental crystals and gases, the Large Perfusion Device, the Industrial Altar, trading and the Rarity Forge |
| [Magic X](../../pack/config/ftbquests/quests/chapters/magic_10.json5) | MV | 34 | Ego, orichalcos, the Celestial Condenser, star stones, the nine realm runes and gaiasteel |
| [Magic XI](../../pack/config/ftbquests/quests/chapters/magic_11.json5) | EV | 30 | Laureril, mana machines for EV and IV, the Mana Condenser, Gaia Spirits without a fight and affixes from a machine |
| [Magic XII](../../pack/config/ftbquests/quests/chapters/magic_12.json5) | IV | 32 | The hard Guardian of Gaia, the twelve relics, the mead, Alfheim and its rings |
| [Magic XIII](../../pack/config/ftbquests/quests/chapters/magic_13.json5) | ZPM | 27 | A station for every craft, the Philosopher's Stone, mana for LuV and ZPM, and large alchemy |
| [Magic XIV](../../pack/config/ftbquests/quests/chapters/magic_14.json5) | UHV | 27 | The four crystals of the leylines, their catalysts, and refining up to flawless gems |
| [Magic XV](../../pack/config/ftbquests/quests/chapters/magic_15.json5) | UIV | 25 | The Resonance Flower, the Celestial Spire, the alloys that technology asks for, and the Everlasting Guilty Pool |

The chapters are no single road. Magic II opens after the first quest of Magic I. Magic VII needs steam machines and a nether star, nothing more. XIII to XV run beside the tech chapters from EV to MAX. Fifteen quests are optional, because nothing else asks for their items.

### Where the lines meet

Magic needs steel, glass and circuits, so its quests name tech quests as prerequisites. Technology first asks for a magic quest at EV, and from UV on every tech quest has some behind it. These tech quests have a direct link:

| Tech quest | Voltage | Material | Magic quest |
| --- | --- | --- | --- |
| EV Field Generator, Quantum Star, Crystal Processor | EV, IV, LuV | Nether star | Three heads on soul sand (VI) |
| Naquadah Ingot | IV | Ore from the End | Twelve of sixteen (VIII) |
| Circuits by the line, UHV emitters and sensors | UV, UHV | Fluxed electrum | Moonlight in the wires (XV) |
| A mirror maze | UHV | Photonic crystallite and quicksilver | Light that keeps its shape (XV), Quicksilver Ingot (X) |
| Unstable Gaia Soul | UIV | The soul itself | No more duels (XI) |
| Exotic Processor | UIV | Sanguinite | Blood of the Nether (XV) |
| Bent by gravity | UIV | Laureril and sanguinite | Laureril Ingot (XI), Blood of the Nether (XV) |
| Legendarium Ingot | UXV | Five of the nine metals | Nine metals, five spells (XV) |
| Blood of the dragon | UXV | Infused Dragon's Breath | Three from one bottle (VIII) |
| The dragon wakes | MAX | Source energy catalyst crystals | Source Energy Catalyst Crystal (XIV) |

The other tech quests reach magic through these. In return, the Everlasting Guilty Pool at the end of Magic XV needs the field generator of MAX.

### Rules for both lines

The layout and the English and Chinese texts of the tech and magic chapters are original, because GTO reserves all rights to its quest texts. Tasks only look at items and never take them. Item rewards are paid once per team. Experience goes to each player.

Six milestones provide building concrete. The first tools, solid boiler, steel, LV hull, steam turbine and LV assembler each unlock one team claim. Choose one of [16 colors](../../pack/config/ftbquests/quests/reward_tables/concrete.json5) per milestone and receive nine stacks of that color (576 blocks) at once. The team can repeat colors and leave choices unclaimed. Steam and LV each provide 27 stacks, a total of 3,456 blocks per team. FTB stores the table ID as a hexadecimal string and reads the choice reference as a decimal number.

Tech and magic prerequisites follow the recipes. If a quest cannot be done without the items, research or landing of another quest, that quest is among its prerequisites, directly or through others. Keep it that way when a recipe or a quest changes. A machine part that only happens to be a task of the other line, such as the Stabilizer Core, needs no link.

### Story

Eighteen tech quests, from the first flint axe to the last one of Tech XV, and one in Magic XIV also tell what happened to Pelara. The YAML keeps these texts under [`story`](../../localization/README.md#format), apart from the tips. No one needs them to finish a quest. This is what happened:

1. GregTech™ copied Pelara into an ME network. This backup is the [Pelara Mirror](../core/ae2.md#pelara-mirror). Plants come out yellow, and animals and people do not come out at all. The living roots of the Anima Tree come out as crystal. Certus quartz and Sky Stone are no copies but the storage itself. Ore is missing, because a copy would count as income. Accounting keeps it on a cell of its own.
2. On the same day, employee F-273 spilled liquid ice. The story of the Cold Ice Freezer says that this employee has disappeared. They hid from the chairman in the Mirror.
3. The next day was the company outing. All of Pelara went to the Nether, villagers and livestock included. Meanwhile the first Bedrock Drilling Rig ran ten times. Then it broke the bedrock, and Pelara with it.
4. By the evening the land was back from the Mirror and the ore from Accounting. Grass and sky came back yellow, so the design department painted them. Factories had never been in the backup. The network went down and shut F-273 in.
5. The player is the first employee on site and works through the recovery plan, from one flint axe to one block of bedrock. Their first ME network lets F-273 go home. From Tech IV on, F-273 writes down what they find out. The quest for the rig in Tech XII tells the rest.

Two voices tell it, and each text ends with its sender. The Recovery Department of GregTech™ writes memos without contractions. F-273 writes short notes with them.

The [catalogs](#catalogs) have a third voice. The Marketing Department of GregTech™ prints them and signs only the first page of each. Its pages are jokes about the machines and add nothing to the events above, and they do not give away how Pelara broke.

The magic quests keep their lines of flavor under `story` as well, such as "Pirates buried it." above the tip where to find the eye. These lines have no sender and add nothing to the events either.

Keep new texts in line with these rules:

- A clue may be unclear or misleading, but nothing in a story later turns out to be false. A catalog page says who makes a claim that is too good to be true, such as the label or the chairman.
- The story does not depend on Stellaris or its worlds.

## Natural History

[Mineralogy](../../pack/config/ftbquests/quests/chapters/mineralogy.json5) is a field guide and a collection for the team. It never gates technology or magic. The book opens at the field notebook. The ten method entries below it cover indicators, ore bodies, prospecting, Blacklight, washing, sampling, surveying, open pits, density maps and satellite leads. The first two use reading checkmarks. The others check equipment, so handling a tool is enough to complete its entry.

There is one quest for each of the 407 entries in the [mineral catalog](../core/ores.md#mineral-catalog). Mineralogy contributes 217 materials, including its 213 additional specimens, Fluorite, Wolframite, Phosphorite and Lunea Cheese. GregTech supplies 148 entries and Core supplies 42. Ore hosts and gem grades share a single quest. Any player can record a sample for the team without consuming it.

| Frame | Samples | Completion |
| --- | ---: | --- |
| Circle | 357 | Record every field sample, then tick the 24 hexagonal bundle and shulker box badges to unlock the curator entry. |
| Diamond | 3 | Red Beryl, Taaffeite and Grandidierite are optional. |
| Rounded square | 47 | Four optional reference cases cover catalog materials without a direct Mineralogy deposit. Their notes describe terrain, processing and orbital cargo. |
| Rounded square beside the Ender Chest | 7 | Ancient Debris, Resonant Quarz, Sculk Ore, Silence Ore, Novite, Astrum Vitreus and Sky Stone are optional finds outside the catalog. |

The [Smart Filter](../../scripts/port/mineralogy_quests.py) reads `#gregtech_mineralogy:specimens/<name>` for a catalog entry or [`#gregtech_mineralogy:native_finds/<name>`](../../mods/gregtech-mineralogy/src/main/resources/native_finds) for an optional find. A named ore, raw sample, storage block, crushed or washed ore, dust or gem can count. The item check cannot tell where the sample came from. Aquamarine and Morganite both refine to Beryl dust. The clean dust records Beryl alone.

Quartz, Nether Quartz and Certus Quartz have independent entries. Ordinary and charged Certus crystals, all four budding grades, the three bud sizes and the cluster record the same Certus sample. For Sky Stone, collect the plain AE2 block. The quest explains how to brush Suspicious Sky Stone. Tech III covers Printed Silicon, Fluix synthesis and Entro cultivation.

### Maintaining the collection

1. Add the material to [Mineralogy's catalog](../../mods/gregtech-mineralogy/src/main/catalog/minerals.json). Its [build](../../mods/gregtech-mineralogy/gradle/catalog.gradle) generates all specimen tags. Add any native items or substitutions in [sample_items.json](../../mods/gregtech-mineralogy/src/main/catalog/sample_items.json). Keep each item exclusive to one material.
2. Append the short name to the appropriate case in [the layout](../../scripts/port/mineralogy_quests.py). Each case holds 24 slots. Keep existing slots in order so quest IDs stay stable. Case F holds rare pockets from slot 01 and the separate native collection from slot 80. Update the English and Chinese field notes in [the quest sources](../../localization/README.md#format), checking deposit names, heights, regional restrictions and processing parents.
3. With Mineralogy checked out, run `.\\dev.ps1 port-lang` to regenerate the chapter and languages. Run `packwiz refresh` in `pack/`, then `.\\dev.ps1 check-tools`. The [chapter checks](../../scripts/tests/test_mineralogy_quests.py) compare the roster with the addon and check placement, translations and eligibility. Run Mineralogy's `SpecimenTagTest` after changing sample data.

## Editing texts

Titles and descriptions are in `localization/mit/<language>/quests/`, with one file per chapter and [short quest IDs as keys](../../localization/README.md#format). What the [catalogs](#catalogs) take from GTOCore's tooltips is in files of the same names in `localization/gto/<language>/quests/`. Run `.\dev.ps1 port-lang` after editing them. It writes the files in `pack/config/ftbquests/quests/lang/`. Copy texts typed in FTB's own editor into the YAML, because the next run overwrites those files.

## Authoring tasks

FTB Quests needs the `.json5` extension, but write the files as [normal JSON](configuration.md#editing-and-verification). Use these task types. Each task also needs an [ID](#ids). The installed mod and preset checks run on the server. A client-only mod cannot satisfy a dedicated server check.

| Task type | Fields | Completion rule |
| --- | --- | --- |
| gtoceum_core:research | node | The effective team has unlocked the named research node. Clicking the task opens the team tree. |
| gtoceum_core:mod | mod_id | The server has loaded that mod. A blank or unknown ID stays locked. |
| gtoceum_core:difficulty | preset | The pack supports normal. Use any to accept every preset. Easy, expert and unknown values stay locked. This is independent of vanilla world difficulty. |
| gtoceum_core:scheduled | interval_seconds, in_game_time, fixed_boundary | A positive interval allows the first completion immediately. Later runs use the last completion of this quest by this team. Set the quest itself to repeatable. |

For example, a daily check-in can use interval_seconds = 86400 with fixed_boundary enabled. Wall time is the default. Fixed wall-clock boundaries count from the Unix epoch, so the daily reset is midnight UTC. In game time the clock counts overworld ticks at 20 ticks per second and stops while the server is offline. Without fixed boundaries a full interval must pass after completion. Expiring the timer never spends the next interval on its own. FTB's own repeat cooldown and task ordering also apply.

## IDs

Every chapter group, chapter, quest, task and reward has its own ID of ten zeros and six hexadecimal digits, such as `0000000000A11001`. The YAML texts use only the six digits:

| Digit | Meaning | Values |
| --- | --- | --- |
| 1 | Line | `A` Technology, `B` Magic, `E` Natural History, `F` Miscellaneous |
| 2 | Chapter in the line | `0` for a group, `1` to `F` for chapters. Mineralogy uses `E1`, GregTech `F1`, the Machine Catalog `F2` and the Circuit Catalog `F3` |
| 3 | Type | `0` group or chapter, `1` quest, `2` task, `3` reward |
| 4 to 6 | Number | Hexadecimal, from `001`. Groups and chapters use `000`. In Mineralogy the first digit selects the case. In cases 1 to E the bundle badge uses slot 00 and the shulker box badge uses 80. Each badge is followed by its samples. Case 0 is the field guide. In the catalogs the first digit is the section, and the other two are `00` for its heading or the place of a page. In the Circuit Catalog, these two are the row and the voltage tier. |

Use a letter from `A` to `F` for a new line too. YAML tools take an ID like `1E1001` for a number.

FTB's own editor gives random IDs. Renumber what you make there. If two objects share an ID, FTB Quests gives one of them a random ID without a warning, and its text is lost. `.\dev.ps1 check-tools` reports duplicates and IDs of any other form.

## Exchanges and recipe links

Use linear progression and a prerequisite quest ID for a gated exchange. Use an item task with consume_items enabled for payment and an item reward for delivery. Set team_reward explicitly to choose between one payout for the team and one payout for each player. The [ME Quest Detector](../core/ae2.md) requires separate consent before spending items. The [multiplayer fixture](../../scripts/verify/logins.py) has a working example with three prismarine shards and a 67-item reward. It is absent from player worlds. The [Trading Station](../core/machines.md#arcade-and-trading) and its coins work without this framework.

FTB XMod Compat links the available quest to JEI through its input and reward. The quest must be searchable, available to the team, and enabled for the recipe viewer. Give it a visible reward with an ingredient icon. Advancement-only links with no item reward remain in the book.

## Permissions and delivery

FTB checks editor permission and editing mode. Ordinary players cannot edit the book. Operators keep access to the native editor. Chapter names have no effect on permissions.

When a player claims an item reward during death, FTB still checks eligibility, computes random bonuses and splits large counts. The server queues the resulting stacks for that player and delivers them after respawn or login. Pending items count toward the single-copy option. Full inventories use Minecraft’s normal overflow behavior. Machine claims keep FTB's own inventory destination.

## Checks

- Run `.\dev.ps1 check-tools` to compare the catalogs and Mineralogy with their sources and to find missing texts and wrong IDs.
- Run `.\dev.ps1 verify-pack --reuse gto_recipes` to check the GregTech links, the Mineralogy filters and groups, the items and both translations of the tech and magic chapters, task registration, JSON5 and network serialization, timers, missing mods and research ownership.
- Run `.\dev.ps1 verify-logins --1080p` to exercise two independent teams, a gated exchange, JEI lookup, changes in membership and one-time reward delivery through both respawn modes.
- Run `.\dev.ps1 verify-space --reuse --restore-backup` to reopen the saved timers and pending items on disk and in a scheduled FTB archive.
