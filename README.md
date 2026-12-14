# Accelerated Damage

Accelerated Damage is a server-side Fabric and NeoForge mod for Minecraft 26.3 that exposes configurable accelerated combat and damage mechanics as gamerules. Clients do not need to install the mod, and every rule is off by default.

## Features

- **Damage invincibility**: removes the repeated-damage invincibility window for every damage source, so every hit knocks back, flashes and plays the hurt sound (except hits a shield blocks completely)
- **Temporary invulnerability**: separate fixed-time invulnerability, unchanged by `disable_i_frames` and `faster_effect_ticking`, rejects all damage except `/kill`, the void and a creative player's attack (skeleton trap horses and skeletons get 60 ticks, converted mobs keep what is left)
- **Faster effect ticking**: damage and healing over time 10x faster (each server tick counts as ten vanilla ticks): status effects, fire, freezing (incl. powder snow build-up), drowning, drying out, hunger-based and Peaceful regeneration, starvation, bees dying after a sting, lingering potion and dragon's breath clouds, beacon and conduit pulses (conduits attack 10x as often), self-healing of allays, horses, happy ghasts, the wither and the ender dragon
- **Faster mob attacks**: same 10x timeline for melee cooldowns, ranged attack intervals, mob bow draw and crossbow charge, and the wind-ups/cooldowns of guardian beams, blaze and ghast fireballs, shulker bullets, evoker fangs, vex summoning, creeper fuses, ravager roars, phantom swoops, wither skulls, ender dragon fireballs and breath, warden sonic booms, breeze wind charges, goat rams, frog tongues (movement, pathfinding, targeting and spear charges, whose damage depends on speed, stay at normal speed)
- **Shorter invincibility window**: with faster effect ticking, the damage invincibility window shrinks 10x to one server tick, so repeated contact damage (cactus, lava, fire, magma, suffocation, cramming, world border) lands 10x as often under vanilla's cap, and melee and projectile hits get it too
- **Attack cooldown**: server-authoritative attacks fully charged immediately, independent of server tick rate
- **Instant shooting**: bows and crossbows fully charged immediately, no minimum trident throw time

## Requirements

- Minecraft 26.3
- Java 25+
- [Fabric Loader](https://fabricmc.net/use/) 0.19.5+ with [Fabric API](https://modrinth.com/mod/fabric-api) ([download the latest release](https://modrinth.com/mod/fabric-api/versions)), or [NeoForge](https://neoforged.net/) 26.3.0.99+

## Commands

- `/gamerule accelerateddamage:disable_i_frames` - shows the rule's value, and adding `true` or `false` sets it

## Config

- `accelerateddamage:disable_i_frames` - disables damage invincibility
- `accelerateddamage:faster_effect_ticking` - runs damage, healing and mob attack timers ten times faster
- `accelerateddamage:disable_attack_cooldown` - makes attacks fully charged immediately
- `accelerateddamage:instant_shoot` - removes bow, crossbow and trident charge time

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - client GameTests and recordings
- [Icon](docs/icon/README.md) - artwork source and credits
