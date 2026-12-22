package io.github.brainage04.telekinesis.neoforge;

import io.github.brainage04.telekinesis.Telekinesis;
import io.github.brainage04.telekinesis.TelekinesisDropGameTests;
import io.github.brainage04.telekinesis.TelekinesisSettingsGameTests;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Each function needs a matching {@code data/<mod_id>/test_instance/<name>.json} in this source
 * set's resources.
 */
@EventBusSubscriber(modid = Telekinesis.MOD_ID)
public final class NeoForgeServerGameTests {
    private NeoForgeServerGameTests() {}

    @SubscribeEvent
    public static void registerTestFunctions(final RegisterEvent event) {
        register(
                event,
                "block_drops_and_experience_go_to_the_breaker",
                TelekinesisDropGameTests::blockDropsAndExperienceGoToTheBreaker);
        register(
                event,
                "overflow_lands_at_the_breakers_feet",
                TelekinesisDropGameTests::overflowLandsAtTheBreakersFeet);
        register(
                event,
                "either_setting_off_leaves_drops_in_the_world",
                TelekinesisDropGameTests::eitherSettingOffLeavesDropsInTheWorld);
        register(
                event,
                "kill_loot_and_experience_go_to_the_killer",
                TelekinesisDropGameTests::killLootAndExperienceGoToTheKiller);
        register(
                event,
                "nested_drops_and_later_drops_are_kept_apart",
                TelekinesisDropGameTests::nestedDropsAndLaterDropsAreKeptApart);
        register(
                event,
                "tnt_pays_only_a_living_owner",
                TelekinesisDropGameTests::tntPaysOnlyALivingOwner);
        register(
                event,
                "anchor_blast_pays_the_player_who_used_it",
                TelekinesisDropGameTests::anchorBlastPaysThePlayerWhoUsedIt);
        register(
                event,
                "dragon_experience_goes_to_the_killer",
                TelekinesisDropGameTests::dragonExperienceGoesToTheKiller);
        register(
                event,
                "leaves_pay_the_last_player_to_cut_the_tree",
                TelekinesisDropGameTests::leavesPayTheLastPlayerToCutTheTree);
        register(
                event,
                "personal_commands_change_only_the_players_preference",
                TelekinesisSettingsGameTests::personalCommandsChangeOnlyThePlayersPreference);
        register(
                event,
                "operator_commands_change_and_reload_the_server_setting",
                TelekinesisSettingsGameTests::operatorCommandsChangeAndReloadTheServerSetting);
        register(
                event,
                "preferences_survive_restarts_and_unreadable_edits",
                TelekinesisSettingsGameTests::preferencesSurviveRestartsAndUnreadableEdits);
        register(
                event,
                "living_drops_event_item_goes_to_killer_once",
                NeoForgeLivingDropsGameTests::livingDropsEventItemGoesToKillerOnce);
    }

    private static void register(
            final RegisterEvent event, final String path, final Consumer<GameTestHelper> function) {
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                Identifier.fromNamespaceAndPath(Telekinesis.MOD_ID, path),
                () -> function);
    }
}
