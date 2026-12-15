# Framework priorities

Use `.\dev.ps1 status --json` for current omission groups. One source entry may expose another dependency after its first error is fixed. Counts measure the current reports and cannot predict how many entries a fix will unlock.

1. **Research integration.** The optical bank test covers powered distribution and revocation for both assembly recipe types. Build the data storage testing plant around the existing AE2 cell testing recipes and storage sampling holder. Thermal, biology and optics also need host machines or modules. Verify a complete MAX production cycle on the suprachronal controller.
2. **Electrochemistry.** The [giant workstation](core-port.md#programmable-inputs) supports independent modes per programmable input. Heat conditions block two fuel preparation recipes. Recipe viewers lack ion details. Other controllers need their own input grouping support before they can use hatch overrides.
3. **Space progression.** Verify [space infrastructure](core-port.md#space-progression) in the interactive client. Test physical power distribution and coolant ingredient supply. Test receiver loads above six arrays, starting with Saturn. Exercise long-term sphere maintenance and storage recovery across chunk unloads.
4. **AE2 storage.** Check [existing integration](core-ae.md) before porting multiblock storage. Use [machine omissions](core-port-machines.md) to find consumers and test network disconnect and recovery.

GTOLib is private. Use observable GTOCore call sites and the pinned public APIs as references. Keep optional mod gaps separate from missing framework behavior. See [mod integration](mod-integration.md) before introducing dependencies. Schedule magic integration last.
