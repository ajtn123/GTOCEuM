# Notices for code ported from GTOCore

GTOCEuM Core's own code is licensed under the MIT License (`../LICENSE`, `META-INF/LICENSE` in the jar). Files ported from GregTech Odyssey's GTOCore keep GTOCore's license. Each file states its license in its header, and ported files name the GTOCore source file and revision they come from and list what was changed.

## GTOCore

Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)

Licensed under the PolyForm Noncommercial License 1.0.0 (`LICENSES/PolyForm-Noncommercial-1.0.0.txt`, <https://polyformproject.org/licenses/noncommercial/1.0.0>).

- Source: <https://github.com/GregTech-Odyssey/GTOCore>, reference revision `a5edd56b`.
- Ported so far:
  - the elements, material flags, material icon sets, rarities, fluid storage keys, materials and tag prefixes;
  - the edits to GregTech's materials;
  - the plain items and blocks, the coil types and the block tier maps;
  - the fluids, effects and damage types;
  - the recipe types, recipe data keys and the slot limits GTOCore set on GregTech's recipe types;
  - GTOCore's own recipe loaders, and a fixed stand-in for the rules they read.

  They are in `dev.gtoceum.core.common.data`, `dev.gtoceum.core.common.block`, `dev.gtoceum.core.common.effect`, `dev.gtoceum.core.common.recipe`, `dev.gtoceum.core.data.recipe`, `dev.gtoceum.core.config`, `dev.gtoceum.core.api.data.material` and `dev.gtoceum.core.api.data.tag`.
- The language files `../localization/gtoceum_core/en_us.json` and `zh_cn.json`, packed into the jar as `assets/gtoceum_core/lang/`, hold texts from GTOCore's sources and generated language files, written by `scripts/core-port/gen_lang.py`. They are under the same license. JSON has no comments, so this notice states it for them.
- These files come from GTOCore's generated resources, written by `scripts/core-port/port_items.py`, `port_blocks.py` and `port_fluids.py`, and are under the same license:
  - the blockstates in `src/main/resources/assets/gtoceum_core/blockstates/`;
  - the models in `src/main/resources/assets/gtoceum_core/models/`;
  - the client item definitions in `src/main/resources/assets/gtoceum_core/items/`;
  - the item, block and fluid tags in `src/main/resources/data/*/tags/`;
  - the block loot tables in `src/main/resources/data/gtoceum_core/loot_table/`;
  - the damage types in `src/main/resources/data/gtoceum_core/damage_type/`.

GTOCore's textures are licensed under CC BY-NC-SA 4.0 and its quest texts are All Rights Reserved. GTOCEuM Core contains neither yet.
