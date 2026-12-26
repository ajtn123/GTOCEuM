# Better P2P

`mods/better-p2p` lists P2P tunnels and links, names and converts them with the Advanced Memory Card. The port runs on NeoForge and Kotlin for Forge, with released AE2 as well as [our fork](applied-energistics-2.md). A network of tunnels can have several inputs.

Client and server need the same build, because the network protocol is version 3. The port keeps its own card modes and permission checks. Upstream's newer window with folding, bulk selection and merging is not in it.

`.\gradlew.bat runGameTestServer` in the fork tests with released AE2. For ours, add `"-PgtoAe2Jar=../applied-energistics-2/build/libs/appliedenergistics2-26.1.16-beta-gto.jar"`. It covers three tunnels, a second input, names, type changes and unlinking. `.\dev.ps1 verify-logins` links and names tunnels with two players. Tunnels of other add-ons are not tested.
