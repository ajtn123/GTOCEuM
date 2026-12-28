# Quests

The quest book has [four groups](../../pack/config/ftbquests/quests/chapter_groups.json5). Within a group, `order_index` starts at zero and the chapter IDs start at one.

| Group | ID | Chapters | Quests |
| --- | --- | --- | ---: |
| Technology | `A00000` | Tech I to XV | 442 |
| Magic | `B00000` | Magic I and II | 38 |
| Natural History | `E00000` | Mineralogy | 239 |
| Miscellaneous | `F00000` | GregTech | 6 |

## Miscellaneous

The [GregTech chapter](../../pack/config/ftbquests/quests/chapters/gregtech.json5) links five personal equipment advancements to the first team research unlock. The advancements grant the equipment. Repeating a quest or joining a party cannot claim a second copy through the chapter.

## Technology and magic

Fifteen tech chapters with 442 quests follow this pack's own recipes from flint tools to MAX voltage. There is one chapter for steam and one for each voltage from LV up. Tech II to Tech XIII each lead to the machine hull of the next voltage. Together they ask for all 15 destinations and 102 of the 153 research nodes.

| Chapter | Voltage | Quests | Covers |
| --- | --- | --- | --- |
| [Tech I](../../pack/config/ftbquests/quests/chapters/tech_1.json5) | Steam | 27 | Flint tools, steam machines, the Primitive Blast Furnace, the Coke Oven, the Brick Kiln, the first circuit and ULV machines. Steam power alone reaches every item in it. |
| [Tech II](../../pack/config/ftbquests/quests/chapters/tech_2.json5) | LV | 20 | The first electric machines, the Electric Blast Furnace and aluminium |
| [Tech III](../../pack/config/ftbquests/quests/chapters/tech_3.json5) | MV | 29 | Silicon wafers, polyethylene, the Ancient Reactor, the first ME network and stainless steel |
| [Tech IV](../../pack/config/ftbquests/quests/chapters/tech_4.json5) | HV | 28 | The cleanroom, large multiblocks, titanium, ME autocrafting and wireless access |
| [Tech V](../../pack/config/ftbquests/quests/chapters/tech_5.json5) | EV | 32 | The first rocket, Earth orbit, the Moon, Mars, Mercury and Venus, the platinum metals and the first research |
| [Tech VI](../../pack/config/ftbquests/quests/chapters/tech_6.json5) | IV | 29 | The assembly line and its research, naquadah, larger machines and Ceres |
| [Tech VII](../../pack/config/ftbquests/quests/chapters/tech_7.json5) | LuV | 24 | The first fusion reactor, crystal processors, data orbs, lasers, Io and Ganymede |
| [Tech VIII](../../pack/config/ftbquests/quests/chapters/tech_8.json5) | ZPM | 29 | The Research Data Center, special ceramics, wetware, Enceladus, Titan, Pluto and Saturn Ring |
| [Tech IX](../../pack/config/ftbquests/quests/chapters/tech_9.json5) | UV | 30 | Nanites, fibers, circuits by the line, Glacio, Solar Surface, the Space Station and the Space Elevator |
| [Tech X](../../pack/config/ftbquests/quests/chapters/tech_10.json5) | UHV | 34 | Elevator modules, Barnarda C, bioware, optical processors and the fourth fusion reactor |
| [Tech XI](../../pack/config/ftbquests/quests/chapters/tech_11.json5) | UEV | 24 | The Stellar Forge, optical computers, antimatter and the Hyper Reactor |
| [Tech XII](../../pack/config/ftbquests/quests/chapters/tech_12.json5) | UIV | 33 | Bedrock, exotic processors, planet drilling and the first Dyson swarm module |
| [Tech XIII](../../pack/config/ftbquests/quests/chapters/tech_13.json5) | UXV | 34 | The Dyson sphere, space probes, cosmic processors and Starmetal |
| [Tech XIV](../../pack/config/ftbquests/quests/chapters/tech_14.json5) | OpV | 33 | Quantum chromodynamic charges, Infinity, supracausal processors and the Road Of Heaven |
| [Tech XV](../../pack/config/ftbquests/quests/chapters/tech_15.json5) | MAX | 36 | Antimatter power, the Eye Of Harmony, MAX components, the draconic cores and the last research |

Two magic chapters follow [magic progression](../core/magic.md). [Magic I](../../pack/config/ftbquests/quests/chapters/magic_1.json5) runs from the first flower to the Guardian of Gaia, with Source, the Mana Infuser and Laureril beside it. [Magic II](../../pack/config/ftbquests/quests/chapters/magic_2.json5) covers Gaia Spirits in bulk, Gaiasteel, Ego, the twelve relics and the journey to Alfheim.

The layout and the English and Chinese texts of the tech and magic chapters are original, because GTO reserves all rights to its quest texts. Tasks only look at items and never take them. Item rewards are small supplies, paid once per team. Experience goes to each player. No reward skips a step of the chapter.

Tech and magic prerequisites follow the recipes. If a quest cannot be done without the items, research or landing of another quest, that quest is among its prerequisites, directly or through others. Keep it that way when a recipe or a quest changes.

## Natural History

[Mineralogy](../../pack/config/ftbquests/quests/chapters/mineralogy.json5) is a field guide and a collection for the team. It never gates technology or magic. The book opens at the field notebook. The ten method entries below it cover indicators, ore bodies, prospecting, Blacklight, washing, sampling, surveying, open pits, density maps and satellite leads. The first two use reading checkmarks. The others check equipment, so handling a tool is enough to complete its entry.

