# Better P2P source port

The Better P2P submodule targets Minecraft 26.1.2 and NeoForge 26.1.2.130 with the pack's AE2 26.1.14-beta and Kotlin for Forge 6.5.0. GTOCEuM pins the fork's `26.1.2` branch at `e5a5d76`. [Fork commit](https://github.com/ajtn123/BetterP2P/commit/e5a5d7620510ff49f1f8d48fca4e0d9cc3bd2897)

## Verification

| Check | Result |
| --- | --- |
| Standalone GameTest | Verified live AE2 tunnel discovery, linking, renaming, linked-group type changes, and unlinking. Also checked Advanced Memory Card crafting and serialization. |
| Pack smoke tests | The packaged JAR passed the pack GameTest and client-side data initialization. |
| Fresh single-player world with the full pack | The card opened from the held item, selected the clicked tunnel, and linked two live AE2 tunnels over NeoForge networking. Search, resize, and the type picker worked, and resizing retained the selection. |
| Dedicated multiplayer and optional tunnel add-ons | Separate verification pending. |

## Local integration

Initialize the submodule with `git submodule update --init mods/betterp2p`. With JDK 25, run `./gradlew build` from the submodule, or `gradlew.bat build` on Windows. After staging the pack, copy `mods/betterp2p/build/libs/betterp2p-1.5.3+mc26.1.2.jar` into the `mods/` directories of the development profiles you want to run. [Pack setup](../../README.md#pack-smoke-test) · [Mod integration status](../mod-integration.md)
