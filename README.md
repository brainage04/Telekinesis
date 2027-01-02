# Telekinesis

Telekinesis is a server-side Fabric and NeoForge mod for Minecraft 26.4.1 that places drops and experience directly into a player's inventory and experience total.

## Features

- **Per-player switch**: on by default for each player, stored by UUID in `config/telekinesis-players.json`
- **Real loot results**: Fortune, Silk Touch, Looting, random loot, block-entity and container contents, equipment drops with their drop chances and modded loot tables all kept
- **Whole drops**: every item stack one source produces, including non-guaranteed and multiple unique drops
- **Overflow**: what the inventory cannot take drops at the player's feet as an item entity
- **Experience**: credited straight to the player, repairing Mending items first like an experience orb
- **One switch for every source**: the server-wide and personal settings cover every source below
- **Mined blocks**: blocks the player breaks, including blocks other mods break through the normal block-break path or in the player's name
- **Leaves of a tree the player cut**: leaves (up to six blocks away) that the broken log held up and that decay within a minute go to whoever broke the last log holding them, and drop in the world when that player's Telekinesis is off or nobody cut the tree
- **Mob kills**: drops and experience of mobs the game credits to the player (melee, arrows, tridents, Harming potions, fireworks, thorns, lit TNT, a tamed wolf), including a mob that dies to a fall, lava, the void or another mob within five seconds of the player's hit, and the ender dragon's experience (other pets' kills do not count)
- **Item frames, paintings, cushions and armor stands**: what the player breaks goes to the player (frame and held item, painting, cushion, stand and its equipment), as does an item punched out of a frame and anything the player's blast breaks, while creeper blasts, fire and lost support leave drops in the world and a creative break drops nothing
- **Explosions**: block drops and container contents from explosions the player caused (lit TNT and chained TNT, owned projectiles and fireballs, hit end crystals, used beds in the Nether and End, used respawn anchors outside the Nether), while creepers and TNT nobody lit (redstone, fire) name no player
- **Boats and minecarts**: every vehicle the player breaks (boats, rafts, chest boats, minecarts, chest, hopper, furnace and TNT minecarts) goes into their inventory with its contents, except a TNT minecart that primes, while lava, fire and mobs name no player and a creative break discards it
- **Dead players**: while the player is dead, their kills and explosions drop in the world
- **Never captured**: items created by commands (`/give`, `/summon`, `/loot`), drops nobody caused (a mob the game credits to nobody, an explosion without a player cause), other players' death drops, and unrelated item and experience entities

## Requirements

- Minecraft 26.4.1
- Java 25+
- Fabric Loader 0.20.0+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.4.0.0-beta+
- [BrainageLib](https://github.com/brainage04/BrainageLib) 1.0.0+ and below 2.0.0 ([download the latest release](https://github.com/brainage04/BrainageLib/releases/latest))

## Commands

- `/telekinesis [status]` - shows whether it is on for you, and says when the server has turned it off
- `/telekinesis <enable|disable|toggle>` - changes your persistent preference
- `/telekinesis help` - shows the command summary
- `/telekinesis config [status]` - inspects the server-wide state
- `/telekinesis config enabled [status|enable|disable|toggle]` - shows or changes the server-wide state and saves the change
- `/telekinesis config reload` - re-reads both config files without restarting

The `config` commands are for operators (level 2 or higher). In single-player, you can use them in your own world with cheats off.

Listed in [BrainageLib's](https://github.com/brainage04/BrainageLib#commands) `/brainagelib` help and first-join notice.

## Config

`config/telekinesis.json` holds the server-wide setting `enabled`, on by default. `config/telekinesis-players.json` holds each player's own setting, on by default. `/telekinesis config reload` applies hand edits to both files. A file that fails to load keeps the current values. Both must be enabled for Telekinesis to take effect.

## Compatibility

Mods that break blocks through the normal player block-break path work with Telekinesis, including [Vein Miner](https://github.com/brainage04/VeinMiner), whose connected blocks go to the breaking player.

Mob drops that mods add or change in NeoForge's living-drops event go to the player too. Drops only reach a player in the same dimension, and otherwise stay in the world.

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - how drops are captured, the GameTests and the showcase film
