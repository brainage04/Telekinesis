package io.github.brainage04.telekinesis;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public class TelekinesisGameTest {

    @GameTest
    public void minedBlockDropGoesDirectlyToInventory(final GameTestHelper context) {
        TelekinesisGameTests.minedBlockDropGoesDirectlyToInventory(context);
    }

    @GameTest
    public void blockExperienceGoesDirectlyToPlayer(final GameTestHelper context) {
        TelekinesisGameTests.blockExperienceGoesDirectlyToPlayer(context);
    }

    @GameTest
    public void randomLootResultGoesDirectlyToInventory(final GameTestHelper context) {
        TelekinesisGameTests.randomLootResultGoesDirectlyToInventory(context);
    }

    @GameTest
    public void multipleUniqueContainerDropsGoDirectlyToInventory(final GameTestHelper context) {
        TelekinesisGameTests.multipleUniqueContainerDropsGoDirectlyToInventory(context);
    }

    @GameTest
    public void fullInventoryDropsRemainderAtPlayerFeet(final GameTestHelper context) {
        TelekinesisGameTests.fullInventoryDropsRemainderAtPlayerFeet(context);
    }

    @GameTest
    public void disabledServerConfigLeavesDropInWorld(final GameTestHelper context) {
        TelekinesisGameTests.disabledServerConfigLeavesDropInWorld(context);
    }

    @GameTest
    public void disabledPlayerPreferenceLeavesDropInWorld(final GameTestHelper context) {
        TelekinesisGameTests.disabledPlayerPreferenceLeavesDropInWorld(context);
    }

    @GameTest
    public void personalCommandsAndOperatorPermissions(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.personalCommandsAndOperatorPermissions(context);
    }

    @GameTest
    public void operatorCommandsSaveAndReload(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.operatorCommandsSaveAndReload(context);
    }

    @GameTest
    public void partialInventoryConservesOverflow(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.partialInventoryConservesOverflow(context);
    }

    @GameTest
    public void silkTouchPreservesLootAndSuppressesExperience(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.silkTouchPreservesLootAndSuppressesExperience(context);
    }

    @GameTest
    public void experienceRepairsMendingBeforeAwardingPoints(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.experienceRepairsMendingBeforeAwardingPoints(context);
    }

    @GameTest
    public void unrelatedSpawnsRemainInWorldAfterBreak(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.unrelatedSpawnsRemainInWorldAfterBreak(context);
    }

    @GameTest
    public void nestedBreaksRestoreOuterPlayer(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.nestedBreaksRestoreOuterPlayer(context);
    }

    @GameTest
    public void preferencesSurviveServerLifecycle(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.preferencesSurviveServerLifecycle(context);
    }

    @GameTest
    public void unreadablePreferencesAreNotOverwritten(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.unreadablePreferencesAreNotOverwritten(context);
    }

    @GameTest
    public void preferencesFromPreviousVersionLoad(final GameTestHelper context) {
        TelekinesisBehaviorGameTests.preferencesFromPreviousVersionLoad(context);
    }

    @GameTest
    public void meleeKillSendsLootEquipmentAndExperienceToKiller(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.meleeKillSendsLootEquipmentAndExperienceToKiller(
                context);
    }

    @GameTest(maxTicks = 100)
    public void projectileKillSendsLootToShooter(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.projectileKillSendsLootToShooter(context);
    }

    @GameTest
    public void lootingAppliesToCapturedLoot(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.lootingAppliesToCapturedLoot(context);
    }

    @GameTest
    public void fullInventoryDropsKillLootAtKillerFeet(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.fullInventoryDropsKillLootAtKillerFeet(context);
    }

    @GameTest(maxTicks = 100, padding = 16)
    public void tntLitByPlayerSendsBlockDropsToPlayer(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.tntLitByPlayerSendsBlockDropsToPlayer(context);
    }

    @GameTest(maxTicks = 100, padding = 16)
    public void explosionWithoutPlayerLeavesDropsInWorld(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.explosionWithoutPlayerLeavesDropsInWorld(context);
    }

    @GameTest
    public void mobDeathWithoutPlayerLeavesDropsInWorld(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.mobDeathWithoutPlayerLeavesDropsInWorld(context);
    }

    @GameTest
    public void anotherPlayersKillGoesToThatPlayer(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.anotherPlayersKillGoesToThatPlayer(context);
    }

    @GameTest(maxTicks = 100, padding = 16)
    public void deadTntOwnerLeavesDropsInWorld(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.deadTntOwnerLeavesDropsInWorld(context);
    }

    @GameTest
    public void deadKillerLeavesKillLootInWorld(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.deadKillerLeavesKillLootInWorld(context);
    }

    @GameTest(maxTicks = 200)
    public void expiredKillCreditLeavesKillLootInWorld(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.expiredKillCreditLeavesKillLootInWorld(context);
    }

    @GameTest
    public void killCreditedAfterThePlayersHitGoesToKiller(final GameTestHelper context) {
        TelekinesisEntityAndCreditGameTests.killCreditedAfterThePlayersHitGoesToKiller(context);
    }

    @GameTest
    public void killCreditedOnlyByTheLastHurtRecordGoesToKiller(final GameTestHelper context) {
        TelekinesisEntityAndCreditGameTests.killCreditedOnlyByTheLastHurtRecordGoesToKiller(
                context);
    }

    @GameTest
    public void armorStandBrokenByPlayerSendsStandAndEquipment(final GameTestHelper context) {
        TelekinesisEntityAndCreditGameTests.armorStandBrokenByPlayerSendsStandAndEquipment(context);
    }

    @GameTest
    public void itemFramesBrokenByPlayerSendFramesAndContents(final GameTestHelper context) {
        TelekinesisEntityAndCreditGameTests.itemFramesBrokenByPlayerSendFramesAndContents(context);
    }

    @GameTest
    public void paintingBrokenByPlayerSendsThePainting(final GameTestHelper context) {
        TelekinesisEntityAndCreditGameTests.paintingBrokenByPlayerSendsThePainting(context);
    }

    @GameTest
    public void cushionBrokenByPlayerSendsTheCushion(final GameTestHelper context) {
        TelekinesisEntityAndCreditGameTests.cushionBrokenByPlayerSendsTheCushion(context);
    }

    @GameTest
    public void brokenEntityWithTheSettingOffStaysInTheWorld(final GameTestHelper context) {
        TelekinesisEntityAndCreditGameTests.brokenEntityWithTheSettingOffStaysInTheWorld(context);
    }

    @GameTest
    public void playerDeathInsideAnotherScopeStaysInWorld(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.playerDeathInsideAnotherScopeStaysInWorld(context);
    }

    @GameTest(maxTicks = 300, padding = 16)
    public void dragonDeathExperienceGoesToKiller(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.dragonDeathExperienceGoesToKiller(context);
    }

    @GameTest
    public void tamedWolfKillGoesToOwner(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.tamedWolfKillGoesToOwner(context);
    }

    @GameTest(maxTicks = 60)
    public void harmingPotionKillGoesToThrower(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.harmingPotionKillGoesToThrower(context);
    }

    @GameTest(maxTicks = 150, padding = 16)
    public void chainedTntCreditsPlayerWhoLitTheFirst(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.chainedTntCreditsPlayerWhoLitTheFirst(context);
    }

    @GameTest
    public void killedPlayersDropsStayInWorld(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.killedPlayersDropsStayInWorld(context);
    }

    @GameTest
    public void commandItemsAreNotCaptured(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.commandItemsAreNotCaptured(context);
    }

    @GameTest
    public void decayedLeafOfAFelledTreePaysTheFeller(final GameTestHelper context) {
        TelekinesisLeafAndCreditGameTests.decayedLeafOfAFelledTreePaysTheFeller(context);
    }

    @GameTest
    public void lastFellerWithTelekinesisOffKeepsTheirLeaves(final GameTestHelper context) {
        TelekinesisLeafAndCreditGameTests.lastFellerWithTelekinesisOffKeepsTheirLeaves(context);
    }

    @GameTest(maxTicks = 100)
    public void respawnAnchorBlastPaysThePlayerWhoUsedIt(final GameTestHelper context) {
        TelekinesisLeafAndCreditGameTests.respawnAnchorBlastPaysThePlayerWhoUsedIt(context);
    }

    @GameTest(maxTicks = 100, padding = 16)
    public void netherBedExplosionSendsBlockDropsToUser(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.netherBedExplosionSendsBlockDropsToUser(context);
    }

    @GameTest(maxTicks = 100, padding = 16)
    public void overworldRespawnAnchorExplosionSendsBlockDropsToUser(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.overworldRespawnAnchorExplosionSendsBlockDropsToUser(
                context);
    }

    @GameTest(maxTicks = 100, padding = 16)
    public void bedExplosionIsCreditedToThePlayerWhoUsedIt(final GameTestHelper context) {
        TelekinesisKillAndExplosionGameTests.bedExplosionIsCreditedToThePlayerWhoUsedIt(context);
    }

    @GameTest
    public void killCreditedToAMobStaysInTheWorld(final GameTestHelper context) {
        TelekinesisEntityAndCreditGameTests.killCreditedToAMobStaysInTheWorld(context);
    }

    @GameTest
    public void boatsBrokenByPlayerSendBoatAndContents(final GameTestHelper context) {
        TelekinesisVehicleGameTests.boatsBrokenByPlayerSendBoatAndContents(context);
    }

    @GameTest
    public void minecartsBrokenByPlayerSendCartAndContents(final GameTestHelper context) {
        TelekinesisVehicleGameTests.minecartsBrokenByPlayerSendCartAndContents(context);
    }

    @GameTest
    public void vehicleBrokenWithTheSettingOffStaysInTheWorld(final GameTestHelper context) {
        TelekinesisVehicleGameTests.vehicleBrokenWithTheSettingOffStaysInTheWorld(context);
    }

    @GameTest
    public void creativeBreakOfVehicleStaysInTheWorld(final GameTestHelper context) {
        TelekinesisVehicleGameTests.creativeBreakOfVehicleStaysInTheWorld(context);
    }

    @GameTest
    public void vehicleBrokenWithoutAPlayerStaysInTheWorld(final GameTestHelper context) {
        TelekinesisVehicleGameTests.vehicleBrokenWithoutAPlayerStaysInTheWorld(context);
    }
}
