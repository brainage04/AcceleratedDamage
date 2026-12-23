# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

Shared server scenarios live in `common/src/gametest` and each loader registers them. Scenarios change settings in memory and never save them, except the config command scenario, which uses a temporary directory. Client scenarios connect a client that runs the mod too to a dedicated modded server and spawn player-shaped targets. They act only through `ClientGameTestPlayerActions`, so the player turns to the target, walks into vanilla reach and presses the real attack or use key. The shared guard fails the test if the crosshair is not on the target, the target is out of reach, or an interaction-range attribute was changed.

## Recordings

The film is `AcceleratedDamageShowcase` in `fabric/src/recording`. It plays each scene with the setting off and then on, from the same spot, and fails when the two results do not differ as the setting promises. Every setting is on by default, so its first scene turns it off and on with the command.

A run that is not a recording then checks melee, drowning, bow, crossbow, trident, fire and poison hit by hit. Server GameTests cover beacon pulses and the firework crossbow, which are not in the film.
