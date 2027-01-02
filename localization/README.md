# Localization

Write the game's texts in the YAML files here. Scripts convert them into the files the game loads. Do not edit those JSON and JSON5 files by hand, because the next run overwrites them.

| YAML | Texts | Converted into |
| --- | --- | --- |
| `mit/<language>/quests/<chapter>.yaml` | The quests and our own part of the [catalogs](../docs/pack/quests.md#catalogs) | `pack/config/ftbquests/quests/lang/<language>/<chapter>.json5` |
| `gto/<language>/quests/<chapter>.yaml` | The part of the catalogs that is based on GTOCore's tooltips | The same file |
| `mit/<language>/core.yaml` | Names, tooltips and messages of GTOCEuM's own features | `gtoceum_core/<language>.json`, together with the names in `gto/<language>/names.json` |
| `mit/<language>/planet_names.yaml` | [Planet names](#planet-names) for the pack, grouped by the mod that supplies each text | `planet_names/<namespace>/lang/<language>.json` |
| `gto/<language>/core.yaml` | Texts with GTOCore's wording, also where GTOCEuM changed it | The same file |
| `gto/<language>/tooltips.yaml` | Lines of GTOCore's machine tooltips that GTOCEuM words differently | `gtoceum_tooltips/<language>.json`, together with GTOCore's other lines |
| `mit/<language>/mods/<mod ID>.yaml` | Texts that GTOCEuM adds to a [mod in `mods/`](#mods-in-mods) | `src/localization/<mod ID>/<language>.json` in that mod |

The first two folders keep [licenses](#licensing) and languages apart, and `mods/` keeps the mods apart. Otherwise split the files as you like. The scripts read all of them and go by the keys.

`core/build.gradle` packs `gtoceum_core/` and `gtoceum_tooltips/` as `assets/<folder>/lang/`.

## Editing

1. Edit English and Chinese together. Both need the same keys, and the tips and the story of each quest need the same number of paragraphs in both.
2. Run `./dev.ps1 port-lang` from the repository root. `BRIEF` in [`scripts/port/tooltips.py`](../scripts/port/tooltips.py) lists the lines of GTOCore's machine tooltips that stay. When you change it or remove an entry from `tooltips.yaml`, run `./dev.ps1 port-machines` instead. It reads GTOCore's lines again and updates the ported machines.
3. After a change to a quest, run `packwiz refresh` from `pack/`.
4. Commit the converted files with the YAML, those of a mod in its own repository. `./dev.ps1 check-tools` and `./dev.ps1 build` fail when they do not match.

Only new content needs `./dev.ps1 port-names`, which reads GTOCore's names from the [checkout](../docs/PORTING.md#references) in `local/original/GTOCore-Main` and saves them in `gto/<language>/names.json`. [Language files](../docs/PORTING.md#language-files) describes what comes from GTOCore. A text in the YAML replaces the one from GTOCore.

The scripts write English and Simplified Chinese. To add another language to Core, add a JSON file named for its Minecraft language code, such as `gtoceum_core/ja_jp.json`.

`check-tools` also finds keys in core's code without a text, Chinese in an English text, texts whose languages have different values or numbers, a bare `%` beside a value, which would show the whole text as code, and [wordings](#terms) that the pack does not use.

### Planet names

Use the [star chart](../docs/core/space.md#star-chart) for player-facing names. Lumen, Viridia, the Pelara
Mirror and the star systems have the same names in IDs and in the mods that add them. Keep the original IDs of
the other worlds in commands, dimension data, resource paths and translation keys. The forked mods keep their
standalone names for those.

In `planet_names.yaml`, put each key under the namespace of the language file that supplies it.
Several mods supply `dimension.minecraft.overworld`. Give every copy the same text because Minecraft
loads a separate stack of resources for each namespace. Core puts these files in its built-in Stellaris
pack. The build also uses the English names for Pelara and Lunea in Stellaris's wiki and SD card data.

### Mods in `mods/`

Each mod stays complete on its own. `port-lang` writes our texts into its repository, and its build merges them with the language files that the mod has already, so its JAR has one file per language. Our text wins where both have a key.

- Write what GTOCEuM adds in `mit/<language>/mods/<mod ID>.yaml`.
- Leave the mod's own texts, their translations and texts from GTO's fork of it in the language files of the mod. They keep its license.
- `port-lang` also copies [the script that merges them](../scripts/port/localization.gradle) to `gradle/localization.gradle`. For a mod that gets its first texts, add `apply from: 'gradle/localization.gradle'` at the end of its `build.gradle`.
- `port-lang` skips mods that are not checked out.

## Format

Dots join the nested keys. `_value` is the text of a key that also has child keys. This gives `gtoceum_core.gui.output_priority` and `gtoceum_core.gui.output_priority.desc`:

```yaml
gtoceum_core:
  gui:
    output_priority:
      _value: Multiblock Output Priority
      desc: Higher values receive multiblock outputs first
```

Write the exact value from the code, never a rounded one such as "about an hour", and write it as plain digits, such as `2100000000`. [Style](#style) lists what the scripts then do with a text.

Write texts without quotes. Numbers, IDs and words such as `No` need none either. YAML only needs quotes around a text that

- starts with a symbol such as `%`, `[`, `{`, `*`, `&`, `#` or a quote,
- starts or ends with a space, or
- contains `: ` or ` #`, or ends with a colon.

Group titles live under `quests.chapter_groups.<short group ID>.title` in each language's `quests/chapter_groups.yaml`. They become FTB's `chapter_group.<full ID>.title` keys. See [Natural History](../docs/pack/quests.md#natural-history) for the Mineralogy chapter generator.

Quests are grouped by chapter file. A quest's key is the last six digits of its [ID](../docs/pack/quests.md#ids). Each list entry is one paragraph:

```yaml
quests:
  tech_1:
    title: "Tech I: The age of steam"
    A11001:
      title: First tools
      quest_desc:
        - Break gravel for flint and leaves for sticks.
        - The axe takes two flint, a plant fiber and a stick.
```

A quest's `story` is a second list beside its tips. What happened in the pack's world, and the jokes about it, go there. What helps to play goes into `quest_desc`, because players may skip a story. `port-lang` puts the story above the tips, in gray italics and with an empty line in between:

```yaml
    A11001:
      title: First tools
      story:
        - "Recovery plan, page 1: one flint axe."
        - — Recovery Department, GregTech™
      quest_desc:
        - Break gravel for flint and leaves for sticks.
```

Write it so that one sees who speaks. Only a line of flavor in a magic quest needs no sender. [Story](../docs/pack/quests.md#story) tells what has happened in the pack's world so far.

A quest can have a part in `gto/` and another in `mit/`, such as a story based on GTOCore's tooltip and tips of our own. `port-lang` joins the two lists of a key, with the paragraphs from `gto/` first. Any other key may only have one text, or `port-lang` stops.

A task can have a `title` too, beside the quests and under the last six digits of its own ID, such as `B12002`. Use one for a filter that takes any of several items, because FTB Quests would call it "Smart Filter".

Under `gtoceum_tooltips`, `_templates` holds the words that `port-lang` replaces in GTOCore's names of wireless machines. A text under `gtoceum_core.machine.<ID>.tooltip` shows below the name of that machine without any code. Keep it to what one has to know to use the machine. Its story and its details go into the [Machine Catalog](../docs/pack/quests.md#catalogs).

## Style

All texts of the pack follow one style, also those in the language files of the [mods](#mods-in-mods).

### Done by the scripts

`port-lang` and the builds of the mods apply [these rules](../scripts/port/style.py), so type a text the simple way:

- **Numbers** get separators, 2,100,000,000, except in names. A unit gets a space, `20 mB` and `298 K`, but `5%`. `L` becomes `mB`, `100C` becomes `100 °C`, `1-10` becomes `1–10` and `3×3` becomes `3x3`.
- **Colors:** The voltage tier and the amperes in a name get GregTech's colors, so write `LV` without a code. A line that goes back to gray after a highlight is gray from its start, and a color goes on after a value.
- **Spaces in Chinese:** Texts have a space between Chinese and Latin letters or numbers, `每 20 刻`. Names have none, `ME接口`, as in the game itself. A `%s` that stands for a name keeps the spaces you write.
- **Punctuation:** Chinese gets full-width marks outside formulas. Quotes are `"…"` in English and `“…”` in Chinese, and `...` becomes an ellipsis. One sentence ends without a period, several all have one. Quests and the books of Ars Nouveau keep the periods you write.
- **English names** get capitals for acronyms, small words in lower case, and hyphens in `Uranium-235`, `High-Pressure Steam`, `Self-Healing Adhesive` and `Rhodium-Plated Palladium`.

### To follow when writing

- A color code does not reach a value. In `§aHolds %s EU` the value has the color of the whole line, white in a tooltip. Set another one in the code.
- Give a value its unit in the text, not in the code, and format numbers with `FormattingUtil.formatNumbers`. Raw numbers show without separators.
- Rates are per tick: `EU/t`, `mB/t`. Only the throughput of items is `/s`. A tick is 刻 in Chinese. Other units stay Latin there, but durations are 天, 小时, 分钟 and 秒.
- A multiplier is `4x` everywhere, never `x4`. Chinese sentences use 倍. Formulas have spaces, `(1 + tier) × 2`, and look the same in both languages.
- A line of short facts is joined with ` · `. Put the label of a count first, `Jobs: 1`, so that no plural follows a 1. A dash in a sentence is ` — ` in English and `——` in Chinese.
- English titles, buttons and labels right before a value are in title case, `Mine Planning`, `Energy Use: %s EU/t`. Messages, sentences and labels before a sentence are not, `Requires completed quest: %s`.
- A switch reads `Label: On` and `Label: Off`, `标签：开启` and `标签：关闭`. Enabled is green and disabled is red.
- Description lines in tooltips are gray, so start them with `§7`. Their values are white or have a color with a meaning, `§7Stores up to §f%s EU`. Lines that also appear in books or on blocks get the gray in the code.
- Tooltips: `Hold Shift` for keys, `Right-click` and `Sneak-right-click` for actions, 右击 and 潜行右击 in Chinese.
- In sentences, materials, tools and general parts are lower case, such as steel, a screwdriver and input hatches. Blocks and items with a name of their own keep their capitals.
- The name of a button stands in quotes: `Press "Start"`, `点击“开始”`.
- Show the name of a world, never its ID: `dimension.<mod ID>.<world>`.

### Terms

The scripts replace or reject the wordings in the last column.

| English | Chinese | Not |
| --- | --- | --- |
| duration, energy use | 耗时, 耗能 | processing time, power consumption, 加工时间, 所需时间, 能耗 |
| parallels, multiplier | 并行数, 乘数 | parallelism, 并行度, 并行数量, 倍率 |
| chance | 概率 | probability, 几率, 机率 |
| EU/t | EU/t | EU/s |
| voltage tier, recipe tier, coil tier | 电压等级, 配方等级, 线圈等级 | |
| multiblock, controller | 多方块结构, 控制器 | multi-block |
| input hatch, energy hatch, dynamo hatch, input bus | 输入仓, 能源仓, 动力仓, 输入总线 | |
| machine casing, machine hull | 机械方块, 机器外壳 | mechanical casing, 机械外壳, 外壳方块 |
| recipe | 配方 | 合成表, 菜谱 |
| slot, inventory | 槽位, 物品栏 | 背包 |
| jetpack | 喷气背包 | |
| team | 队伍 | 团队 |
| enable, disable | 启用, 禁用 | 停用 |
| storage, storage cell | 存储, 存储元件 | 储存, 单元格 |
| monitor | 监控器 | 监视器 |
| dimension | 维度 | |
| pressure | 压力 | 压强 |
| etching | 蚀刻 | 刻蚀 |
| advanced, in names | 进阶 | |
| tungsten steel, aluminium, caesium | 钨钢, 铝, 铯 | tungstensteel, aluminum, cesium |
| cast, source, mana | 施放, 魔源, 魔力 | 施展 |
| right-click, sneak-right-click | 右击, 潜行右击 | right click, left click, 右键点击, 潜行右键 |
| Shift + click | Shift + 点击 | Shift+ |
| color, gray, center, armor, defense, fiber | | colour, grey, centre, armour, defence, fibre |
| | 你, 其他 | 您, 其它 |

## Licensing

Put a text in `gto/` when its English or Chinese wording comes from GTOCore, also after you change it. Put all other texts in `mit/`. The first line of each YAML file states its license. The [notices](../NOTICE.md) state the license of the JSON files and credit GregTech Odyssey.

- `mit/` holds GTOCEuM's own texts under the MIT License. They stay MIT in the converted files.
- `gto/`, `gtoceum_core/` and `gtoceum_tooltips/` hold texts from GTOCore under both of its licenses, and so do the converted quest files of the two catalogs.
- `mods/` exists only in `mit/`. The LGPL and GPL of those mods do not allow GTOCore's noncommercial texts.
- Texts taken from another project keep that project's license. Give them a folder of their own beside `mit/` and `gto/`, and add it to `LICENSES` in `scripts/port/translations.py`. [Licensing](../docs/LICENSING.md#sources) lists what may be used. GTOCore's quest and monitor texts may not.

### Texts from GTOCore

The machine tooltips and the [catalogs](../docs/pack/quests.md#catalogs) hold GTOCore's statistics, tips and stories at `89da3af61d72e972e49d77e904c4bf9ecc1a3224`. They come from these files in `src/main/java/com/gtocore/`:

- `common/data/translation/GTOMachineTooltips.java`, `GTOMachineTooltipsA.java`, `GTOMachineStories.java` and `ComponentSlang.java`
- `common/data/GTOMachines.java` and `machines/`
- `client/Tooltips.java` for the circuits

`gto/<language>/names.json` holds GTOCore's names at the same commit.

GTOCEuM made these changes:

- The texts were moved out of GTOCore's Java code into language files, many of them with new keys.
- "EMI" became "JEI", the recipe viewer of this pack.
- Other names and messages were reworded to fit the port. `gto/<language>/core.yaml` holds them.
- Stories and details were moved from the tooltips of the machines and circuits to the two catalogs and reworded. `gto/<language>/quests/` holds them.
- Tooltip lines of machines that GTOCEuM lacks, or describes in its own words, were left out.
- Tooltip lines that do not hold for GTOCEuM's machines were rewritten or removed. `gto/<language>/tooltips.yaml` lists the rewritten ones.
