# Port status

Run `.\dev.ps1 status` for counts and `.\dev.ps1 port-diff HEAD` for local changes. The counts come from generated inventories and test definitions. Only a server run measures loaded recipe IDs.

## Current checkpoint

The normal research preset includes component and energy progression, Bioware Supercomputing and data center overclocking. Generated nodes use stable save IDs. Data centers apply bonuses for slot capacity and distinct recipes stored in GregTech data hatches. Template export remains open. Assembly rewards, energy sampling and catalyst sampling have gameplay implementations. Five more sampling paths need host machines or modules. See [research details](core-port.md) for thresholds, scan targets and commands.

At the research checkpoint `77a55e7`, all 53 GameTests passed in core and the staged pack. Core loaded 4,396 recipe IDs. The pack retained 4,407 across reload. Existing lookup conflicts are reported separately by `diagnose`.

## Next work

Prioritize shared framework gaps in [blockers](BLOCKERS.md). Extend the converters when one change unlocks a group of machines or recipes. Defer isolated exceptions. Update this page when the recommended starting point changes.

Use the [architecture map](ARCHITECTURE.md) to locate code, the [porting lookup](PORTING.md) for API examples and [development commands](DEVELOPMENT.md) for verification.
