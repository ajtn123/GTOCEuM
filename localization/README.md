# Localization

Write the game's texts in the YAML files here. Scripts convert them into the files the game loads. Do not edit those JSON and JSON5 files by hand, because the next run overwrites them.

| YAML | Texts | Converted into |
| --- | --- | --- |
| `mit/<language>/quests/<chapter>.yaml` | The quests | `pack/config/ftbquests/quests/lang/<language>/<chapter>.json5` |
| `mit/<language>/core.yaml` | Names, tooltips and messages of GTOCEuM's own features | `gtoceum_core/<language>.json`, together with the names in `gto/<language>/names.json` |
| `gto/<language>/core.yaml` | Texts with GTOCore's wording, also where GTOCEuM changed it | The same file |
| `gto/<language>/tooltips.yaml` | Lines of GTOCore's machine tooltips that GTOCEuM changed or leaves out | `gtoceum_tooltips/<language>.json`, together with GTOCore's other lines |
| `mit/<language>/mods/<mod ID>.yaml` | Texts that GTOCEuM adds to a [mod in `mods/`](#mods-in-mods) | `src/localization/<mod ID>/<language>.json` in that mod |

The first two folders keep [licenses](#licensing) and languages apart, and `mods/` keeps the mods apart. Otherwise split the files as you like. The scripts read all of them and go by the keys.

`core/build.gradle` packs `gtoceum_core/` and `gtoceum_tooltips/` as `assets/<folder>/lang/`.

## Editing

1. Edit English and Chinese together. Both need the same keys, and each quest needs the same number of paragraphs in both.
2. Run `./dev.ps1 port-lang` from the repository root. When you leave out a line of a machine tooltip or remove an entry from `tooltips.yaml`, run `./dev.ps1 port-machines` instead. It reads GTOCore's line again and updates the ported machines.
3. After a change to a quest, run `packwiz refresh` from `pack/`.
4. Commit the converted files with the YAML, those of a mod in its own repository. `./dev.ps1 check-tools` and `./dev.ps1 build` fail when they do not match.

Only new content needs `./dev.ps1 port-names`, which reads GTOCore's names from the [checkout](../docs/PORTING.md#references) in `local/original/GTOCore-Main` and saves them in `gto/<language>/names.json`. [Language files](../docs/PORTING.md#language-files) describes what comes from GTOCore. A text in the YAML replaces the one from GTOCore.

The scripts write English and Simplified Chinese. To add another language to Core, add a JSON file named for its Minecraft language code, such as `gtoceum_core/ja_jp.json`.

`check-tools` also finds keys in core's code without a text, Chinese in an English text, texts whose languages have different values or numbers, and a bare `%` beside a value, which would show the whole text as code.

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

Write the exact value from the code, never a rounded one such as "about an hour", and write it as plain digits, such as `2100000000`. `port-lang` adds the separators, 2,100,000,000. In the name of a block or item it leaves the numbers alone, and gives a voltage tier and amperes GregTech's colors, so write `LV` without a color code.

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

Under `gtoceum_tooltips`, a key without a text leaves out that line of GTOCore's. `_templates` holds the patterns that `port-lang` applies to GTOCore's names.

## Licensing

Put a text in `gto/` when its English or Chinese wording comes from GTOCore, also after you change it. Put all other texts in `mit/`. The first line of each YAML file states its license. The [notices](../NOTICE.md) state the license of the JSON files and credit GregTech Odyssey.

- `mit/` holds GTOCEuM's own texts under the MIT License. They stay MIT in the converted files.
- `gto/`, `gtoceum_core/` and `gtoceum_tooltips/` hold texts from GTOCore under both of its licenses.
- `mods/` exists only in `mit/`. The LGPL and GPL of those mods do not allow GTOCore's noncommercial texts.
- Texts taken from another project keep that project's license. Give them a folder of their own beside `mit/` and `gto/`, and add it to `LICENSES` in `scripts/port/translations.py`. [Licensing](../docs/LICENSING.md#sources) lists what may be used. GTOCore's quest and monitor texts may not.

### Texts from GTOCore

The machine tooltips are GTOCore's statistics, tips and stories at `89da3af61d72e972e49d77e904c4bf9ecc1a3224`. They come from these files in `src/main/java/com/gtocore/common/data/`:

- `translation/GTOMachineTooltips.java`, `GTOMachineTooltipsA.java`, `GTOMachineStories.java` and `ComponentSlang.java`
- `GTOMachines.java` and `machines/`

`gto/<language>/names.json` holds GTOCore's names at the same commit.

GTOCEuM made these changes:

- The texts were moved out of GTOCore's Java code into language files, many of them with new keys.
- "EMI" became "JEI", the recipe viewer of this pack.
- Other names and messages were reworded to fit the port. `gto/<language>/core.yaml` holds them.
- Tooltip lines of machines that GTOCEuM lacks, or describes in its own words, were left out.
- Tooltip lines that do not hold for GTOCEuM's machines were rewritten or removed. `gto/<language>/tooltips.yaml` lists each one.
