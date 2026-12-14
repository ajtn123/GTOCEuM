# Framework priorities

Use `.\dev.ps1 status --json` for current omission groups. One source entry may expose another dependency after its first error is fixed. Counts measure the current reports and cannot predict how many entries a fix will unlock.

1. **Research integration.** Single-recipe export and assembly line consumption are covered by `gto_research_export`. Extend the test to optical data banks before enabling templates on additional machine types. The remaining sample producers depend on storage, thermal, biology, interstellar and optical machines.
2. **Electrochemistry.** The [electroplating bath](core-port.md#electrochemistry) runs balanced pairs on separate sides. The giant workstation also needs a shared input pool and ordinary electrolyzer recipes. Flow fuel cells need fuel-specific balancing, storage and discharge. Add parallel wear accounting before enabling multiple batches at once.
3. **Space progression.** Map `GTODimensions` to available destinations and establish the station module and space predicate contracts. Keep destination data in [Far Orbits](forks/stellaris.md) and GregTech behavior in core. Exercise both standalone core and the staged pack.
4. **AE2 storage.** Check [existing integration](core-ae.md) before porting multiblock storage. Use [machine omissions](core-port-machines.md) to find consumers and test network disconnect and recovery.

GTOLib is private. Use observable GTOCore call sites and the pinned public APIs as references. Keep optional mod gaps separate from missing framework behavior. See [mod integration](mod-integration.md) before introducing dependencies.
