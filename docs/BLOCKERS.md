# Framework priorities

Use `.\dev.ps1 status --json` for current omission groups. One source entry may expose another dependency after its first error is fixed. Counts measure the current reports and cannot predict how many entries a fix will unlock.

1. **Research integration.** The optical bank test covers powered distribution and revocation for both assembly recipe types. Storage and thermal sampling use dedicated plants. Biology needs a full orbital run with changing radiation. The optical platform test covers a powered beam and obstruction. Test a full optical cycle under vacuum. Verify a complete MAX production cycle on the suprachronal controller.
2. **Electrochemistry.** The [giant workstation](core-port.md#programmable-inputs) supports independent modes per programmable input. Heat conditions gate fuel preparation and recipe viewers display half-reaction ions. The Mega Wiremill test covers grouped input selection and job recovery on the shared scheduler.
3. **Space progression.** Verify [space infrastructure](core-port.md#space-progression) in the interactive client. Test physical power distribution and coolant ingredient supply. Test receiver loads above six arrays, starting with Saturn. Exercise long-term sphere maintenance and storage recovery across chunk unloads.
4. **AE2 storage.** Check [vault integration](core-ae.md) on large storage networks and verify upgrades across saves.

GTOLib is private. Use observable GTOCore call sites and the pinned public APIs as references. Keep optional mod gaps separate from missing framework behavior. See [mod integration](mod-integration.md) before introducing dependencies. Schedule magic integration last.
