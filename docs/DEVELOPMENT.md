# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

Shared server scenarios live in `common/src/gametest` and each loader registers them. Scenarios change settings in memory and never save them, except the config command scenario, which uses a temporary directory. Client scenarios connect a client that runs the mod too to a dedicated modded server and spawn player-shaped targets. They act only through `ClientGameTestPlayerActions`, so the player turns to the target, walks into vanilla reach and presses the real attack or use key. The shared guard fails the test if the crosshair is not on the target, the target is out of reach, or an interaction-range attribute was changed.

## Recordings

The showcase recording covers these stages:

- Rapid melee against a player target, with its health printed after each hit
- Drowning, bow, crossbow and trident, each followed by the same actions with the setting off, where only the first hit of each window lands
- Accelerated fire and poison on a mob, compared against a fresh mob with the setting off

The crossbow firework case is covered by the server GameTest, not the recording.
