# Localization

Write the game's texts in the YAML files here. Scripts convert them into the files the game loads. Do not edit those JSON and JSON5 files by hand, because the next run overwrites them.

| YAML | Texts | Converted into |
| --- | --- | --- |
| `mit/<language>/quests/<chapter>.yaml` | The quests | `pack/config/ftbquests/quests/lang/<language>/<chapter>.json5` |
| `mit/<language>/core.yaml` | Names, tooltips and messages of GTOCEuM's own features | `gtoceum_core/<language>.json`, together with the names that Core takes from GTOCore |
| `gto/<language>/core.yaml` | Texts with GTOCore's wording, also where GTOCEuM changed it | The same file |
| `gto/<language>/tooltips.yaml` | Lines of GTOCore's machine tooltips that GTOCEuM changed or leaves out | `gtoceum_tooltips/<language>.json`, together with GTOCore's other lines |

The first two folders keep [licenses](#licensing) and languages apart. Below them, split the files as you like. The scripts read all of them and go by the keys.

`core/build.gradle` packs `gtoceum_core/` and `gtoceum_tooltips/` as `assets/<folder>/lang/`. `lib/build.gradle` does the same with `gtoceum_lib/`, which does not exist yet because Lib has no texts.

## Editing

1. Edit English and Chinese together. Both need the same keys, and each quest needs the same number of paragraphs in both.
2. Run `./dev.ps1 port-lang` from the repository root. When you leave out a line of a machine tooltip or remove an entry from `tooltips.yaml`, run `./dev.ps1 port-machines` instead. It reads GTOCore's line again and updates the ported machines.
3. After a change to a quest, run `packwiz refresh` from `pack/`.
4. Commit the converted files with the YAML. `./dev.ps1 check-tools` fails when they do not match.

The commands need [uv](https://docs.astral.sh/uv/), which runs the pinned YAML parser. Core's names also need the checkout in `local/original/GTOCore-Main`. Without it, `port-lang` stops after the quests and tooltips. [Language files](../docs/core-port.md#language-files) describes what comes from GTOCore. A text in the YAML replaces the one from GTOCore.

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

Quests are grouped by chapter file. A quest's key is the last six digits of its [ID](../docs/quest-integration.md#ids). Each list entry is one paragraph:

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

Under `gtoceum_tooltips`, a key without a text leaves out that line of GTOCore's. `_templates` holds the patterns that `gen_lang.py` applies to GTOCore's names.

## Licensing

Put a text in `gto/` when its English or Chinese wording comes from GTOCore, also after you change it. Put all other texts in `mit/`. The first line of each YAML file states its license. JSON has no comments, so this section states the licenses of the JSON files.

- `mit/` holds GTOCEuM's own texts under the MIT License. They stay MIT in the converted files.
- `gto/`, `gtoceum_core/` and `gtoceum_tooltips/` hold [texts from GTOCore](#texts-from-gtocore) under two licenses.
- GTOCore's quest texts (`gtocore.quest.*`) and monitor system are All Rights Reserved. Do not copy texts from either.
- Texts taken from another project keep that project's license. Give them a folder of their own beside `mit/` and `gto/`, and add it to `LICENSES` in `scripts/core-port/translations.py`. For example, GTO-Translations is CC BY-NC-SA 4.0.

### Texts from GTOCore

[GTOCore](https://github.com/GregTech-Odyssey/GTOCore-Main) is by GregTech Odyssey and GTOCore's contributors. The machine tooltips are its statistics, tips and stories at `7c444ff686aa021e231d4e7dcb3a5aa85b1e25d5`. They come from these files in `src/main/java/com/gtocore/common/data/`:

- `translation/GTOMachineTooltips.java`, `GTOMachineTooltipsA.java`, `GTOMachineStories.java` and `ComponentSlang.java`
- `GTOMachines.java` and `machines/`

Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)

[GregTech Odyssey's license statement](https://github.com/GregTech-Odyssey/GregTech-Odyssey/blob/main/README.md#license) puts GTOCore's code under PolyForm Noncommercial and its texts under CC BY-NC-SA. Most of these texts are written inside the code, so either could apply. Follow both:

- [PolyForm Noncommercial License 1.0.0](../core/LICENSES/PolyForm-Noncommercial-1.0.0.txt)
- [Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International](../core/LICENSES/CC-BY-NC-SA-4.0.txt) (<https://creativecommons.org/licenses/by-nc-sa/4.0/>)

GTOCEuM shares its changed texts under the same terms. Use them only for noncommercial purposes, keep the notice and attribution above, say what you changed and share your changes under these terms too. GregTech Odyssey does not endorse GTOCEuM, and the texts come without warranties. Core's jar carries both license texts and [NOTICE-GTO.md](../core/NOTICE-GTO.md).

GTOCEuM made these changes:

- The texts were moved out of GTOCore's Java code into language files, many of them with new keys.
- "EMI" became "JEI", the recipe viewer of this pack.
- Other names and messages were reworded to fit the port. `gto/<language>/core.yaml` holds them.
- Tooltip lines of machines that GTOCEuM lacks, or describes in its own words, were left out.
- Tooltip lines that do not hold for GTOCEuM's machines were rewritten or removed. `gto/<language>/tooltips.yaml` lists each one.
