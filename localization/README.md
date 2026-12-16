# Localization

This folder holds the language files of everything this repository builds, with one folder per namespace and one file per language:

| Folder | Mod | Packed by | Written by |
| --- | --- | --- | --- |
| `gtoceum_core/` | GTOCEuM Core | `core/build.gradle`, as `assets/gtoceum_core/lang/` | `scripts/core-port/gen_lang.py` |
| `gtoceum_lib/` | GTOCEuM Lib | `lib/build.gradle`, as `assets/gtoceum_lib/lang/` | Not created yet; Lib has no texts |

Each build packs its namespace's folder into its jar, so the jars contain the language files in the usual place.

To add a language, add a file named for its Minecraft language code, such as `ja_jp.json`, next to `en_us.json`.

## Generated files

`gtoceum_core/en_us.json` and `zh_cn.json` are generated, so editing them by hand loses the edit at the next run. Change the source or `gen_lang.py` instead, then rerun it:

```sh
python -I scripts/core-port/gen_lang.py local/original/GTOCore-Main core
```

The script reads GTOCore's sources and generated language files. [Language files](../docs/core-port.md#language-files) describes what comes from where.

Strings added in the forks under `mods/` stay in each fork's own language files. Those mods are built separately, and their changes may go upstream.

## Licensing

- `gtoceum_core/`: the files hold texts from GregTech Odyssey's GTOCore. They are under GTOCore's license, the PolyForm Noncommercial License 1.0.0. Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey). See `core/NOTICE-GTO.md` and `core/LICENSES/`. Core's jar carries both.
- Texts taken from another project keep that project's license. Note it here for the files that hold them. For example, GTO-Translations is CC BY-NC-SA 4.0, so its texts would need their own files and attribution.
