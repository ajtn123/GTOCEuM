# Framework priorities

Use `.\dev.ps1 status --json` for current omission groups. One source entry may expose another dependency after its first error is fixed. Counts measure the current reports and cannot predict how many entries a fix will unlock.

1. **Research integration.** Single-recipe export and assembly line consumption are covered by `gto_research_export`. Extend the test to optical data banks before enabling templates on additional machine types. The remaining sample producers depend on storage, thermal, biology and optical machines.
2. **Electrochemistry.** The [giant workstation](core-port.md#programmable-inputs) supports independent modes per programmable input. Heat conditions block two fuel preparation recipes. Recipe viewers lack ion details. Other controllers need their own input grouping support before they can use hatch overrides.
3. **Space progression.** Verify [space infrastructure](core-port.md#space-progression) in the interactive client. Test physical power distribution and coolant ingredient supply. Scale the chained network beyond two arrays for more distant receivers. Add optional mana generation when its integration is available. Check storage backpressure during prolonged Starcore mining and exercise depletion across repeated drilling cycles.
4. **AE2 storage.** Check [existing integration](core-ae.md) before porting multiblock storage. Use [machine omissions](core-port-machines.md) to find consumers and test network disconnect and recovery.

GTOLib is private. Use observable GTOCore call sites and the pinned public APIs as references. Keep optional mod gaps separate from missing framework behavior. See [mod integration](mod-integration.md) before introducing dependencies.
