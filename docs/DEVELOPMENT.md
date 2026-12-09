# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

## GameTests

`runAllGameTests` includes Fabric and NeoForge server GameTests and the Fabric client GameTest. Shared server scenarios live in `common/src/gametest` and are registered by each loader. Client scenarios connect a vanilla client to a dedicated modded server, spawn player-shaped targets and act only through `ClientGameTestPlayerActions`: the player turns to the target, walks into vanilla reach and presses the real attack or use key, and the shared guard fails the test if the crosshair is not on the target, the target is out of reach, or an interaction-range attribute was changed.

## Client recordings

```shell
GTR_RECORDING_PROFILE=showcase heavy --mem 6G --label accelerateddamage-recording -- ./gradlew --no-daemon :fabric:recordClientGameTest
```

Recordings and their JSON metadata are written to `build/recordings`. The showcase covers rapid melee against a player target with its health printed after each hit, drowning, bow, crossbow, trident, and accelerated fire and poison on a mob. The melee, drowning, bow, crossbow and trident stages are each followed by the same actions with the rule off, where only the first hit of each window lands. The fire and poison stage is compared against a fresh mob with the rule off. The crossbow firework case is covered by the server GameTest.
