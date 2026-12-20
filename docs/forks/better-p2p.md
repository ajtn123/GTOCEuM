# Better P2P source port

The Better P2P submodule targets Minecraft 26.1.2, NeoForge 26.1.2.130 and Kotlin for Forge 6.5.0. Revision `34ec1f5` supports stock AE2 26.1.14-beta and the GTO fork. Protocol 3 requires matching clients and servers. See the [sync record](../UPSTREAM.md).

## Verification

| Check | Result |
| --- | --- |
| Standalone GameTest | Verified three tunnels, adding a second input, renaming the network, recovering the surviving input, type changes, unlinking and card serialization on both AE2 builds. |
| Pack smoke tests | The packaged JAR passed the pack GameTest and client-side data initialization. |
| Earlier client check at `e5a5d76` | The card opened from the held item, selected the clicked tunnel, and linked two live AE2 tunnels over NeoForge networking. Search, resize, and the type picker worked, and resizing retained the selection. |
| [Dedicated multiplayer](../DEVELOPMENT.md) | Both clients selected, linked and renamed independent pairs of ME tunnels in the default staged pack. The test used the card’s normal packets and checked both the synchronized client frequencies and server-side pairing. |
| Optional tunnel add-ons | Separate verification pending. |

## Local integration

The [local manifest](../../scripts/local-mods.json) stages the same JAR on both sides. Run `./dev.ps1 verify-pack --build-local` to build and stage the pack, then `./dev.ps1 verify-logins` to check tunnel linking and renaming with two clients.
