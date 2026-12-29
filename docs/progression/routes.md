# Production route audit

Run `.\dev.ps1 verify-pack datapack_reload` to export and compare the GT recipes loaded immediately before and after a pack reload. On Linux, use `uv run scripts/dev.py` in place of `.\dev.ps1`. A full `verify-pack` also exports the [survival graph](survival.md#using-the-audits).

The two files are `routes-before.json` and `routes-after.json` in the staged `gameTestServer` directory under `local/pack-runs/`. Keep copies outside the run directory for historical comparisons. Each has the checkout revision, loaded mods and versions, registered material IDs and reload phase. A dirty checkout carries a `-dirty` suffix. Archive the working changes and confirm the staged JARs match them when comparing revisions.

## Verify standalone installations

`.\dev.ps1 verify-chemistry` runs GT8 alone, then GT8 with the built Chemistry JAR. The command uses the workspace copy of ModularUI and GT8's own GameTest server. `.\dev.ps1 build-runtime` prepares the dependencies. Use `--profile gt8` or `--profile chemistry` for one installation.

Each run checks the active base recipes, soda ash charge, calcite selector and large reactor copy, formic acid route, osmium tower and acid cut. The addon run checks the three standalone controllers, their 19 modes and the Retort. It compares the ethanol and methane oxidation values with the loaded generators. Running both profiles also checks that their complete combustion and gas turbine fuel tables agree.

Both installations export the same reload pair as the pack under `local/dev/standalone/gt8/` and `local/dev/standalone/chemistry/`. The common export includes the machine registry and generator tables. Core adds station requirements and catalog design details in the pack. Use `--survival` only with the staged pack.

## Compare two runs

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
- `--survival` uses the staged supply graph and current pack quests. It records the first reachable tier, sources of selected inputs, machine and gate witnesses, and direct quest item IDs under `survival`. A null tier means the graph found no route. Refresh the full export before using this option. Check tag tasks, item components, wear, structure capacity and throughput separately.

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
