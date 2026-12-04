package ru.bloodstaff.client.staff;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import java.nio.file.Path;
import ru.bloodstaff.client.config.SanctionSettings;
import static org.junit.jupiter.api.Assertions.*;

class StaffModerationTrackerTest {
    private static final String SCOPE = "own-account@bloodstone.gg";
    private static final String LOCAL = "nomielua";
    private final StaffModerationTracker tracker = new StaffModerationTracker();
    private final SanctionSettings settings = new SanctionSettings();
    @TempDir Path directory;
    private void sent(String command) { tracker.sent(SCOPE, LOCAL, command, settings, 100); }
    private Optional<StaffActionParser.Action> accept(String text) { return tracker.accept(SCOPE, LOCAL, text, 200); }
    private static String report(int id) { return "[16:53:36] BLOODSTONE » Жалоба #" + id + " завершена и\nотправлена в архив как верная."; }
    private static String mute(String nick) { return "[16:51:06] LibertyBans » \uE001" + nick + " заглушён на Бесконечное по причине No reason stated."; }

    @ParameterizedTest @CsvSource({"ban,BAN", "tempban,BAN", "mute,MUTE", "tempmute,MUTE", "vmute,VOICE_MUTE", "voicemute,VOICE_MUTE"})
    void screenshotFormatsConfirmOnlyMatchingSentCommand(String command, String kind) {
        sent("/" + command + " maser1234 1m test");
        String line = switch (kind) {
            case "BAN" -> "LibertyBans » maser1234 заблокирован на 2 недель по причине test.";
            case "MUTE" -> mute("maser1234");
            default -> "[16:54:26] Игроку \uE001maser1234 запрещено говорить. Срок: 1 мин. | Причина: Причина не указана";
        };
        assertEquals(StaffActionParser.Kind.valueOf(kind), accept(line).orElseThrow().kind());
        assertTrue(accept(line).isEmpty());
    }
    @ParameterizedTest @ValueSource(strings={
        "LibertyBans » Eleq9nt заблокирован на 2 недель по причине Тотем куплен минимум.",
        "LibertyBans » maser1234 заглушён на Бесконечное по причине No reason stated.",
        "Игроку maser1234 запрещено говорить. Срок: 1 мин. | Причина: Причина не указана",
        "BLOODSTONE » Жалоба #28810 завершена и отправлена в архив как верная.",
        "BLOODSTONE » OtherStaff закрыл жалобу #28810 на Target с вердиктом: Верно.",
        "LibertyBans » nomielua забанил Target на 1d по причине test"})
    void noCommandMeansNoPersonalCreditEvenForLocalNamedBroadcast(String message) { assertTrue(accept(message).isEmpty()); }

