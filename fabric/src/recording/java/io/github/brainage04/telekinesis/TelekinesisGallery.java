package io.github.brainage04.telekinesis;

import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Takes the four store pictures of Telekinesis: a chest and a herd, each without and with the mod.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class TelekinesisGallery implements FabricClientGameTest {
    // The places are picked for the clearing-frozen-peak-ring world in gallery-worlds.json.
    private static final GalleryView CHEST_SITE =
            new GalleryView(-10.5D, 120.0D, -290.5D, 131.6F, 24.0F);
    private static final GalleryView HERD_SITE =
            new GalleryView(-1903.5D, 94.0D, 1704.5D, 96.4F, 17.0F);

    private static final int ITEM_NAME_TICKS = 45;
    private static final int DROP_TICKS = 30;
    // A dying mob falls for 20 ticks, and its smoke hides the ground for about 40 more.
    private static final int DEATH_TICKS = 65;
    private static final double CHEST_DISTANCE = 3.4D;
    private static final double SCENE_SIZE = 40.0D;
    private static final double[][] HERD = {
        {4.2D, -1.7D}, {4.8D, 0.4D}, {4.4D, 2.3D}, {6.6D, -2.9D}, {6.9D, -0.6D}, {6.5D, 1.6D}
    };

    private NaturalGallery gallery;

    @Override
    public void runTest(final ClientGameTestContext context) {
        // film-setting: no hostile mob walks into a picture
        NaturalGallery.run(context, Difficulty.PEACEFUL, _ -> CHEST_SITE, this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        this.gallery = session;
        if (this.gallery.wants("01-chest-without")) {
            this.chest("01-chest-without", false);
        }
        if (this.gallery.wants("02-chest-with")) {
            this.chest("02-chest-with", true);
        }
        if (this.gallery.wants("03-herd-without")) {
            this.herd("03-herd-without", false);
        }
        if (this.gallery.wants("04-herd-with")) {
            this.herd("04-herd-with", true);
        }
    }

    private void chest(final String picture, final boolean enabled) {
        final BlockPos chest =
                this.gallery.server().computeOnServer(server -> fillChest(server.overworld()));
        this.arrive(CHEST_SITE, Items.DIAMOND_AXE, enabled);
        this.gallery.onServer(
                viewer -> {
                    viewer.gameMode.destroyBlock(chest);
                    requireDrops(viewer, CHEST_SITE, enabled);
                });
        this.finish(picture, CHEST_SITE, DROP_TICKS);
    }

    private void herd(final String picture, final boolean enabled) {
        this.gallery.onServer(viewer -> spawnHerd(viewer.level()));
        this.arrive(HERD_SITE, Items.DIAMOND_SWORD, enabled);
        this.gallery.onServer(
                viewer -> {
                    for (Cow cow : herdOf(viewer.level())) {
                        cow.hurtServer(
                                viewer.level(),
                                viewer.damageSources().playerAttack(viewer),
                                cow.getMaxHealth());
                    }
                    requireDrops(viewer, HERD_SITE, enabled);
                });
        this.finish(picture, HERD_SITE, DEATH_TICKS);
    }

    private void arrive(final GalleryView site, final Item held, final boolean enabled) {
        this.gallery.onServer(
                viewer -> {
                    clear(viewer.level(), site);
                    kit(held).equip(viewer);
                    site.place(viewer);
                });
        // film-setting: the pictures show what the player sees
        this.gallery.look(site, CameraType.FIRST_PERSON);
        this.gallery.settle();
        this.gallery.context().waitTicks(ITEM_NAME_TICKS);
        ClientGameTestCommands.clearChat(this.gallery.context());
        ClientGameTestCommands.runCommand(
                this.gallery.context(), "telekinesis " + (enabled ? "enable" : "disable"));
        ClientGameTestCommands.awaitChat(
                this.gallery.context(),
                "Your Telekinesis preference is now " + (enabled ? "enabled" : "disabled") + ".");
    }

    private void finish(final String picture, final GalleryView site, final int ticks) {
        this.gallery.context().waitTicks(ticks);
        this.gallery.requireViewer(site);
        this.gallery.capture(picture);
        this.gallery.onServer(viewer -> clear(viewer.level(), site));
    }

    private static void requireDrops(
            final ServerPlayer viewer, final GalleryView site, final boolean enabled) {
        final boolean onGround =
                !ClientGameTestScenes.droppedItems(viewer.level(), around(site)).isEmpty();
        ClientGameTestScenes.require(
                onGround != enabled,
                enabled ? "The drops must be in the inventory" : "The drops must be on the ground");
    }

    private static void clear(final ServerLevel level, final GalleryView site) {
        ClientGameTestScenes.droppedItems(level, around(site)).forEach(item -> item.discard());
        level.getEntitiesOfClass(ExperienceOrb.class, around(site)).forEach(orb -> orb.discard());
    }

    private static AABB around(final GalleryView site) {
        return AABB.ofSize(site.position(), SCENE_SIZE, SCENE_SIZE, SCENE_SIZE);
    }

    private static BlockPos ground(final ServerLevel level, final Vec3 near) {
        final BlockPos column = BlockPos.containing(near);
        return column.atY(
                ClientGameTestScenes.topY(
                        level,
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        column.getX(),
                        column.getZ()));
    }

    private static BlockPos fillChest(final ServerLevel level) {
        final BlockPos pos = ground(level, CHEST_SITE.at(CHEST_DISTANCE, 0.0D, 0.0D));
        level.setBlockAndUpdate(
                pos,
                Blocks.CHEST
                        .defaultBlockState()
                        .setValue(
                                ChestBlock.FACING,
                                Direction.fromYRot(CHEST_SITE.yaw()).getOpposite()));
        final Container chest = (Container) level.getBlockEntity(pos);
        final List<ItemStack> loot =
                List.of(
                        new ItemStack(Items.DIAMOND, 14),
                        new ItemStack(Items.EMERALD, 22),
                        new ItemStack(Items.GOLD_INGOT, 31),
                        new ItemStack(Items.IRON_INGOT, 48),
                        new ItemStack(Items.REDSTONE, 57),
                        new ItemStack(Items.LAPIS_LAZULI, 40),
                        new ItemStack(Items.ENDER_PEARL, 9),
                        new ItemStack(Items.GOLDEN_APPLE, 4),
                        new ItemStack(Items.OAK_LOG, 36),
                        new ItemStack(Items.COPPER_INGOT, 44),
                        new ItemStack(Items.AMETHYST_SHARD, 18),
                        new ItemStack(Items.BOOK, 11));
        for (int slot = 0; slot < loot.size(); slot++) {
            chest.setItem(slot, loot.get(slot));
        }
        return pos;
    }

    private static void spawnHerd(final ServerLevel level) {
        for (double[] spot : HERD) {
            final Vec3 at = HERD_SITE.at(spot[0], spot[1], 0.0D);
            final BlockPos feet = ground(level, at);
            final Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(at.x, feet.getY(), at.z, HERD_SITE.yaw() + (float) (spot[0] * 40.0D), 0.0F);
            cow.setNoAi(true);
            level.addFreshEntity(cow);
        }
    }

    private static List<Cow> herdOf(final ServerLevel level) {
        return level.getEntitiesOfClass(Cow.class, around(HERD_SITE), Cow::isNoAi);
    }

    private static GalleryKit kit(final Item held) {
        return GalleryKit.wearing(
                        Items.DIAMOND_HELMET,
                        Items.IRON_CHESTPLATE,
                        Items.IRON_LEGGINGS,
                        Items.DIAMOND_BOOTS)
                .hotbar(new ItemStack(held))
                .vitals(20.0F, 18, 8, 0.2F, 0.0F);
    }
}
