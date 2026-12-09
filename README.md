# Accelerated Damage

Accelerated Damage is a server-side Fabric and NeoForge mod for Minecraft 26.3 that adds gamerules for accelerated combat and damage mechanics.

All rules are off by default.

## Features

- **Disable Invincibility Frames**: removes the repeated-damage invincibility window for every damage source, so every hit takes the full-damage path, where vanilla applies knockback, the hurt flash and the hurt sound (a hit that a shield blocks completely still does not). Neither `disable_i_frames` nor `faster_effect_ticking` changes Minecraft 26.3's temporary invulnerability, which rejects all damage except `/kill`, the void and a creative player's attack. Vanilla gives it to the horses and skeletons of a skeleton trap (60 ticks), and a mob that converts into another mob keeps what is left of it
- **Faster Effect Ticking**: damage and healing over time run 10x faster (status effects, fire, freezing + powder snow, drowning + drying out, hunger regeneration + starvation, Peaceful regeneration, bees dying after a sting, lingering potion + dragon's breath clouds, beacon + conduit pulses, self-healing of allays + horses + happy ghasts + the wither + the ender dragon)
- **Faster Mob Attacks**: mob attack timers run 10x faster with Faster Effect Ticking (melee cooldowns, ranged attack intervals, bow draw + crossbow charge, guardian beams, blaze + ghast fireballs, shulker bullets, evoker fangs, vex summoning, creeper fuses, ravager roars, phantom swoops, wither skulls, ender dragon fireballs + breath, warden sonic booms, breeze wind charges, goat rams, frog tongues, conduit attacks) while movement, pathfinding, targeting and spear charges stay at normal speed
- **Shorter Damage Window**: with Faster Effect Ticking the damage invincibility window lasts one server tick, so repeated contact damage (cactus, lava, fire, magma, suffocation, cramming, the world border) lands 10x as often, and melee + projectile hits get the shorter window too
- **Disable Attack Cooldown**: server-authoritative attacks are fully charged immediately, independent of server tick rate
- **Instant Shooting**: bows and crossbows charge fully immediately, and tridents have no minimum throw time

## Requirements

- Minecraft 26.3
- Java 25+
- [Fabric Loader](https://fabricmc.net/use/) 0.19.5+ with [Fabric API](https://modrinth.com/mod/fabric-api) ([download the latest release](https://modrinth.com/mod/fabric-api/versions)), or [NeoForge](https://neoforged.net/) 26.3.0.99+

## Commands

- `/gamerule accelerateddamage:<rule>` - shows a rule's value
- `/gamerule accelerateddamage:<rule> true | false` - turns a rule on or off

## Config

Each rule is a gamerule:

- **Disable Invincibility Frames**: `accelerateddamage:disable_i_frames`
- **Faster Effect Ticking**: `accelerateddamage:faster_effect_ticking`
- **Disable Attack Cooldown**: `accelerateddamage:disable_attack_cooldown`
- **Instant Shooting**: `accelerateddamage:instant_shoot`

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth and CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [Development](docs/DEVELOPMENT.md) - GameTest coverage and client recordings