    @Test void sentCommandIsNotACompletedAction() {
        sent("/ban Target 1d test");
        assertTrue(accept("BLOODSTONE » Команда отправлена.").isEmpty());
        assertTrue(accept("LibertyBans » Target заблокирован на 1d по причине test.").isPresent());
    }
    @Test void otherKindAndOtherTargetCannotConsumeOwnIntent() {
        sent("/mute Target 1m test");
        assertTrue(accept(mute("OtherPlayer")).isEmpty());
        assertTrue(accept("LibertyBans » Target заблокирован на 1d по причине test").isEmpty());
        assertEquals("Target", accept(mute("Target")).orElseThrow().target());
    }
    @Test void explicitlyForeignActorInvalidatesConflictingIntent() {
        sent("/mute Target 1m test");
        assertTrue(accept("LibertyBans » OtherStaff заглушил Target на 1m по причине test").isEmpty());
        assertTrue(accept(mute("Target")).isEmpty());
    }
    @ParameterizedTest @ValueSource(strings={"close", "accept", "reject", "complete", "finish", "resolve", "valid", "invalid"})
    void reportRequiresOwnTerminalCommandAndExactReportId(String verb) {
        sent("/reports " + verb + " 28810");
        assertTrue(accept(report(28817)).isEmpty());
        var action = accept(report(28810)).orElseThrow();
        assertEquals(StaffActionParser.Kind.REPORT, action.kind());
        assertEquals("28810", action.id());
        assertTrue(accept(report(28810)).isEmpty());
    }
    @ParameterizedTest @ValueSource(strings={"/reports 28810", "/reports info 28810", "/reports view 28810", "/report claim 28810", "/report Target test", "/reports close 1 28810"})
    void openingClaimingOrAmbiguousCommandsCannotClaimSomebodyElsesClosure(String command) {
        sent(command); assertTrue(accept(report(28810)).isEmpty());
    }
    @Test void reportCounterDeduplicatesDifferentConfirmationsAndRestart() {
        var store = new StaffCounterStore(); store.initialize(directory);
        sent("/reports close 28810");
        var first = accept("BLOODSTONE » nomielua обработал жалобу #28810 как ложную").orElseThrow();
        assertTrue(store.accept(SCOPE, first, 200));
        assertTrue(accept("BLOODSTONE » Жалоба #28810 отправлена в архив.").isEmpty());
        tracker.sent(SCOPE, LOCAL, "/reports close 28810", settings, 500);
        var repeated = tracker.accept(SCOPE, LOCAL, report(28810), 600).orElseThrow();
        assertFalse(store.accept(SCOPE, repeated, 600));store.flush();
        var restored = new StaffCounterStore();restored.initialize(directory);
        assertEquals(1, restored.snapshot(SCOPE).reports);
        assertFalse(restored.accept(SCOPE, repeated, 30_000));
    }
    @Test void timeoutDisconnectAccountServerAndClockRollbackDiscardIntent() {
        sent("/mute Target 1m test");
        assertTrue(tracker.accept(SCOPE, LOCAL, mute("Target"), 30_101).isEmpty());
        sent("/mute Target 1m test");
        assertTrue(tracker.accept("other-server", LOCAL, mute("Target"), 200).isEmpty());
        assertTrue(tracker.accept(SCOPE, "OtherAccount", mute("Target"), 200).isEmpty());
        tracker.clear();assertTrue(accept(mute("Target")).isEmpty());
        sent("/mute Target 1m test");
        assertTrue(tracker.accept(SCOPE, LOCAL, mute("Target"), 99).isEmpty());
    }
    @ParameterizedTest @ValueSource(strings={"LibertyBans » У вас нет прав.", "У вас недостаточно прав для выполнения этой команды.", "LibertyBans » Игрок Target не найден."})
    void serverErrorCannotLeaveAnIntentThatClaimsALaterForeignSuccess(String error) {
        sent("/mute Target 1m test");assertTrue(accept(error).isEmpty());assertTrue(accept(mute("Target")).isEmpty());
    }
    @Test void chatQuotesCannotCountAndConfiguredTemplatesStillWork() {
        settings.commands.put("VOICE_MUTE", "/customvoice %nick% %duration% %reason%");
        sent("/customvoice Target 1m test");
        assertTrue(accept("[VIP] Player » Игроку Target запрещено говорить. Срок: 1 мин.").isEmpty());
        assertEquals(StaffActionParser.Kind.VOICE_MUTE, accept("Игроку Target запрещено говорить. Срок: 1 мин.").orElseThrow().kind());
    }
    @Test void namespacedCommandsSilentFlagAndAlternateBroadcastDoNotDoubleCount() {
        sent("/libertybans:mute -s Target 1m test");
        assertTrue(accept(mute("Target")).isPresent());
        assertTrue(accept("LibertyBans » nomielua заглушил Target на 1m по причине test").isEmpty());
    }
    @Test void separateConfirmedCommandsCanCountIdenticalSuccessTextsWithinTenSeconds() {
        var store=new StaffCounterStore();
        tracker.sent(SCOPE,LOCAL,"/mute Target 1m test",settings,100);
        var first=tracker.accept(SCOPE,LOCAL,mute("Target"),200).orElseThrow();
        assertTrue(store.accept(SCOPE,first,200));
        assertTrue(tracker.accept(SCOPE,LOCAL,mute("Target"),201).isEmpty());
        tracker.sent(SCOPE,LOCAL,"/mute Target 1m test",settings,300);
        var second=tracker.accept(SCOPE,LOCAL,mute("Target"),400).orElseThrow();
        assertNotEquals(first.fingerprint(),second.fingerprint());
        assertTrue(store.accept(SCOPE,second,400));assertEquals(2,store.snapshot(SCOPE).mutes);
    }
    @ParameterizedTest @ValueSource(strings={"Неизвестная или неполная команда. См. ниже, чтобы найти ошибку", "Unknown or incomplete command, see below for error", "LibertyBans » У вас нету права на эту команду", "LibertyBans » Target уже заглушён.", "У игрока Target уже есть голосовой мут.", "Некорректный срок. Примеры: 30м, 2ч.", "Операцию не удалось подтвердить.", "Подождите перед следующей командой модерации."})
    void actualPluginRefusalsClearPendingCommands(String failure) {
        sent("/mute Target 1m test");assertTrue(accept(failure).isEmpty());assertTrue(accept(mute("Target")).isEmpty());
    }
}
