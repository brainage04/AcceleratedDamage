# Accelerated Damage

Accelerated Damage is a server-side Fabric and NeoForge mod for Minecraft 26.3 that adds accelerated combat and damage mechanics!

## Features

- **Damage invincibility**: removes the repeated-damage invincibility window for every damage source, so every hit knocks back, flashes and plays the hurt sound (except hits a shield blocks completely)
- **Temporary invulnerability**: separate fixed-time invulnerability, unchanged by the `disable_i_frames` and `faster_effect_ticking` settings, rejects all damage except `/kill`, the void and a creative player's attack (skeleton trap horses and skeletons get 60 ticks, converted mobs keep what is left)
- **Faster effect ticking**: damage and healing over time 10x faster: status effects, fire, freezing (including powder snow build-up), drowning, drying out, hunger-based and Peaceful regeneration, starvation, bees dying after a sting, lingering potion and dragon's breath clouds, beacon and conduit pulses (conduits attack 10x as often), self-healing of allays, horses, happy ghasts, the wither and the ender dragon
- **Faster mob attacks**: 10x for melee cooldowns, ranged intervals, mob bow draw and crossbow charge, and wind-ups/cooldowns of guardian beams, blaze, ghast and ender dragon fireballs, dragon breath, shulker bullets, evoker fangs, vex summoning, creeper fuses, ravager roars, phantom swoops, wither skulls, warden sonic booms, breeze wind charges, goat rams, frog tongues (movement, pathfinding, targeting and spear charges unchanged)
- **Shorter invincibility window**: with faster effect ticking, the damage invincibility window shrinks 10x to one server tick, so repeated contact damage (cactus, lava, fire, magma, suffocation, cramming, world border) lands 10x as often under vanilla's cap, and melee and projectile hits get it too
- **Attack cooldown**: attacks fully charged immediately, independent of server tick rate
- **Instant shooting**: bows and crossbows fully charged immediately, no minimum trident throw time

## Requirements

- Minecraft 26.3
- Java 25+
- [Fabric Loader](https://fabricmc.net/use/) 0.19.5+ with [Fabric API](https://modrinth.com/mod/fabric-api) ([download the latest release](https://modrinth.com/mod/fabric-api/versions)), or [NeoForge](https://neoforged.net/) 26.3.0.99+
- [BrainageLib](https://github.com/brainage04/BrainageLib) 2.0.0+ and below 3.0.0 ([download the latest release](https://github.com/brainage04/BrainageLib/releases/latest))

## Commands

All commands need operator permission.

- `/accelerateddamage config [status]` - shows every setting
- `/accelerateddamage config <setting> [status]` - shows one setting
- `/accelerateddamage config <setting> <enable|disable|toggle>` - changes one setting, saved at once
- `/accelerateddamage config reload` - re-reads `config/accelerateddamage.json`
- `/accelerateddamage help` - shows the command summary

Listed in [BrainageLib's](https://github.com/brainage04/BrainageLib#commands) `/servermods` help.

## Config

`config/accelerateddamage.json` applies to every world, and every setting is off by default. Commands and `/accelerateddamage config reload` apply changes without a restart.

- **disable_i_frames**: disables damage invincibility
- **faster_effect_ticking**: runs damage, healing and mob attack timers ten times faster
- **disable_attack_cooldown**: no attack cooldown
- **instant_shoot**: removes bow, crossbow and trident charge time

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - client GameTests and recordings
- [Icon](docs/icon/README.md) - artwork source and credits
