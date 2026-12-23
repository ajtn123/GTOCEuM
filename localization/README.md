# Localization

This folder holds the language files of everything this repository builds, with one folder per namespace.

| Folder | Mod | Packed by | Written by |
| --- | --- | --- | --- |
| `gtoceum_core/` | GTOCEuM Core | `core/build.gradle`, as `assets/gtoceum_core/lang/` | `scripts/core-port/gen_lang.py` |
| [`gtoceum_tooltips/`](gtoceum_tooltips/README.md) | GTOCEuM Core, wording of GTOCore's machine tooltips | `core/build.gradle`, as `assets/gtoceum_tooltips/lang/` | `scripts/core-port/port_machines.py` |
| `gtoceum_lib/` | GTOCEuM Lib | `lib/build.gradle`, as `assets/gtoceum_lib/lang/` | Not created yet; Lib has no texts |

Core packages only the JSON files in its language directory.

To add a language, add a file named for its Minecraft language code, such as `ja_jp.json`, next to `en_us.json`.

## Editing core translations

Edit [en_us.yaml](gtoceum_core/en_us.yaml) and [zh_cn.yaml](gtoceum_core/zh_cn.yaml) together. Each contains the pack’s explicit names, overrides and templates. The generator imports the remaining names from Java and upstream resources. Explicit translations take precedence.

The generator joins nested keys with dots. For example, this entry produces `block.gtoceum_core.zpm_me_eu_output`.

```yaml
block:
  gtoceum_core:
    zpm_me_eu_output: "ZPM ME EU Output Interface"
```

When a key has its own text and child entries, use `_value` for the parent. Quote numeric segments such as `"0"`. The generator rejects duplicate paths and mismatched sets of explicit keys across languages.

```yaml
gtoceum_core:
  gui:
    output_priority:
      _value: "Multiblock Output Priority"
      desc: "Higher values receive multiblock outputs first"
```

Run `./dev.ps1 port-lang` from the repository root. It uses uv to run the pinned YAML parser and reads `local/original/GTOCore-Main`. Keep both generated JSON files alongside the YAML. Direct edits to generated JSON are overwritten on the next run.

The script reads GTOCore's sources and generated language files. [Language files](../docs/core-port.md#language-files) describes what comes from where.

Strings added in the forks under `mods/` stay in each fork's own language files. Those mods are built separately, and their changes may go upstream.

## Licensing

- `gtoceum_core/`: the files hold texts from GregTech Odyssey's GTOCore. GTOCore's code is under the PolyForm Noncommercial License 1.0.0, and its texts are under CC BY-NC-SA 4.0 by [GregTech Odyssey's license statement](https://github.com/GregTech-Odyssey/GregTech-Odyssey/blob/main/README.md#license). Most of these texts are written inside GTOCore's code, so both can apply. Follow both: keep the use noncommercial, keep the notice and attribution, note changes and share adapted texts under the same terms. Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey). See `core/NOTICE-GTO.md` and `core/LICENSES/`. Core's jar carries both.
- `gtoceum_tooltips/`: only GTOCore's wording and its adaptations, under the same two licenses. See its [README](gtoceum_tooltips/README.md). Keep new texts of our own in `gtoceum_core/`.
- GTOCore's quest texts (`gtocore.quest.*`) and monitor system are All Rights Reserved. Do not copy texts from either.
- Texts taken from another project keep that project's license. Note it here for the files that hold them. For example, GTO-Translations is CC BY-NC-SA 4.0, so its texts would need their own files and attribution.
