# GTOCEuM Lib

The home for features ported from GregTech Odyssey's libraries: GTOUtils, GTORenders and DataSyncLib. It builds one mod jar, which the pack stages with the other local mods. It is empty for now. When a GTOCEuM project needs one of their features, port it here instead of into that project.

## Licensing

Each file states its own license. Ported code keeps the license of the library it comes from. GTOCEuM stays free and open source, which the noncommercial license requires.

| Source | License | SPDX identifier |
| --- | --- | --- |
| GTOUtils | PolyForm Noncommercial 1.0.0 | `PolyForm-Noncommercial-1.0.0` |
| GTORenders | PolyForm Noncommercial 1.0.0 | `PolyForm-Noncommercial-1.0.0` |
| DataSyncLib | LGPL 3.0 | `LGPL-3.0` |

Start every file with a header that names its source and license, for example:

```java
// Ported from GTORenders (https://github.com/GregTech-Odyssey/GTORenders) at 6d138112.
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
```

Also:
- Keep a file to one source, because code from PolyForm and LGPL sources cannot share a file.
- Do not copy PolyForm code into the LGPL projects, such as the GregTech Modern fork. They may depend on this mod. GTOCEuM Core holds GTOCore ports under the same per-file rule ([GTOCore port](../docs/core-port.md)).
- Record each port in `NOTICE.md`.
- The jar carries `LICENSES/` and `NOTICE.md`. Keep them when the mod is distributed.

FastCollection and RecipeSearch have no license and cannot be ported.

## Building

With JDK 25, run `lib/gradlew.bat -p lib build` from the workspace root, or `./gradlew build` from this directory. The jar goes to `build/libs/`. `scripts/stage-pack.ps1 -BuildLocalMods` builds and stages it.
