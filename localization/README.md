# Localization

Write the game's texts in the YAML files here. Scripts convert them into the files the game loads. Do not edit those JSON and JSON5 files by hand, because the next run overwrites them.

| YAML | Texts | Converted into |
| --- | --- | --- |
| `mit/<language>/quests/<chapter>.yaml` | The quests | `pack/config/ftbquests/quests/lang/<language>/<chapter>.json5` |
| `mit/<language>/core.yaml` | Names, tooltips and messages of GTOCEuM's own features | `gtoceum_core/<language>.json`, together with the names that Core takes from GTOCore |
| `gto/<language>/core.yaml` | Texts with GTOCore's wording, also where GTOCEuM changed it | The same file |
| `gto/<language>/tooltips.yaml` | Lines of GTOCore's machine tooltips that GTOCEuM changed or leaves out | `gtoceum_tooltips/<language>.json`, together with GTOCore's other lines |

The first two folders keep [licenses](#licensing) and languages apart. Below them, split the files as you like. The scripts read all of them and go by the keys.

`core/build.gradle` packs `gtoceum_core/` and `gtoceum_tooltips/` as `assets/<folder>/lang/`.

## Editing

1. Edit English and Chinese together. Both need the same keys, and each quest needs the same number of paragraphs in both.
2. Run `./dev.ps1 port-lang` from the repository root. When you leave out a line of a machine tooltip or remove an entry from `tooltips.yaml`, run `./dev.ps1 port-machines` instead. It reads GTOCore's line again and updates the ported machines.
3. After a change to a quest, run `packwiz refresh` from `pack/`.
4. Commit the converted files with the YAML. `./dev.ps1 check-tools` fails when they do not match.

`port-lang` also reads GTOCore's names, so it needs the [checkout](../docs/PORTING.md#references) in `local/original/GTOCore-Main`. [Language files](../docs/PORTING.md#language-files) describes what comes from GTOCore. A text in the YAML replaces the one from GTOCore.

The scripts write English and Simplified Chinese. To add another language to Core, add a JSON file named for its Minecraft language code, such as `gtoceum_core/ja_jp.json`.

Strings added in the forks under `mods/` stay in each fork's own language files. Those mods are built separately, and their changes may go upstream.

## Format

Dots join the nested keys. `_value` is the text of a key that also has child keys. This gives `gtoceum_core.gui.output_priority` and `gtoceum_core.gui.output_priority.desc`:

```yaml
gtoceum_core:
  gui:
    output_priority:
      _value: Multiblock Output Priority
      desc: Higher values receive multiblock outputs first
```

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
- Texts taken from another project keep that project's license. Give them a folder of their own beside `mit/` and `gto/`, and add it to `LICENSES` in `scripts/port/translations.py`. [Licensing](../docs/LICENSING.md#sources) lists what may be used. GTOCore's quest and monitor texts may not.

### Texts from GTOCore

The machine tooltips are GTOCore's statistics, tips and stories at `89da3af61d72e972e49d77e904c4bf9ecc1a3224`. They come from these files in `src/main/java/com/gtocore/common/data/`:

- `translation/GTOMachineTooltips.java`, `GTOMachineTooltipsA.java`, `GTOMachineStories.java` and `ComponentSlang.java`
- `GTOMachines.java` and `machines/`

GTOCEuM made these changes:

- The texts were moved out of GTOCore's Java code into language files, many of them with new keys.
- "EMI" became "JEI", the recipe viewer of this pack.
- Other names and messages were reworded to fit the port. `gto/<language>/core.yaml` holds them.
- Tooltip lines of machines that GTOCEuM lacks, or describes in its own words, were left out.
- Tooltip lines that do not hold for GTOCEuM's machines were rewritten or removed. `gto/<language>/tooltips.yaml` lists each one.
