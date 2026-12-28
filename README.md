# CombatConfig

A server-side Fabric mod I made for Minecraft 26.2. When players actually hit each other in PvP, it tags them as in combat for a while and stops them from flying off with elytra. You can also add a cooldown after combat and block firework boosting.

This is still a development build. I've tested it on a single client against my own isolated test server, but two-player PvP damage and running it on a real server haven't been checked yet.

## What you need

- Minecraft 26.2 and Java 25
- Fabric Loader 0.20.1 or newer and a compatible Fabric API (I built it against 0.156.0+26.2)
- I had CombatPersistence 1.10.0+26.2 on my test server. I haven't confirmed how it behaves with modified builds of it, or whether everything works together in normal play.

## Installing

- Put the built CombatConfig jar in the **server's** `mods` folder, next to Fabric API. Clients don't need it.
- Start the server once to generate the config. Back up your server files before you install or upgrade anything.
- CombatConfig keeps its own timers. It never removes or swaps out anyone's elytra or touches their inventory.

## How it works

The combat tag lasts 60 seconds by default. Any real, positive PvP damage tags both players and resets the timer. Direct attacks, projectiles and attributed explosions count by default. Shield-blocked hits, potion damage and damage the mod can't attribute are turned off by default. Hitting yourself, or taking damage that isn't attributed to a player, doesn't tag you.

Tagged players can't start elytra flight, and if they're already flying it gets cancelled. You can also set a cooldown after the tag ends, and restrict firework boosting if you want.

Timers are saved by player UUID. Offline time counts towards the timer by default, but you can make it pause while a player is offline.

Config, state, backups and change history all sit in the server's config directory. Invalid changes get rejected. It's worth keeping backups somewhere off the server just in case.

## Commands

`/combatconfig help`, `status` and `version` work for everyone. The admin commands need operator permission by default:

- `reload`, `get <setting>`, `set <setting> <value>` (settings tab-complete)
- `tag <player>`, `untag <player>`, `bypass <player>`
- `debug`, `history`, `backup`, `restore <backup>`
- `report`, `checkupdates`

Example: `/combatconfig set combat.durationSeconds 60`. If your server has players you don't want running admin commands, leave them operator-only.

## Reporting (optional)

Reporting and update checks are off by default. If you want reporting, set up your own trusted HTTPS endpoint and recipient, and pass the service token in through the server process's `COMBATCONFIG_REPORT_TOKEN` environment variable. It isn't a built-in email sender, so check whatever provider you use before turning it on. Update checks also need your own explicit HTTPS endpoint. Don't commit endpoints, tokens, private addresses or server data anywhere. My tests use a fake transport and never actually send anything.

## Building and testing

You need a separate Minecraft 26.2 Fabric server (with its runtime libraries and processed Fabric API mods) to build against. The build compiles straight against the named 26.2 server classes.

```powershell
./gradlew.bat --offline --no-daemon clean build -PtestServerDir=C:\path\to\isolated-server
```

Use Java 25 for this. The jar ends up in `build/libs/`. The `logicTest` task runs my plain Java test harness and is part of `check`. The normal JUnit `test` task is switched off on purpose.

The logic tests cover damage qualification, timer refresh and expiry, cooldown, bypass, offline persistence, config validation, backups and redaction, recovery from a corrupt state, and mock report delivery. Passing those doesn't prove the mod works in a real game, so I check server startup and actual gameplay separately, on a localhost-only server with its own client folder. I don't use my normal worlds or inventories for destructive tests.
