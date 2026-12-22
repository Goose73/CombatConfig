# CombatConfig

Server-side Fabric mod for Minecraft 26.2. **Development candidate; single-client integration checks passed. Two-player PvP damage and deployment compatibility remain unverified.**

## Requirements and installation

- Minecraft 26.2, Java 25, Fabric Loader 0.20.1 or later and compatible Fabric API (developed with 0.156.0+26.2).
- Install the built CombatConfig JAR in the **server** mods directory, alongside Fabric API. Clients do not need CombatConfig.
- Start the server to generate configuration; back up existing server files before installing or upgrading.
- CombatConfig has independent timers. It does not remove, replace or edit equipped elytra or player inventories.
- CombatPersistence 1.10.0+26.2 was present in the isolated development server; modified builds and complete gameplay interoperability are not established.

## Behaviour and configuration

The default combat duration is 60 seconds. Actual, positive, attributed PvP damage tags both participants and refreshes the timer. Direct attacks, projectiles and attributed explosions are enabled; shield-blocked hits, potion damage and unclassified attributed damage are disabled by default. Self-damage and unattributed damage do not qualify.

Tagged players cannot start elytra flight, and existing flight is cancelled. Optional post-combat cooldown and firework restrictions are configurable. Timers are saved by UUID; offline time counts by default. Offline pausing is optional.

Configuration, state, backups and change history are stored under the server config directory. Invalid config changes are rejected. Keep backups outside your server for disaster recovery.

## Commands

Use `/combatconfig help`, `status` or `version`. Administrative commands require operator permission by default:

- `reload`, `get <setting>`, `set <setting> <value>` (tab completion for settings)
- `tag <player>`, `untag <player>`, `bypass <player>`
- `debug`, `history`, `backup`, `restore <backup>`
- `report`, `checkupdates`

Example: `/combatconfig set combat.durationSeconds 60`. Keep operator-only permissions enabled on untrusted servers.

## Optional reporting

Reporting and update checks are disabled by default. To enable reporting, configure your own trusted HTTPS API endpoint and recipient, and provide the service token through the server process environment variable `COMBATCONFIG_REPORT_TOKEN`. This is not a built-in mail relay. Explicitly enable reporting only after reviewing the provider and configuration. Update checks also require a trusted explicit HTTPS endpoint. Do not commit endpoints, tokens, private addresses or server data. Automated tests use mock transports; they do not send email.

## Building and testing

Provision a separate Minecraft 26.2 Fabric server with its runtime libraries and processed Fabric API modules. The build uses the named Minecraft 26.2 server classes directly.

```powershell
./gradlew.bat --offline --no-daemon clean build -PtestServerDir=C:\path\to\isolated-server
```

Use Java 25. The output is in `build/libs/`. The `logicTest` task runs the plain Java test harness and is included in `check`; the ordinary JUnit task is intentionally disabled.

Test coverage includes damage qualification, timer refresh and expiry, cooldown, bypass, offline persistence, configuration validation, backups and redaction, corrupt-state recovery and mock report delivery. Server startup and client gameplay are separate integration checks; passing the logic harness does not establish gameplay compatibility.

Development testing uses a localhost-only server and an independent client game directory. Never use production worlds or player inventories for destructive tests.