Each of the 213 materials registered in [Specimens.java](../../mods/gregtech-mineralogy/src/main/java/cc/aoii/mineralogy/Specimens.java) has one independent quest. The [mineral catalog](../core/ores.md#mineral-catalog) classifies them as 173 species, 38 varieties, Amber and Chert. Ore hosts and gem grades share the same quest. The four other Mineralogy entries in the catalog have separate registrations. Fluorite, Wolframite, Phosphorite and Moon Cheese have no specimen quest.

Follow the round icons in any order. A named sample in a player's inventory records a find without consuming it. The three diamond frames for Red Beryl, Taaffeite and Grandidierite are optional. Each collection has a different coloured bundle. Tick it after finding its contents. The fourteen bundles account for all 210 ordinary specimens and unlock the curator entry. The bundles and curator are optional too. All progress uses FTB Quests and its team data.

Each specimen has a [Smart Filter](../../scripts/port/mineralogy_quests.py) for its own item tag. A sample can be an ore in any registered host, raw ore, a storage block, crushed or washed ore, named dust or an available gem grade. Aquamarine and Morganite both refine to Beryl dust. The clean dust records Beryl alone. Deposits in the guide are leads. An item check cannot tell how a team obtained its sample.

### Maintaining the collection

1. Put new specimens at the end of the appropriate case in [the layout](../../scripts/port/mineralogy_quests.py). Each case holds 24 slots. Keep existing slots in order so quest IDs stay stable. Reserve case F for collectible pockets.
2. Add the matching short IDs, names, subtitles and field notes to [English](../../localization/mit/en_us/quests/mineralogy.yaml) and [Chinese](../../localization/mit/zh_cn/quests/mineralogy.yaml). Check the deposit names, centre heights, regional restrictions and processing parents against [Mineralogy](../core/ores.md).
3. With Mineralogy checked out, run `.\dev.ps1 port-lang` to regenerate the chapter, [item tags](../../core/src/main/resources/data/gtoceum_core/tags/item/specimens) and languages. Run `packwiz refresh` in `pack/`, then `.\dev.ps1 check-tools`. The [chapter checks](../../scripts/tests/test_mineralogy_quests.py) compare the roster with the addon and check layout, membership, translations and eligibility.

## Editing texts

Titles and descriptions are in `localization/mit/<language>/quests/`, with one file per chapter and [short quest IDs as keys](../../localization/README.md#format). Run `.\dev.ps1 port-lang` after editing them. It writes the files in `pack/config/ftbquests/quests/lang/`. Copy texts typed in FTB's own editor into the YAML, because the next run overwrites those files.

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
| 2 | Chapter in the line | `0` for a group, `1` to `F` for chapters. Mineralogy uses `E1`, GregTech uses `F1` |
| 3 | Type | `0` group or chapter, `1` quest, `2` task, `3` reward |
| 4 to 6 | Number | Hexadecimal, from `001`. Groups and chapters use `000`. In Mineralogy the first of the three digits selects the case and the last two select a slot. Case 0 is the field guide. Slot 00 in cases 1 to E is the collection badge. |

Use a letter from `A` to `F` for a new line too. YAML tools take an ID like `1E1001` for a number.

FTB's own editor gives random IDs. Renumber what you make there. If two objects share an ID, FTB Quests gives one of them a random ID without a warning, and its text is lost. `.\dev.ps1 check-tools` reports duplicates and IDs of any other form.

## Exchanges and recipe links

Use linear progression and a prerequisite quest ID for a gated exchange. Use an item task with consume_items enabled for payment and an item reward for delivery. Set team_reward explicitly to choose between one payout for the team and one payout for each player. The [ME Quest Detector](../core/ae2.md) requires separate consent before spending items. The [multiplayer fixture](../../scripts/verify/logins.py) has a working example with three prismarine shards and a 67-item reward. It is absent from player worlds. The [Trading Station](../core/machines.md#arcade-and-trading) and its coins work without this framework.

FTB XMod Compat links the available quest to JEI through its input and reward. The quest must be searchable, available to the team, and enabled for the recipe viewer. Give it a visible reward with an ingredient icon. Advancement-only links with no item reward remain in the book.

## Permissions and delivery

FTB checks editor permission and editing mode. Ordinary players cannot edit the book. Operators keep access to the native editor. Chapter names have no effect on permissions.

When a player claims an item reward during death, FTB still checks eligibility, computes random bonuses and splits large counts. The server queues the resulting stacks for that player and delivers them after respawn or login. Pending items count toward the single-copy option. Full inventories use Minecraft’s normal overflow behavior. Machine claims keep FTB's own inventory destination.

## Checks

- Run `.\dev.ps1 verify-pack --reuse gto_recipes` to check the GregTech links, the Mineralogy filters and groups, the items and both translations of the tech and magic chapters, task registration, JSON5 and network serialization, timers, missing mods and research ownership.
- Run `.\dev.ps1 verify-logins --1080p` to exercise two independent teams, a gated exchange, JEI lookup, changes in membership and one-time reward delivery through both respawn modes.
- Run `.\dev.ps1 verify-space --reuse --restore-backup` to reopen the saved timers and pending items on disk and in a scheduled FTB archive.
