# Port status

Run `.\dev.ps1 status` for counts and `.\dev.ps1 port-diff HEAD` for local changes. The counts come from generated inventories and test definitions. Only a server run measures loaded recipe IDs.

## Current checkpoint

The [electroplating bath](core-port.md#electrochemistry) runs paired half reactions. Use `.\dev.ps1 verify-core gto_electrochemistry` to check both membrane hatches and the powered cycle.

The normal research preset includes component and energy progression, Bioware Supercomputing and data center overclocking. Data centers apply bonuses for slot capacity and distinct stored recipes. Teams can [record assembly line templates](core-port.md#recording-assembly-line-templates) in an IV Recipe Exporter or a formed data center. Five sampling paths still need host machines or modules.

At the electroplating bath checkpoint, all 55 GameTests passed in core and the staged pack. Core emitted 4,461 recipe IDs. The pack retained 4,472 across reload. Existing lookup conflicts are reported separately by `diagnose`.

## Next work

Prioritize shared framework gaps in [blockers](BLOCKERS.md). Extend the converters when one change unlocks a group of machines or recipes. Defer isolated exceptions. Update this page when the recommended starting point changes.

Use the [architecture map](ARCHITECTURE.md) to locate code, the [porting lookup](PORTING.md) for API examples and [development commands](DEVELOPMENT.md) for verification.
