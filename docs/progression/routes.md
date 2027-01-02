# Production route audit

Run `.\dev.ps1 verify-pack datapack_reload` to export and compare the GT recipes loaded immediately before and after a pack reload. On Linux, use `uv run scripts/dev.py` in place of `.\dev.ps1`. A full `verify-pack` also exports the [survival graph](survival.md#using-the-audits).

The two files are `routes-before.json` and `routes-after.json` in the staged `gameTestServer` directory under `local/pack-runs/`. Keep copies outside the run directory for historical comparisons. Each has the checkout revision, loaded mods and versions, registered material IDs and reload phase. A dirty checkout carries a `-dirty` suffix. Archive the working changes and confirm the staged JARs match them when comparing revisions.

## Verify standalone installations

`.\dev.ps1 verify-chemistry` runs GT8 alone, then GT8 with the built Chemistry JAR. The command uses the workspace copy of ModularUI and GT8's own GameTest server. `.\dev.ps1 build-runtime` prepares the dependencies. Use `--profile gt8` or `--profile chemistry` for one installation.

Each run checks the active base recipes, soda ash charge, calcite selector and large reactor copy, formic acid route, osmium tower and acid cut. The addon run checks the three standalone controllers, their 19 modes and the Retort. It also checks the Arc Furnace source for the peroxide bath, titanium and platinum foil handling, and the six catalyst assemblies required by the eight standalone membranes. It compares the ethanol and methane oxidation values with the loaded generators. Running both profiles also checks that their complete combustion and gas turbine fuel tables agree.

Use `uv run scripts/dev.py verify-chemistry --client` for the same installations in a
graphical session. The [model test](../../scripts/verify/standalone/dev/gtoceum/core/StandaloneModels.java)
compares the registered machines to their loaded block and item models. It also checks
the texture IDs and tint of each source and flowing fluid before and after a resource
reload. A fallback sprite, a missing model or a changed tint fails the check.
With Chemistry installed, the client enters a temporary world and checks that
the equipment tab and Creative search each list all 17 machines exactly once.
The [two-player pack check](../DEVELOPMENT.md#logins) expects 14. Core
provides alternatives for the Process Plant, Heated Reactor and Electrochemical Cell.

After the server reload the [standalone test](../../scripts/verify/standalone/dev/gtoceum/core/StandaloneRoutes.java)
forms the three controllers in the same space. The Heated Reactor cracks naphtha,
the Process Plant separates sulfur from 12,000 mB of sour naphtha, and the
Electrochemical Cell discharges 200 mB of iron-chromium electrolyte. The test
measures the actual EU transfer, including a stop with a full dynamo. It removes
a coil, replaces a blocked outlet and swaps the dynamo for a lower tier during
paid work. After the repairs the cell must return 190 mB of spent electrolyte
and exactly 200 ticks of energy for one membrane use.

The verifier also checks every generated material treatment for an active machine and output
protection. Chemistry assigns each one a `material/<machine>/<path>` reaction key and a forward
direction. GT8 alone keeps native ownership. Running both profiles compares every Alloy Blast
Smelter recipe, including the gas alternatives, to catch cooling hooks that skip later producers.
It also compares the inputs, ordered products, rolls and costs of shared grade treatments
and recycling recipes across the two server launches. A tie for the last recycling slot
is resolved by material ID before applying the machine's output limit. Reactor hardware
has different recycling yields, so the verifier checks the machine being recycled and
one mB of oxygen per arc furnace tick. It checks cooperite and ammonium chloride against
the components in each installation. Only GT8 alone offers direct monazite and bastnäsite splits.

Both installations export the same reload pair as the pack under `local/dev/standalone/gt8/` and `local/dev/standalone/chemistry/`. The common export includes the machine registry and generator tables. Core adds station requirements and catalog design details in the pack. Use `--survival` only with the staged pack.

### Identifying special reactions

A special reaction carries `special/<machine>/<path>`, the forward direction and a
`special` field for the process, such as `flow_charge`, `workpiece` or `deposition`.
Core also exports `design.method` as `SPECIAL`. A generated large reactor copy points
back to the ordinary parent. Compare both the recipe and the process before grouping
copies. A changed name alone cannot establish that a recipe still runs.

Use [SpecialChemistryTest](../../core/src/gameTest/java/dev/gtoceum/core/SpecialChemistryTest.java)
for machine lookup and the electrode checks for paired programs. Some electrodes transfer
ions without producing an item or fluid. Their ability to pair has to be tested in a cell.
When comparing historical parents, keep the original list fixed. Extra recipes from
installed mods, material loops and shared equipment have their own coverage.

The pack exports the large jobs allowed in steel as `steelReactorJobs`. A route
through the large controller needs a coil, a wall material, a center pipe, its
ports and power. A partial lining retains the steel limits. The Plant and Complex
remain independent hosts. Exports from before the steel option use only the
PTFE shell. The [factory plan](factory.md#lining-the-large-chemical-reactor)
counts the blocks and checks fluid capacity for the two working layouts.

The survival check first leaves all possible routes open at MV and rejects any
early source of tetrafluoroethylene, PTFE or the lining. It then disables every
large reactor job and requires the chloroform route, PTFE from oxygen, the
solidifier and both lining parts by HV.

The standalone Chemistry check compares each of the five electrolyte charging templates with the discharge power and the 190 mB return from 200 mB of stored fluid. The pack also exports rocket engine fuel values. In the snapshots, `convertedEnergy` is the energy of a charging or oxidation recipe and `outputEUPerTick` is the actual power produced. The separate `euPerTick` and `baseEU` fields measure inputs. Earlier exports can lack output power or Core conversion values. A missing measurement cannot establish zero output.

## Compare two runs

The export marks a recipe as `indexed` when GT8 accepted it into the machine lookup tree
and added it to the recipe category. Rejected recipes can still be present in Minecraft's
recipe manager. The report keeps them under `inactive` and excludes them before grouping
copies. A large reactor job whose small counterpart was rejected therefore counts as a
parent. The reload check also reports changes to the inactive rows. For older snapshots
without this flag, check the server's lookup warnings before counting active recipes.

```powershell
.\dev.ps1 audit-routes --check
.\dev.ps1 audit-routes --baseline local/dev/standalone/gt8/routes-after.json --current local/dev/standalone/chemistry/routes-after.json --machine gtceu:chemical_reactor --output local/standalone.json
.\dev.ps1 audit-routes --baseline local/old/routes-after.json --machine gtceu:chemical_reactor --machine gtceu:large_chemical_reactor --output local/reactors.json
.\dev.ps1 audit-routes --baseline local/old --review local/decisions.json --survival --output local/review.json
```

By default `--baseline` and `--current` read the staged pair. Either option also accepts a folder of historical `verify-pack gto_recipes` exports. Keep `supply-graph.json`, `supply-survival.json` and `supply-costs.json` together from one run. If known, store its `revision`, `mods`, `materials` and `phase` in an adjacent `routes-context.json` object. Those older files lack detailed condition parameters, catalog methods, losses and paired reload data. Newly visible metadata can appear as a change.

- The default population covers GT machine jobs with item or fluid outputs, including material handlers. It excludes optional disassembly. Use repeated `--machine` flags for a set of parent recipe types, including both old and new machines for migrations. This scope may include jobs outside Chemistry.
- A matching large reactor copy or native distillery cut sits under its parent in `copies`. The report preserves the entire child batch. An ambiguous or mismatched copy stays separate. Distillery loss declarations use one full tower charge. Compare the inlet volumes before applying them to a smaller still batch.
- Each inventory keeps ingredient choices, quantities, rolls, reusable inputs with zero consumption chance, ordered slots, gates and nominal costs. `baseEU` equals voltage times amperage times ticks and excludes startup EU. `design` records catalog authorship and declared losses where available. The registry supplies the actual recipe.
- `--check` fails for added, missing or changed routes and for changes in the context apart from the phase. Use it for reloads. For a migration, inspect the changed fields and both inventories in the output instead.
- `--survival` uses the staged supply graph and current pack quests. It records the first reachable tier, sources of selected inputs, machine and gate witnesses, and direct quest item IDs under `survival`. Pages of the [catalogs](../pack/quests.md#catalogs) do not count. Refresh the full export before using this option. Check tag tasks, item components, wear, structure capacity and throughput separately.

### Reading a missing tier

A null `tier` means the graph found no supply up to MAX. The audit then removes
the voltage ceiling and repeats the search with the same material sources, hosts
and research. For these rows, check `limit` in `survival` or `baselineSurvival`.

- If `aboveMax` is true, `sources` shows what enabled the job. A low-voltage
  cooling step can depend on a hot ingot that only becomes available above MAX.
- Otherwise, `unmet` lists the groups still missing from a direct operation.
  Supplying any one alternative can satisfy that group. An empty group means
  there is no compatible choice, for instance when no machine can run the recipe.
  An electrode that only runs as part of a pair has no individual list.

The extra search leaves the tier comparison in `accessChanges` unchanged.
For example, the [last catalysts](survival.md#power-for-the-last-catalysts)
need high current as well as the MAX recipe tier. Follow `power/opv/16a` to
the two matching OpV inputs. The regular energy sockets on the large autoclave
and bath cannot take laser hatches, regardless of the current rating.

## Identify the historical chemistry routes

If the old checkout still has its route and survival exports, compare access on both sides.
Pass the old checkout root to `--baseline-pack`. The tool finds its staged folder from the
old pack index and reads its own quest chapters, research scans and supplies. It uses
`routes-before.json` there unless you give `--baseline`. It also enables `--survival` for
the current installation. Each set of exports must match the corresponding recipe charges.

```bash
uv run scripts/dev.py audit-routes --chemistry --baseline-pack ../old-pack --review local/decisions.json --output local/access.json
```

`baselineSurvival` and `survival` include the individual machine copies.
`accessChanges` lists earlier or later access, newly reachable routes and lost access
for the reviewed parent pairs. A split has one comparison per successor. Retirements
and unresolved matches have no successor and remain in the migration review.

Compare the same installation and optional mods on each side. Use the first load of `ae752d34` as the historical baseline. Its GT8 build could carry material data from one load to the next, changing recycling costs and yields. Check reload stability separately with the unfiltered `--check`.

```powershell
.\dev.ps1 audit-routes --chemistry --baseline local/old/routes-before.json --current local/new/routes-before.json --output local/chemistry.json
.\dev.ps1 audit-routes --chemistry --baseline local/old/routes-before.json --review local/decisions.json --survival --output local/chemistry-review.json
```

`--chemistry` needs the loaded mods and pack Git revision in each snapshot. It reads the pinned GT8, Chemistry and Core source files from local Git history without changing the checkout. Dirty builds use the working tree, except for the test harness on the memo revision. Run the comparison before changing those sources and keep the report. A `--machine` filter applies before scoping.

The memo's 570 base names and 942 industrial names share 30 machine/path pairs. Only active parents count. Each side's `scope.groups` records the included IDs by source.

| Group | Evidence |
| --- | --- |
| `gt8`, `base` | GT8's fallback or the addon's replacement pass, selected by installed mods. Includes named recipes, loop prefixes and tagged compact routes. |
| `industrial` | Chemistry's industrial book, catalog tags and resin engraving jobs. |
| `override`, `core` | Core IDs matching the base pass, and remaining names in the pack's process loaders, including historical cooling. Industrial book matches take precedence. |
| `process` | Other jobs on dedicated chemical process types, including generated fuel treatments. |
| `material` | GT8 decomposition, autoclaving, hot ingot cooling and selected ore treatments identified by their generated IDs. |
| `manual` | Additional active parents included by a reviewer. |

The shared Arc Furnace and Assembler also serve unrelated industries. The audit recognizes
the two arc jobs for anthracene and titanium dioxide nanotubes, the catalyst base and
generated catalyst assemblies that actually take this base. Core's assembler paths use the
same Chemistry item as the standalone machines. The remaining arc recycling jobs stay outside
this scope.

Review `scope.overlaps` when the same path survives in multiple namespaces. The audit keeps both live jobs. `scope.pending` lists unattributed IDs on mixed machines. `scope.excluded` lists paired electrode templates, standalone equipment crafts, extractor recycling with a matching item ID and explicit exclusions. The `outside` counts cover unrelated machines and other work on Assemblers, Macerators, Wiremills and Fluid Solidifiers. Generator tables stay in the snapshot context. Inspect the unfiltered report for other jobs and aliases.

Coverage is provisional while scope decisions remain open. To include a missing family or exclude a non-production job, add `scope` to the review JSON. Each decision requires an active parent on that side and a reason. The two sides are independent. Dispositions and additions are checked against the resulting inventories.

```json
{
  "scope": {
    "baseline": {
      "gtceu:chemical_reactor/example": {"include": true, "note": "Verified the old board treatment."}
    },
    "current": {
      "mixer/example": {"include": false, "note": "This crafts a machine fitting."}
    }
  }
}
```

## Review a migration

The review file is a JSON object. Key `rows` by the old path as shown in the report. Core paths omit the namespace. Include all replacement paths in `to`, or omit it for an unchanged ID. A review can cover part of the inventory.

```json
{
  "rows": {
    "chemical_reactor/example": {
      "disposition": "merged",
      "to": ["gtceu:chemical_reactor/example"],
      "method": "RULE"
    },
    "mixer/shortcut": {
      "disposition": "retired",
      "note": "Checked the first source for the replacement line and its quest."
    }
  },
  "additions": ["gregtech_chemistry:retort/example"]
}
```

Each old parent counts once. `converted`, `redesigned` and `merged` count toward replacement coverage. `retained` and `retired` also close a review row. Give a reason for each retirement and check that critical inputs remain obtainable. The optional `method` field records authorship independently. Omitted decisions stay `unresolved`, including identical recipes. Both fractions use all old parents in scope.

Candidate matches use the existing ID or the same machine, consumed feed grades and product identities. Check quantities, catalysts, recovery, gates and costs before deciding. Mark confirmed additions separately. The report lists current routes without a decision under `unassigned`. A new ID alone may just be a rename.
