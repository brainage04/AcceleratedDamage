# Accelerated Damage

Accelerated Damage is a server-side Fabric and NeoForge mod for Minecraft 26.3 that exposes configurable accelerated combat and damage mechanics as gamerules. Clients do not need to install the mod, and every rule is off by default.

## Features

- **Damage invincibility**: disables the repeated-damage invincibility window for every damage source, so every hit also knocks its target back (a hit that a shield blocks completely still does not), because vanilla applies knockback, the hurt flash and the hurt sound only to a hit that takes the full-damage path
- **Temporary invulnerability**: Minecraft 26.3 split this fixed-time invulnerability, which rejects all damage except `/kill`, falling into the void and a creative player's attack, from the damage invincibility window, and neither `disable_i_frames` nor `faster_effect_ticking` changes it (vanilla gives it to the horses and skeletons of a skeleton trap for 60 ticks, and a converted mob keeps what is left of it)
- **Faster effect ticking**: runs damage and healing over time ten times faster, as if each server tick were ten vanilla ticks, covering status effects, fire, freezing (including powder snow build-up), drowning and drying out, hunger-based and Peaceful regeneration, starvation, bees dying after they sting, lingering potion and dragon's breath clouds, beacon and conduit pulses (conduits also attack ten times as often), and the self-healing of allays, horses, happy ghasts, the wither and the ender dragon
- **Faster mob attacks**: mob attacks use the same timeline, covering melee cooldowns, ranged attack intervals, bow draw and crossbow charge for mobs, and the wind-ups and cooldowns of guardian beams, blaze and ghast fireballs, shulker bullets, evoker fangs and vex summoning, creeper fuses, ravager roars, phantom swoops, wither skulls, ender dragon fireballs and breath, warden sonic booms, breeze wind charges, goat rams and frog tongues, while movement, pathfinding, targeting and spear charges (whose damage depends on speed) stay at normal speed
- **Shorter invincibility window**: with faster effect ticking the damage invincibility window gets the same ten times compression and lasts one server tick, so repeated contact damage (cactus, lava, fire, magma, suffocation, cramming, the world border) lands ten times as often while the vanilla cap on how often damage can land is kept, and melee and projectile hits get the shorter window too
- **Attack cooldown**: makes server-authoritative attacks fully charged immediately, independently of server tick rate
- **Instant shooting**: fully charges bows and crossbows immediately and removes the trident's minimum throw time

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

## Compatibility

No known incompatibilities

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - client GameTests and recordings
- [Icon](docs/icon/README.md) - artwork source and credits
