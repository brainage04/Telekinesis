# Telekinesis

Telekinesis is a server-side Fabric and NeoForge mod for Minecraft 26.3 that places drops and experience directly into a player's inventory and experience total.

## Features

- **Per-player switch**: on by default for each player, stored by UUID in `telekinesis-players.json` in the world folder
- **Real loot results**: Fortune, Silk Touch, Looting, random loot, block-entity and container contents, equipment drops with their drop chances and modded loot tables all kept
- **Whole drops**: every item stack one source produces, including non-guaranteed and multiple unique drops
- **Overflow**: what the inventory cannot take drops at the player's feet as an item entity
- **Experience**: credited straight to the player, repairing Mending items first like an experience orb
- **One switch for every source**: the server-wide and personal settings cover every source below
- **Mined blocks**: blocks the player breaks, including blocks other mods break through the normal block-break path or in the player's name
- **Leaves of a tree the player cut**: leaves (up to six away) that the broken log held up and that decay within a minute go to whoever broke the last log holding them, and drop in the world when that player's Telekinesis is off or nobody cut the tree
- **Mob kills**: drops and experience of mobs the game credits to the player (melee, arrows, tridents, Harming potions, fireworks, thorns, lit TNT, a tamed wolf), including a mob that dies to a fall, lava, the void or another mob within five seconds of the player's hit, and the ender dragon's experience (other pets' kills do not count)
- **Item frames, paintings, cushions and armour stands**: what the player breaks goes to the player (frame and held item, painting, cushion, stand and its equipment), as does an item punched out of a frame and anything the player's blast breaks, while creeper blasts, fire and lost support leave drops in the world and a creative break drops nothing
- **Explosions**: block drops and container contents from explosions the player caused (lit TNT and chained TNT, owned projectiles and fireballs, hit end crystals, used beds in the Nether and End, used respawn anchors outside the Nether), while creepers and TNT nobody lit (redstone, fire) name no player
- **Boats and minecarts**: every vehicle the player breaks (boats, rafts, chest boats, minecarts, chest, hopper, furnace and TNT minecarts) goes into their inventory with its contents, except a TNT minecart that primes, while lava, fire and mobs name no player and a creative break discards it
- **Dead players**: while the player is dead, their kills and explosions drop in the world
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

Listed in [BrainageLib's](https://github.com/brainage04/BrainageLib#commands) `/servermods` help and first-join notice.

## Config

`config/telekinesis.json` holds the server-wide setting, enabled by default. Both it and the player's own setting must be enabled for Telekinesis to take effect.

## Compatibility

Mods that break blocks through the normal player block-break path work with Telekinesis, including [Vein Miner](https://github.com/brainage04/VeinMiner), whose connected blocks go to the breaking player.

Mob drops that mods add or change in NeoForge's living-drops event go to the player too. Drops only reach a player in the same dimension, and otherwise stay in the world.

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - how drops are captured, the GameTests and the showcase film
