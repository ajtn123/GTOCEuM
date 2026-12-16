# GregTech parity dumps

These tools check the GTO gameplay port on `mods/gregtech-modern` (`26.1.2-gto`) against the GTO edition. Three builds write the same dump: registries, machines, covers, recipe types, recipes in one shared schema, materials, and config. `compare.py` then classifies every difference between the GTO edition and the port against upstream 1.7.0, where the GTO edition branched. [Port plan](../../docs/forks/gregtech-modern-gto.md)

| Build | Dumper | Run |
| --- | --- | --- |
| Port, `26.1.2-gto` | `utils/dev/ParityDump.java` in the fork | `gradlew.bat runParityDump` in `mods/gregtech-modern`. Writes `build/parity`. |
| GTO edition | `reference/gto/ParityDump.java` | See the reference setup below. |
| Upstream 1.7.0 | `reference/gtm-1.7.0/ParityDump.java` | See the reference setup below. |

## Reference setup

The references are Minecraft 1.20.1 Forge builds. They need a JDK 17 and a JDK 21, for example Microsoft's OpenJDK zips unpacked in `local/tools`. Pass both to Gradle with `-Porg.gradle.java.installations.paths=<jdk21>,<jdk17>`. Upstream 1.7.0's Gradle also has to run on the JDK 21 (`JAVA_HOME`).

1. Add a worktree of `local/original/GregTech-Modern` under `local/`: `gto-reference` at the GTO edition's commit, or `gtm-1.7-reference` at `5c18ed93`.
2. Copy the matching `ParityDump.java` to `src/main/java/com/gregtechceu/gtceu/utils/dev/` and apply `build.patch`. The patch adds the `parityDump` run. For the GTO edition it also drops Just Enough Characters, a client mod that stops the server from loading.
3. Run `gradlew runParityDump` with the JDK paths, then copy `build/parity` to `local/parity/<name>`.

The dumps start a game test server, so no `eula.txt` is needed, and stop it as soon as they are written.

## Report

```
python -I scripts/parity/compare.py local/parity/gtm-1.7.0 local/parity/gto-<version> mods/gregtech-modern/build/parity local/parity/report.md
```

The comparison maps `forge:` tags to `c:`, molten and renamed fluids and items to their 26.1 IDs, and treats a tag ingredient as matching an item ingredient when the port's tag holds the item. Entry lists compare as multisets.

| Class | Meaning |
| --- | --- |
| gto | The GTO edition changed it and the port still has 1.7.0's. Port it. |
| upstream | Upstream changed it after 1.7.0 and the GTO edition did not. Decide per change. |
| both | Both changed it, differently. |
| new | Neither 1.7.0 nor a match there. |
