# AcceleratedDamage

AcceleratedDamage is a server-side Fabric and NeoForge mod for Minecraft 26.4.1 that adds accelerated combat and damage mechanics!

## Features

- **Damage invincibility**: removes the repeated-damage invincibility window for every damage source, so every hit knocks back, flashes and plays the hurt sound (except hits a shield blocks completely)
- **Temporary invulnerability**: separate fixed-time invulnerability, unchanged by the `disable_i_frames` and `faster_effect_ticking` settings, rejects all damage except `/kill`, the void and a creative player's attack (skeleton trap horses and skeletons get 60 ticks, converted mobs keep what is left)
- **Faster effect ticking**: damage and healing over time 10x faster: status effects, fire, freezing (including powder snow build-up), drowning, drying out, hunger-based and Peaceful regeneration, starvation, bees dying after a sting, lingering potion and dragon's breath clouds, beacon and conduit pulses (conduits attack 10x as often), self-healing of allays, horses, happy ghasts, the wither and the ender dragon
- **Faster mob attacks**: 10x for melee cooldowns, ranged intervals, mob bow draw and crossbow charge, and wind-ups/cooldowns of guardian beams, blaze, ghast and ender dragon fireballs, dragon breath, shulker bullets, evoker fangs, vex summoning, creeper fuses, ravager roars, phantom swoops, wither skulls, warden sonic booms, breeze wind charges, goat rams, frog tongues (movement, pathfinding, targeting and spear charges unchanged)
- **Shorter invincibility window**: with faster effect ticking, the damage invincibility window shrinks 10x to one server tick, so repeated contact damage (cactus, lava, fire, magma, suffocation, cramming, world border) lands 10x as often under vanilla's cap, and melee and projectile hits get it too
- **Attack cooldown**: attacks fully charged immediately, independent of server tick rate
- **Instant shooting**: bows and crossbows fully charged immediately, no minimum trident throw time
- **Faster consuming**: food, potions, milk and everything else that is eaten or drunk takes a tenth of the time (to the nearest tick), for players and mobs (with AdminToolkit's `instant_consume` on as well, it takes one tick)

## Requirements

- Minecraft 26.4.1
- Java 25+
- [Fabric Loader](https://fabricmc.net/use/) 0.20.0+ with [Fabric API](https://modrinth.com/mod/fabric-api) ([download the latest release](https://modrinth.com/mod/fabric-api/versions)), or [NeoForge](https://neoforged.net/) 26.4.0.0-beta+

## Commands

In single-player, you can use the `config` commands in your own world with cheats off. On servers, they are for operators (level 2 or higher). Command blocks and functions cannot use them.

- `/accelerateddamage config [status]` - shows every setting
- `/accelerateddamage config <setting> [status]` - shows one setting
- `/accelerateddamage config <setting> <enable|disable|toggle>` - changes one setting, saved at once
- `/accelerateddamage config reload` - re-reads `config/accelerateddamage.json`

## Config

`config/accelerateddamage.json` applies to every world, and every setting is on by default.

- **disable_i_frames**: disables damage invincibility
- **faster_effect_ticking**: runs damage, healing and mob attack timers ten times faster
- **disable_attack_cooldown**: no attack cooldown
- **instant_shoot**: removes bow, crossbow and trident charge time
- **faster_consuming**: eats and drinks ten times faster

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - client GameTests and recordings
- [Icon](docs/icon/README.md) - artwork source and credits
