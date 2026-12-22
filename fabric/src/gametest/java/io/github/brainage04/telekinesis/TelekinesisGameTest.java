package io.github.brainage04.telekinesis;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class TelekinesisGameTest {
    @GameTest
    public void blockDropsAndExperienceGoToTheBreaker(final GameTestHelper helper) {
        TelekinesisDropGameTests.blockDropsAndExperienceGoToTheBreaker(helper);
    }

    @GameTest
    public void overflowLandsAtTheBreakersFeet(final GameTestHelper helper) {
        TelekinesisDropGameTests.overflowLandsAtTheBreakersFeet(helper);
    }

    @GameTest
    public void eitherSettingOffLeavesDropsInTheWorld(final GameTestHelper helper) {
        TelekinesisDropGameTests.eitherSettingOffLeavesDropsInTheWorld(helper);
    }

    @GameTest
    public void killLootAndExperienceGoToTheKiller(final GameTestHelper helper) {
        TelekinesisDropGameTests.killLootAndExperienceGoToTheKiller(helper);
    }

    @GameTest
    public void nestedDropsAndLaterDropsAreKeptApart(final GameTestHelper helper) {
        TelekinesisDropGameTests.nestedDropsAndLaterDropsAreKeptApart(helper);
    }

    @GameTest(padding = 16)
    public void tntPaysOnlyALivingOwner(final GameTestHelper helper) {
        TelekinesisDropGameTests.tntPaysOnlyALivingOwner(helper);
    }

    @GameTest(padding = 16)
    public void anchorBlastPaysThePlayerWhoUsedIt(final GameTestHelper helper) {
        TelekinesisDropGameTests.anchorBlastPaysThePlayerWhoUsedIt(helper);
    }

    @GameTest(maxTicks = 300, padding = 16)
    public void dragonExperienceGoesToTheKiller(final GameTestHelper helper) {
        TelekinesisDropGameTests.dragonExperienceGoesToTheKiller(helper);
    }

    @GameTest
    public void leavesPayTheLastPlayerToCutTheTree(final GameTestHelper helper) {
        TelekinesisDropGameTests.leavesPayTheLastPlayerToCutTheTree(helper);
    }

    @GameTest
    public void personalCommandsChangeOnlyThePlayersPreference(final GameTestHelper helper) {
        TelekinesisSettingsGameTests.personalCommandsChangeOnlyThePlayersPreference(helper);
    }

    @GameTest
    public void operatorCommandsChangeAndReloadTheServerSetting(final GameTestHelper helper) {
        TelekinesisSettingsGameTests.operatorCommandsChangeAndReloadTheServerSetting(helper);
    }

    @GameTest
    public void preferencesSurviveRestartsAndUnreadableEdits(final GameTestHelper helper) {
        TelekinesisSettingsGameTests.preferencesSurviveRestartsAndUnreadableEdits(helper);
    }
}
