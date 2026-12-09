# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

## GameTests

`runAllGameTests` includes Fabric and NeoForge server GameTests and the Fabric client GameTest. Shared server scenarios live in `common/src/gametest` and are registered by each loader. Client scenarios join a dedicated server with the mod from a client that also has the mod, spawn player-shaped targets and act through real input: the player turns to the target, walks into vanilla reach and presses the real attack or use key (`ClientGameTestPlayerActions`, plus direct key presses for hotbar selection and shooting), and the shared guard fails the test if the crosshair is not on the target, the target is out of reach, or an interaction-range attribute was changed.

## Client recordings

```shell
GTR_RECORDING_PROFILE=showcase ./gradlew --no-daemon :fabric:recordClientGameTest
```

Recordings and their JSON metadata are written to `build/recordings`. The showcase covers rapid melee against a player target with its health printed after each hit, drowning, bow, crossbow, trident, and accelerated fire on one mob and poison on another. Each of those stages except the last is followed by a rule-off stage. Melee runs the same actions with the rule off. Drowning runs two seconds with the rule off and fails unless the air stays at its maximum and health at 20. Bow, crossbow and trident keep Instant Shooting on, turn Disable Invincibility Frames off, and fail if a repeat shot lands in full. Fire and poison are compared against a fresh mob with the rule off. The crossbow firework case is covered by the server GameTest.
