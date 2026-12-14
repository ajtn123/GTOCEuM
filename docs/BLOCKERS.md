# Framework priorities

Use `.\dev.ps1 status --json` for current omission groups. One source entry may expose another dependency after its first error is fixed. Counts measure the current reports and cannot predict how many entries a fix will unlock.

1. **Research integration.** Single-recipe export and assembly line consumption are covered by `gto_research_export`. Extend the test to optical data banks before enabling templates on additional machine types. The remaining sample producers depend on storage, thermal, biology, interstellar and optical machines.
2. **Electrochemistry.** The [bath, giant workstation and flow fuel cell](core-port.md#electrochemistry) cover paired inputs, shared inputs and energy storage. Independent workstation threads need per-input mode selection. Heat conditions still block two fuel preparation recipes. Recipe viewers lack ion details.
3. **Space progression.** Map `GTODimensions` to available destinations and establish the station module and space predicate contracts. Keep destination data in [Far Orbits](forks/stellaris.md) and GregTech behavior in core. Exercise both standalone core and the staged pack.
4. **AE2 storage.** Check [existing integration](core-ae.md) before porting multiblock storage. Use [machine omissions](core-port-machines.md) to find consumers and test network disconnect and recovery.

GTOLib is private. Use observable GTOCore call sites and the pinned public APIs as references. Keep optional mod gaps separate from missing framework behavior. See [mod integration](mod-integration.md) before introducing dependencies.
