# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The mod depends on BrainageLib. `ci_prepare_siblings` in `gradle.properties` makes CI clone BrainageLib at commit `d783aa0a761aa6523fbf3ed291d7b5ca288fbffc` (the `v2.0.0` tag) beside the checkout, as `../BrainageLib`, and publish it to its local repo. A local build needs the same:

```shell
git clone --branch v2.0.0 https://github.com/brainage04/BrainageLib.git ../BrainageLib
../BrainageLib/gradlew -p ../BrainageLib publishAllPublicationsToLocalRepository
```

Shared server scenarios live in `common/src/gametest` and each loader registers them. Scenarios set the settings in memory through `AcceleratedDamageConfigManager.config()` and never save them, except the config command scenario, which points the manager at a temporary directory. Client scenarios connect a vanilla client to a dedicated modded server and spawn player-shaped targets. They act only through `ClientGameTestPlayerActions`, so the player turns to the target, walks into vanilla reach and presses the real attack or use key. The shared guard fails the test if the crosshair is not on the target, the target is out of reach, or an interaction-range attribute was changed.

## Recordings

The showcase recording covers these stages:

- Rapid melee against a player target, with its health printed after each hit
- Drowning, bow, crossbow and trident, each followed by the same actions with the setting off, where only the first hit of each window lands
- Accelerated fire and poison on a mob, compared against a fresh mob with the setting off

The crossbow firework case is covered by the server GameTest, not the recording.
