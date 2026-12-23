# Wording of GTOCore's machine tooltips

These are the statistics, tips and stories that GregTech Odyssey wrote for GTOCore's machines, in English and Chinese. They are kept apart from GTOCEuM's own MIT code and texts.

| File | Content |
| --- | --- |
| `en_us.json`, `zh_cn.json` | The texts that GTOCEuM Core uses. `./dev.ps1 port-machines` writes them, so do not edit them by hand. |
| `changes.json` | Every line that GTOCEuM rewrote, and `null` for every line it left out. Edit this file, then run the command. |

Core's build packs the first two into its jar as `assets/gtoceum_tooltips/lang/`.

## Source and authors

- [GTOCore](https://github.com/GregTech-Odyssey/GTOCore-Main) at `7c444ff686aa021e231d4e7dcb3a5aa85b1e25d5`, by GregTech Odyssey and GTOCore's contributors
- `src/main/java/com/gtocore/common/data/translation/`: `GTOMachineTooltips.java`, `GTOMachineTooltipsA.java`, `GTOMachineStories.java` and `ComponentSlang.java`
- `src/main/java/com/gtocore/common/data/GTOMachines.java` and `machines/`

Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)

## Licenses

[GregTech Odyssey's license statement](https://github.com/GregTech-Odyssey/GregTech-Odyssey/blob/main/README.md#license) puts GTOCore's code under PolyForm Noncommercial and its texts under CC BY-NC-SA. These texts are written inside the code, so either could apply. This folder follows both:

- [PolyForm Noncommercial License 1.0.0](../../core/LICENSES/PolyForm-Noncommercial-1.0.0.txt)
- [Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International](../../core/LICENSES/CC-BY-NC-SA-4.0.txt) (<https://creativecommons.org/licenses/by-nc-sa/4.0/>)

The changed texts in this folder are shared under the same terms. Use them only for noncommercial purposes, keep the notice and attribution above, and say what you changed. GregTech Odyssey does not endorse GTOCEuM, and the texts come without warranties.

## Changes made by GTOCEuM

- The texts were moved out of GTOCore's Java code into language files with new keys.
- "EMI" became "JEI", the recipe viewer of this pack.
- Lines of machines that GTOCEuM lacks, or describes in its own words, were left out.
- Lines that do not hold for GTOCEuM's machines were rewritten or removed. `changes.json` lists each one.
