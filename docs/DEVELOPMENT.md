# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The GameTests use BrainageLib's test fixtures (`brainagelib-gametest`), which are not on Maven Central. `ci_prepare_siblings` in `gradle.properties` makes CI clone BrainageLib at commit `c98812c7974046f8e0bdb5a1c896675bc939c9f0` beside the checkout, as `../BrainageLib`, and publish it to its local repo. A local build needs the same:

```shell
git clone https://github.com/brainage04/BrainageLib.git ../BrainageLib
git -C ../BrainageLib checkout c98812c7974046f8e0bdb5a1c896675bc939c9f0
../BrainageLib/gradlew -p ../BrainageLib publishAllPublicationsToLocalRepository
```

The conventions plugin manages headless client GameTests. The client-options property prevents it from copying a developer's Prism options into the test instance.

`TelekinesisClientGameTest` runs the showcase film, `TelekinesisShowcase` in `fabric/src/recording` (the film-only source set, with its captions in `telekinesis-captions.json`), so `fabric/src/gametest` holds only tests: one stage per feature, each with its caption, and each checks on the server that the drops went where the caption says. The stages are a mined ore, a broken chest, a felled tree, a killed husk, a credited kill and an uncredited kill, an item frame, an armour stand, a chest minecart, lit TNT, a respawn anchor outside the Nether, a full inventory, the personal setting turned off with a broken chest and a killed husk, and a bed in the Nether. Every stage starts with the player already looking at the first block or entity it acts on. The tree stage opens two blocks from the trunk, holds the attack key from the first log to the last, breaks three logs from outside, walks in under the trunk, stops and breaks the rest overhead. Afterwards the player stands still and looks up at the leaves decaying. The test prints `STAGE_START`/`STAGE_END` lines around what a finished film keeps, and everything between them (teleports, setup, chunk loading) is meant to be cut. Every stage plays like a person: the player walks with the movement keys, turns to the target and presses the attack or use key through `ClientGameTestPlayerActions`, which fails the stage unless the crosshair is on the target and the target is inside vanilla reach (4.5 blocks to a block, 3.0 to an entity). A stage that holds the attack key through several blocks checks that they break in the order the crosshair goes through them, because a held attack breaks only the block under the crosshair. Never raise `BLOCK_INTERACTION_RANGE` and never break a block on the server for the camera. Record it on a host with PulseAudio:

```shell
GTR_RECORDING_PROFILE=showcase ./gradlew --no-daemon :fabric:recordClientGameTest
```

Record the film on a GPU display, not an Xvfb one: pass `-PrecordingDisplay=:1` on a host whose `:1` is a real card, and keep the take only when the recorder reports `gpu.active` true, an NVIDIA renderer, and 30 or more presented frames a second. The delivered film is that take trimmed to the stages: cut the world load before the first caption, the scene setups that leave the camera still for more than a second, the dimension change, and the world-save screen at the end, then re-encode at 30 fps CFR with no stage straddling a join.

`:fabric:pitest` runs mutation tests on `TelekinesisConfigManager` against its unit tests. It is not part of `check`, and the report is written to `fabric/build/reports/pitest`.

## How drops are captured

The capture itself is BrainageLib's shared engine (`io.github.brainage04.brainagelib.drops`, see BrainageLib's
`docs/DEVELOPMENT.md`): its mixins open a capture scope for a player's block break, a mob's death loot credited to a
player, a hanging decoration or armour stand the player breaks, a boat or minecart the player breaks, an explosion's
block step, a bed or respawn anchor the player clicked, and a decaying leaf of a tree the player cut (every log a player
breaks is recorded, whoever they are). The mob scope asks the game's own `LivingEntity#getKillCredit`, whose last-hurt
record expires after the game's 100 ticks (`LivingEntity.java:484-488`), so a death the game credits to nobody, or to a
mob, keeps its loot in the world.
This mod has no mixins of its own. It registers `TelekinesisDropPolicy` at `DropPolicies.DEFAULT_PRIORITY`: it governs
every player and delivers to those whose server-wide and personal settings are both on, so a minigame that registers a
higher policy keeps its own rules for the players in its matches. What a policy does not deliver stays in the world.

## GameTests

BrainageLib captures the drops, and its `DropCaptureGameTests` and `SupportBreakGameTests` cover the decorations, vehicles, beds, support blocks and credited kills. This repo tests the settings, the commands and the drop behaviour those suites leave out.

`TelekinesisDropGameTests` covers experience, Mending, overflow, kill loot, TNT, an anchor blast, the dragon, felled trees, nested drops, and each setting switched off. The explosion tests blow up a chest of 64 emeralds, because container contents always drop while explosions destroy block loot at random.

`TelekinesisSettingsGameTests` runs every command and checks its answer, then takes the preferences file through restarts and unreadable edits.
