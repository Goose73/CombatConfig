# Changelog

## 1.0.0+mc26.2-dev (22 December 2026)

- Flight now gets cancelled during the post-combat cooldown as well, even after the combat timer itself has run out.
- Wrote up the install steps, default behaviour, admin commands, config, optional reporting, and how the automated and in-game tests are kept separate.

What I checked for this build:
- Clean offline Gradle build and all five logic-test groups passed on Java 25.
- My isolated Fabric 26.2 server started up with CombatConfig loaded.
- Console status, version, default duration and the disabled reporting and update checks all did what they should.
- Single-client tests passed for live flight, cooldown, bypass, reconnecting, timers surviving a restart, and damage that shouldn't tag a player. The details are in TESTING.md.
- Two-player PvP detection and running it on a real server haven't been verified yet, so don't treat this build as production-ready.
