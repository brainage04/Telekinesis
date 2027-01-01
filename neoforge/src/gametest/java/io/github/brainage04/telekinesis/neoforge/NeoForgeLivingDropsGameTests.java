package io.github.brainage04.telekinesis.neoforge;

import io.github.brainage04.brainagelib.gametest.GameTestPlayer;
import io.github.brainage04.telekinesis.Telekinesis;
import io.github.brainage04.telekinesis.TelekinesisDropGameTests;
import io.github.brainage04.telekinesis.gametest.ServerGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

@EventBusSubscriber(modid = Telekinesis.MOD_ID)
public final class NeoForgeLivingDropsGameTests {
    private static final String EXTRA_DROP_TAG = "tk_extra_drop";

    private NeoForgeLivingDropsGameTests() {}

    @SubscribeEvent
    public static void addExtraDrop(final LivingDropsEvent event) {
        final LivingEntity entity = event.getEntity();
        if (entity.entityTags().contains(EXTRA_DROP_TAG)) {
            event.getDrops()
                    .add(
                            new ItemEntity(
                                    entity.level(),
                                    entity.getX(),
                                    entity.getY(),
                                    entity.getZ(),
                                    new ItemStack(Items.DIAMOND)));
        }
    }

    @ServerGameTest
    public static void livingDropsEventItemGoesToKillerOnce(final GameTestHelper helper) {
        try (GameTestPlayer killer =
                TelekinesisDropGameTests.enabledPlayer(
                        helper, "TkNeoDrops", new BlockPos(1, 1, 1))) {
            final Cow cow = TelekinesisDropGameTests.dyingCow(helper);
            cow.addTag(EXTRA_DROP_TAG);

            TelekinesisDropGameTests.attack(killer.player(), cow);

            TelekinesisDropGameTests.checkCount(killer.player(), Items.DIAMOND, 1);
            TelekinesisDropGameTests.checkNothingDropped(helper);
        }
        helper.succeed();
    }
}
