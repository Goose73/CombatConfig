# CombatConfig

Development-stage Fabric mod for Minecraft 26.2. Requires Java 25.

Features: configurable combat tagging, elytra restrictions, persistent timers, administration commands and optional reporting.

Build: provision an isolated Minecraft 26.2 Fabric server with dependencies, then run `gradlew.bat check jar -PtestServerDir=PATH`.

Reporting is opt-in; supply credentials through the environment, never commit them. Client integration testing is pending.
