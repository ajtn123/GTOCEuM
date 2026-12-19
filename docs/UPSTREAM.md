# Upstream references

## Newest GTOCore commit · 2026-12-19

[`7c444ff6`](https://github.com/GregTech-Odyssey/GTOCore-Main/commit/7c444ff6) is the tip of GTOCore-Main. It changes five files:

| Change | Result here |
| --- | --- |
| Jade shows the total EU/t or mana of every job a cross-recipe machine runs | Ported. `RecipeLogic.getDisplayEUt()` in the GregTech fork supplies the rate. Core sums the running jobs and adds a mana line. The overclock count is left out because this Jade provider has no such line. |
| GregTech GTO 26.12.6 → 26.12.7 | Nothing to port. One-tick recipes and perfect overclocks are already right in GregTech Modern 8. The Research Station and Object Holder, which GTO removed, stay. |
| Jumbo Furnace mixin | Not applicable. The mod is not in the pack. |
| GTOLib version, changelog | Not applicable. GTOLib is private. |

The seven commits between `a5e871ef` and this one are reviewed and ported where they apply:

| Commit | Subject | Result here |
| --- | --- | --- |
| `513c42d9` | AE pattern provider fixes, LV to UV World Accelerators | Nothing to port. The AE2 fork already remembers the side it pushes leftovers to and skips machines in its own network. GregTech Modern 8 has its own World Accelerators with recipes. |
| `d979d684` | Cluster Mill texture fix | Not applicable. Core uses its own art. |
| `dff7304a` | Large AE crafts continue in smaller batches on low energy | Nothing to port. The AE2 fork's crafting processor checks the energy of each craft. |
| `c7aa771f` | Primordial Reconstructor limits, Royal Gem bonus | Ported: [enchantments up to level 16, ten per item, eight sockets](magic-progression.md#resonance), and the gem's [ore byproducts](upstream-integrations.md). GTOCore's changelog says five enchantments and seven sockets for the normal preset. Its code says ten and eight, and the port follows the code. |
| `300c4334` | Shale and tight oil in the Petrochemical Plant | Ported with the recipe converter. |
| `3b166a0c` | Hatch groups refresh after dyeing | Nothing to port for ME pattern buffers, which are always groups of their own here. The GregTech fork now keeps a dual hatch's color when it changes direction, and a spray can that paints several blocks stays on one kind of machine. |
| `fecb86d6` | Reactors, recipes, hatches and AE | Ported: the [thermal reactors](machine-coverage.md#thermal-reactors), the recipe changes, the steam vacuum pump's lasting vacuum and where a sealed tube drops. GTOCore removed the Analysis and Research Center and its two holders, which did nothing there. They analyze samples here, so they stay. |

The rest of `fecb86d6` does not apply: machine wireless charging, stocking bus latency, the fusion reactor's start-up heat, programmable hatch grouping and full mufflers already behave as intended in GregTech Modern 8, and the Space Bio Research Module, Space Drone Dock, ME Void Box, Experience Obelisk and Time Twister are not in the pack.

## Reference refresh · 2026-12-19

Run `./dev.ps1 refs` to check the references offline. The refs fetched for this pass are under `refs/archive/20261219/` in the local clones.

| Source | Current reference | Result here |
| --- | --- | --- |
| GregTech Modern GTO `gto` | [`c01965cf86`](https://github.com/GregTech-Odyssey/GregTech-Modern/compare/024293f73...c01965cf86) | Nothing to port. See the table above. |
| Applied Energistics 2 GTO `gto` | [`9ebc21a1e8`](https://github.com/GregTech-Odyssey/Applied-Energistics-2-gto/compare/9e82ac258...9ebc21a1e8) | Nothing to port. |
| Ars Nouveau GTO `1.20` | [`69b14766d`](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/compare/afc394de5...69b14766d) | Nothing to port. |
| Botania GTO | [`ef377ebd57`](https://github.com/GregTech-Odyssey/Botania-gto/compare/7f6b7a7e69...ef377ebd57) | Recorded. The pack has no Botania fork. |
| GregTech Odyssey pack | [`345f4107`](https://github.com/GregTech-Odyssey/GregTech-Odyssey/compare/3105973d...345f4107) | Translations only. |
| GregTech Modern `1.21` | [`2d0802757`](https://github.com/GregTechCEu/GregTech-Modern/compare/0eb58d28e...2d0802757) | Reviewed since `0eb58d28e`. [What the fork took](forks/gregtech-modern-gto.md#fixes-from-gregtech-modern-121) |
| Stellaris stable | [`f73af689`](https://github.com/st0x0ef/stellaris-2.0/compare/5e24ac5d...f73af689) | Recorded: wall cells contain oxygen. The pack pins the 2.0.11 release, which has no successor yet. |

AE2 `26.1`, ModularUI, Better P2P, Ars Nouveau `main` and `1.21.x`, Ars Meteorites and Stellaris `dev` have not moved. GTO's unmerged feature branches are not ported.

### Pack mods

All 121 pins were checked on Modrinth and CurseForge, and 24 moved to their newest build for 26.1.2. Three needed attention:

- **Sodium** stays at 0.9.2. Version 0.9.4 refuses Iris older than 1.11.5, and the newest Iris for 26.1.2 is 1.11.4.
- **Curios 15.0.1** fills its slots after a datapack reload. Core did that for 15.0.0, and the two together emptied every slot, so core's workaround is gone.
- **Just Enough Characters 5.1.0** patches the guidebook search of current Ars Nouveau. The Ars fork now has that search, which also finds Chinese titles.

The AE2 pin moved to 26.1.15, the version the fork is built from. The pack uses the fork.

## Reference refresh · 2026-12-16

The local archive covers all 24 public GregTech-Odyssey repositories and `wanggugu197/Ars-Meteorites`. The snapshot under `local/original/upstream-20261216T093107Z.json` records 130 branches and 1,442 tags. Git retains the corresponding objects under `refs/archive/20261216T093107Z/` in each clone. The archive is local and excluded from Git. See [checkout pins and required versions](core-port.md#references) and run `./dev.ps1 refs` to check the active references offline.

| Source | Current reference | Change since the previous snapshot or sync |
| --- | --- | --- |
| GTOCore-Main `0.6.0` | [`a5e871ef`](https://github.com/GregTech-Odyssey/GTOCore-Main/compare/66e57625...a5e871ef) | Processing plants apply the power amplifier before calculating parallelism. ME storage now uses an explicit unlimited-capacity check when displaying bytes. The transfer tooltip and EMI search formatting changed. |
| GregTech Odyssey pack `0.6.0` | [`3105973d`](https://github.com/GregTech-Odyssey/GregTech-Odyssey/compare/e54e069...3105973d) | Japanese and Russian translations and pack indexes changed. The bundled GTOCore JAR remains 26.10.5. |
| Applied Energistics 2 GTO `gto` | [`9e82ac258`](https://github.com/GregTech-Odyssey/Applied-Energistics-2-gto/compare/477e6ca8e...9e82ac258) | Portable cell inventory clicks now perform insertion on the server. Review this when implementing [portable cells](portable-cells.md). The version remains 15.2612.7. |
| GregTech Modern GTO `gto` | [`024293f73`](https://github.com/GregTech-Odyssey/GregTech-Modern/tree/024293f73) | Unchanged. Only [the steam pressure branch](https://github.com/GregTech-Odyssey/GregTech-Modern/tree/21040850e) moved in this repository. |
| GregTech Modern `1.21` | [`69ff62085`](https://github.com/GregTechCEu/GregTech-Modern/compare/0eb58d28e...69ff62085) | Ten additional commits cover registration, HPCA screens, predicates, spoilage, depleted vein markers and other fixes. Review applicability to the 26.1.2 fork separately. |

The upstream AE2 `26.1`, ModularUI `1.21.1`, Better P2P `1.21`, Ars Meteorites `1.21.1` and both Stellaris branches still match the revisions below. Ars Nouveau [main](https://github.com/baileyholl/Ars-Nouveau/tree/079d8996f) and [1.21.x](https://github.com/baileyholl/Ars-Nouveau/tree/8f0faf35e) are available for comparison. The [licensed base](forks/ars-nouveau.md#asset-terms) stays at 5.4.1.

This refresh updated reference checkouts and tracking branches only. The following sync record describes the earlier changes actually incorporated in the port.

## Gameplay sync · 2026-12-15

The projects target Minecraft 26.1.2 and NeoForge. The table records the source tips reviewed in this pass. The forks contain adapted changes, so a reviewed revision does not imply merge ancestry or full feature parity.

| Project | Mod source | GTO source | Local result |
| --- | --- | --- | --- |
| Core | [GTOCore-Main 0.6.0](https://github.com/GregTech-Odyssey/GTOCore-Main/tree/66e57625) | Same | Already at `66e57625`. The older [GTOCore main](https://github.com/GregTech-Odyssey/GTOCore/tree/3121e232) is historical. |
| GregTech | [1.21](https://github.com/GregTechCEu/GregTech-Modern/tree/0eb58d28e) | [gto](https://github.com/GregTech-Odyssey/GregTech-Modern/tree/024293f73) | `a458175f1` clears all three ore caches on level unload, fixes dimension marker lookup and fallback names, updates JourneyMap, spooler assets, crushed ore tags, tool tags, cleanroom doors and circuit ordering. The port already had the long gem rod and Jade tank fixes. |
| ModularUI | [1.21.1](https://github.com/brachy84/ModularUI-Modern/tree/5b2a6c8) | No separate fork | `fe161cc` updates text cursors, list separators, server theme access, closed panel exclusions and schema picking. GregTech now uses the text mutators and supplies schema membership. |
| Applied Energistics 2 | [26.1](https://github.com/AppliedEnergistics/Applied-Energistics-2/tree/7760419d) | [gto](https://github.com/GregTech-Odyssey/Applied-Energistics-2-gto/tree/477e6ca8e) | `118c512a4` propagates infinite storage status, guards IO port transfers and tracks multiple P2P inputs. The singular input API remains available. |
| Better P2P | [1.21](https://github.com/LasmGratel/BetterP2P/tree/c19a420) | No separate fork | `34ec1f5` supports additional inputs, role changes, frequency-wide names and type changes, and recovery after unlink. The existing lazy search box already addresses early font access. |
| Ars Nouveau | [5.4.1](https://github.com/baileyholl/Ars-Nouveau/tree/9f77918) | [1.20](https://github.com/GregTech-Odyssey/Ars-Nouveau-gto/tree/afc394de5) | `5aaa921eb` keeps the Ars identity, creates the player and connection together on dimension changes and releases them on unload and shutdown. |
| Ars Meteorites | [1.21.1](https://github.com/wanggugu197/Ars-Meteorites/tree/9e8daee4) | No separate fork | `435acc79` already uses this source. Upstream master targets Minecraft 1.20.1. |
| Far Orbits | [Stellaris stable](https://github.com/st0x0ef/stellaris-2.0/tree/5e24ac5d) and [development](https://github.com/st0x0ef/stellaris-2.0/tree/99a574b4) | Pack-specific addon | `9c1bf53` targets both profiles. Neither reference moved. |

### Differences to preserve

- GTOCore-Main pins GregTech 26.12.5. This pass also includes the ore cache fix from 26.12.6. The GTO coil-label removal targets EMI's duplicate parameter rows. The local recipe viewer does not register those rows. The provider search change updates private GTOLib to `81f4034a`, whose implementation was unavailable.
- GregTech 1.21 moved dynamic data injection into new handlers. The 26.1.2 port retains its registry and reload hooks. Its generated tags and circuit ordering incorporate the compatible behavior changes. ModularUI keeps its render-state pipeline and compatibility callbacks.
- The pack uses separate ME Requester, wireless terminal and import/export card mods. GTO AE2 bundles these features. Importing them wholesale would introduce competing implementations. The fork retains its NeoForge player factory, resource handler tunnels and native screens. The GTO terminal artwork and complete 1.20 container audit have not been replayed.
- Ars Nouveau stays on the [licensed base](forks/ars-nouveau.md#asset-terms). Later upstream code and art have different terms. Ars and AE2 keep their own game profiles instead of sharing one cross-mod identity.
- Better P2P retains the port's card modes and permission checks. The newer upstream collapsible screen, bulk selection and network merge controls remain outside this sync. Protocol 3 requires the same Better P2P build on both sides. The optional JAR remains separate from default staging.

### Verification

All 250 GregTech GameTests, 7 ModularUI tests, 32 focused AE2 tests and 17 tooling tests passed. Core and both pack profiles passed 91 GameTests each. The stable and development reloads retained 6,749 and 6,751 recipe IDs respectively, with three known diagnostics per profile. GregTech's coverage agent still warns about the size of Minecraft's Blocks initializer. This run did not exercise the client screens.

Run `runGameTestServer` in Better P2P for stock AE2. To use the built GTO fork, add `"-PgtoAe2Jar=../applied-energistics-2/build/libs/appliedenergistics2-26.1.15-beta-gto.jar"`. Both runs exercise the three-tunnel test. The earlier client check predates the protocol change.

Use [development commands](DEVELOPMENT.md) for the standalone and two staged pack reload checks. Publish ModularUI locally before rebuilding GregTech. Verify the fork hashes in the superproject before distributing a build.
