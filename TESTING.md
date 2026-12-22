# Integration verification — 22 December 2026

Candidate: 1.0.0+mc26.2-dev
SHA-256: 80d7e5ddb2e326be9276988eb9f1a424f7c00b8122d84a9e23f23bb608148045

Environment: isolated Minecraft 26.2 dedicated Fabric 0.20.1 server, Java 25, Fabric API 0.156.0+26.2, CombatPersistence 1.10.0+26.2. The server loaded 168 mod components before client testing; the Velocity-only FabricProxy-Lite adapter was quarantined for direct localhost testing (167 components). Online-mode authentication remained enabled. A genuine signed-in Fabric 26.2 client, with Architectury and Fabric API but without CombatConfig installed client-side, joined successfully.

| Test | Observed result |
| --- | --- |
| Clean offline build and logicTest | PASS — five logic-test groups |
| Server startup and console commands | PASS — config validation, restored defaults, reporting disabled |
| Manual combat tag and action bar | PASS — tagged=1; visible red countdown |
| Baseline flight | PASS — server FallFlying=1b |
| Cancel existing flight when tagged | PASS — FallFlying changed 1b to 0b immediately |
| Prevent new flight | PASS — FallFlying=0b after attempted glide; blocked attempts increased from 0 to 1 |
| Retain equipped elytra | PASS — server item predicate matched after restrictions |
| Bypass | PASS — active tag with bypass permitted flight; disabling bypass cancelled flight |
| Post-combat cooldown regression | PASS — tagged=0 after 3s timer expiry, bypass allowed FallFlying=1b, removing bypass during 30s cooldown resulted in FallFlying=0b |
| Disconnect/reconnect | PASS — active 60s tag remained active after authenticated reconnect |
| Pause offline | PASS — 15s tag retained 14,997ms in persisted paused state after 21s offline; reconnect after 49s still showed tagged=1 |
| Default offline expiry | PASS — 5s tag expired while disconnected; tagged=0 12s after kick and after subsequent reconnect |
| Master enable/disable switch | PASS — tagged flight allowed while disabled (FallFlying=1b); re-enabling cancelled flight (0b), elytra still equipped |
| Graceful server restart | PASS — unexpired persisted timer on disk; authenticated reconnect showed tagged=1 with entry events=0 on new JVM |
| Unattributed damage exclusion | PASS — generic command-inflicted damage reduced health 20 to 19, tagged=0 |
| Self-attributed damage exclusion | PASS — command-inflicted player_attack damage attributed to same player reduced health 20 to 18, tagged=0 |
| Mob-attributed damage exclusion | PASS — command-inflicted mob_attack damage attributed to a test zombie reduced health 20 to 18, tagged=0; zombie removed |
| Non-operator command permissions | PASS — authenticated non-operator attempted to set duration to 61; client rejected command; server duration remained 60 |
| Two distinct real players: PvP detection, refresh, shield, arrows, explosions, potions | NOT RUN — second authenticated client unavailable |
| Firework boost restriction in live client | PASS — tagged glide consumed a rocket with restriction off (5 to 4); with restriction on, the same flight attempt retained 4 rockets and incremented blocked attempts |
| Email delivery and production deployment | NOT RUN — mock transport only; no email sent by CombatConfig |

Manual tag tests exercise live restrictions, not positive PvP damage attribution. A second check run with --rerun-tasks passed all five logic-test groups; live flight cancellation and new flight denial were also repeated successfully. No normal Minecraft profile, world or inventory was used. During master-switch test cleanup, removing temporary resistance prematurely caused a test-player fall death; the player was respawned, health verified at 20, and the test-only elytra and four rockets replaced. Default settings were checked and restored (enabled=true, duration 60, cooldown 0, pauseOffline=false, cancelExisting=true, preventNew=true, restrictFireworks=false, reporting=false). The test client was disconnected safely. The candidate is not certified for deployment to Imperial SMP.
