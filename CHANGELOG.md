# Changelog

## 1.0.0+mc26.2-dev (22 December 2026)

- Apply existing-flight cancellation throughout the configured post-combat cooldown, even when the combat timer itself has expired.
- Document installation, default behaviour, administrative commands, configuration, opt-in reporting and the separated automated/integration test procedure.

Verification of this candidate:
- Clean offline Gradle build and all five logic-test groups passed on Java 25.
- Isolated Fabric 26.2 server loaded and reported successful startup with CombatConfig enabled.
- Console status, version, default duration and disabled reporting/update checks behaved as expected.
- Single-client live flight, cooldown, bypass, reconnect, restart persistence and negative damage tests passed; see TESTING.md. Two-player PvP attribution and deployment compatibility remain unverified. Do not treat this candidate as a production-certified release.
