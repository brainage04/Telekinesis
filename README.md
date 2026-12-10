# Telekinesis

Telekinesis is a server-side Fabric and NeoForge mod for Minecraft 26.3 that places drops and experience directly into a player's inventory and experience total.

## Features

- **Per-player switch**: Telekinesis is enabled for each player by default, and preferences are stored by UUID in `telekinesis-players.json` in the current world's directory and survive restarts
- **Real loot results**: uses Minecraft's actual loot results, so Fortune, Silk Touch, Looting, random loot, block-entity and container contents, equipment drops with their drop chances, and modded loot tables are all kept
- **Whole drops**: handles every item stack produced by one source, including non-guaranteed and multiple unique drops
- **Overflow**: inserts as much as the player's inventory can accept, and what does not fit is moved, as the game's own item entity, to that player's feet instead of staying where it was produced
- **Experience**: credits the experience from the same source directly to that player, repairing Mending items first as an experience orb would
- **One switch for every source**: the server-wide and personal settings cover every source, with no separate switch per source
- **Mined blocks**: blocks the player breaks, including blocks other mods break through the normal player block-break path or break naming the player as the breaker
- **Leaves of a tree the player cut**: when the player breaks a log, the leaves that log held up (up to six leaves away, as the game counts it) and that decay within the next minute drop for that player. A leaf belongs to whoever broke the last log that held it up, so when two players cut one tree, a leaf the second player's log held is theirs, and drops in the world if their Telekinesis is off. Leaves another tree's logs still hold, and leaves of trees nobody cut, drop in the world
- **Mob kills**: the drops and experience of a mob the game credits to the player, which is the very player it awards the kill statistic and the `player_killed_entity` advancement to. That covers melee hits, the player's arrows, tridents, damaging thrown potions (Harming, while Poison and Wither effects are not credited), fireworks, thorns damage from armour the player wears, TNT the player lit, and a kill by the player's tamed wolf. The game remembers the player's hit for five seconds, so a mob that dies from something else inside those five seconds, such as a fall, lava, the void or another mob's blow, is still credited to the player and its drops are captured. Once those five seconds are gone the game clears that record, so it credits nobody (or whatever mob hit it last) and the drops stay in the world. The mod asks the game's own credit at the moment of death instead of keeping its own timer, so it cannot disagree with vanilla. Other pets' kills are not credited to their owner by the game, so they do not count. The ender dragon's experience, which it releases during its death animation, goes to the player who killed it
- **Item frames, paintings, cushions and armour stands**: the drops of an item frame (plain or glowing), painting, cushion or armour stand a player breaks go to the player, which is the frame's own item and the item it held, the painting or cushion itself, or the stand and the equipment it wore. A punch knocks an item out of a frame first, and that item goes to the player as well. A blast the player caused counts, through the player it names, while a creeper's blast, a fire and a decoration that lost its support leave their drops in the world, and a creative break drops nothing at all
- **Explosions**: the drops of blocks (and the contents of containers) broken by an explosion the player caused. The game records the cause as the explosion's source, and Telekinesis follows it: TNT the player lit, directly or with a flaming arrow, and further TNT that this TNT sets off, a projectile or fireball the player owns, an end crystal the player hit, and a bed or charged respawn anchor the player used where it explodes (beds in the Nether and the End, anchors outside the Nether). The game itself names no cause for a bed or anchor explosion, so Telekinesis credits the player who used it for that one explosion's block drops only, and its damage, knockback and kill credit stay the game's. Creepers and TNT that nobody lit (redstone, fire) have no player cause, the game records none, and Telekinesis does not add one. Mobs an explosion kills follow the mob rule, and a frame, painting or armour stand the player's own blast breaks follows the item frame rule, and so do boats and minecarts
- **Boats and minecarts**: every vehicle the player breaks goes into their inventory, which covers boats, rafts, chest boats, minecarts, chest minecarts, hopper minecarts, furnace minecarts and TNT minecarts. A chest boat, chest minecart or hopper minecart hands over its contents with the vehicle, like a broken chest, a furnace minecart's fuel is not an item, and a TNT minecart that primes instead of breaking explodes as it always did. Lava, fire and a mob name no player, so what they break stays in the world, and a creative break discards the vehicle as it always did
- **Dead players**: while the player is dead, their kills and explosions drop in the world, because the inventory of a dead player is lost when they respawn
- **Never captured**: items created by commands (`/give`, `/summon`, `/loot`), drops nobody caused (a mob the game credits to nobody, an explosion without a player cause), other players' death drops, and unrelated item and experience entities

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+
- [BrainageLib](https://github.com/brainage04/BrainageLib) 2.0.0+ and below 3.0.0 ([download the latest release](https://github.com/brainage04/BrainageLib/releases/latest))

## Commands

- `/telekinesis`, `/telekinesis status` - shows the server-wide, personal and effective states
- `/telekinesis enable` - enables your persistent preference
- `/telekinesis disable` - disables your persistent preference
- `/telekinesis toggle` - toggles your persistent preference
- `/telekinesis help` - shows the command summary
- `/telekinesis config`, `/telekinesis config status` - inspects the server-wide state (operators only)
- `/telekinesis config enable` - enables the mod server-wide (operators only)
- `/telekinesis config disable` - disables the mod server-wide (operators only)
- `/telekinesis config toggle` - toggles the server-wide state (operators only)
- `/telekinesis config reload` - reloads `telekinesis.json` without restarting (operators only)

Telekinesis registers with [BrainageLib's](https://github.com/brainage04/BrainageLib#commands) combined first-join notice, and its `/servermods help` prints the help lists for all mods which depend on BrainageLib, while `/servermods config` (operators only) prints the settings command for each of them.

## Config

The server-wide setting defaults to enabled and is stored in `config/telekinesis.json`. The global and personal settings must both be enabled for Telekinesis to take effect. If that file or a world's `telekinesis-players.json` cannot be read, Telekinesis leaves it untouched, and changes made with commands apply until the server stops and the command says they could not be saved. Fix the file and restart the server, though for `telekinesis.json`, `/telekinesis config reload` also works.

## Compatibility

Telekinesis wraps the normal server-player block-break path rather than replacing loot-table calculation. Mods that break additional blocks through that path inherit Telekinesis automatically, including mob deaths and explosions without a player cause that happen during that break. In particular, every connected block mined by Vein Miner sends its drops and experience to the breaking player when both mods are installed, and Vein Miner continues to use normal world drops when Telekinesis is absent or ineffective for that player.

Mob drops are captured around the game's death-loot step, after NeoForge's living-drops event, so drops that mods add or change there go to the player too. Drops only reach a player in the same dimension, and otherwise they stay in the world.

The capture itself is [BrainageLib's](https://github.com/brainage04/BrainageLib#readme) shared drop engine, which Skyport Minigames uses too. When both are installed, a player in a Skyport Minigames match follows that match's rules (its mined-drops setting and its Telekinesis perks), and Telekinesis' own settings decide everywhere else.

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - how drops are captured, the GameTests and the showcase film
