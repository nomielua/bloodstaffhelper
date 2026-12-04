package ru.bloodstaff.client.staff;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class StaffWorkspaceTest {
    @TempDir Path directory;
    private static StaffActionParser.Action report(String actor,String id) {
        return StaffActionParser.parse("BLOODSTONE > "+actor+" обработал жалобу #"+id+" как ложную и заблокировал отправку жалоб автору(ам) на 59 м.",actor).orElseThrow();
    }
    @Test void processedFalseReportsRequireTheActualLocalActorAndNeverCountArchiveAlone() {
        String line="[22:26:46] BLOODSTONE > HirePPP обработал жалобу #28569 как ложную и заблокировал отправку жалоб автору(ам) на 59 м.";
        assertTrue(StaffActionParser.parse(line,"nomielua").isEmpty());
        var own=StaffActionParser.parse(line,"hireppp").orElseThrow();
        assertEquals("28569",own.id());assertEquals("",own.target());
        String archive="BLOODSTONE > Жалоба #28569 отправлена в архив.";
        assertTrue(StaffActionParser.parse(archive,"HirePPP").isEmpty());
        assertEquals("28569",StaffActionParser.archivedReportId(archive).orElseThrow());
        assertTrue(StaffActionParser.parse("<BadGuy> "+line,"HirePPP").isEmpty());
        assertTrue(StaffActionParser.archivedReportId("BadGuy > "+archive).isEmpty());
    }
    @Test void falseAndNormalReportFormatsDeduplicateAcrossRestarts() {
        var counters=new StaffCounterStore();counters.initialize(directory);
        assertTrue(counters.accept("me@a",report("me","28569"),1));
        assertFalse(counters.accept("me@a",StaffActionParser.parse("BLOODSTONE » me закрыл жалобу #28569 на Target с вердиктом: Ложно.","me").orElseThrow(),20_000));
        counters.flush();var reloaded=new StaffCounterStore();reloaded.initialize(directory);
        assertFalse(reloaded.accept("me@a",report("me","28569"),30_000));
        assertEquals(1,reloaded.snapshot("me@a").reports);assertEquals(0,reloaded.snapshot("other@a").reports);reloaded.flush();
    }
    @Test void journalArchiveRequiresRecentOwnReportAndDoesNotCreateHistory() {
        var journal=new StaffJournalStore();
        assertFalse(journal.archive("me@a","1","archive",1));
        journal.record("me@a",report("me","1"),"original",1000);
        assertFalse(journal.archive("other@a","1","archive",2000));
        assertFalse(journal.archive("me@a","1","archive",32_000));
        assertTrue(journal.archive("me@a","1","archive",2000));
        assertEquals(1,journal.search("me@a","",0,Long.MAX_VALUE).size());
        assertEquals("archive",journal.search("me@a","",0,Long.MAX_VALUE).getFirst().archiveConfirmation());
    }
    @Test void journalSearchAndRevocationPreserveBothConfirmedEventsAndScope() {
        var journal=new StaffJournalStore();journal.initialize(directory);
        String original="LibertyBans » me заглушил Target на 1 час по причине flood · #12";
        var action=StaffActionParser.parse(original,"me").orElseThrow();journal.record("me@a",action,original,1000);
        assertEquals(1,journal.search("me@a","FLOOD",1000,1001).size());
        assertEquals(0,journal.search("me@a","",1001,Long.MAX_VALUE).size());
        var revoke=StaffActionParser.parseRevocation("LibertyBans » Other снял мут с Target · #12").orElseThrow();
        assertFalse(journal.revoke("other@a",revoke,2000));assertTrue(journal.revoke("me@a",revoke,2000));
        assertTrue(journal.latestActive("me@a","Target",StaffActionParser.Kind.MUTE).isEmpty());
        var entry=journal.search("me@a","Target",0,Long.MAX_VALUE).getFirst();
        assertEquals(original,entry.confirmation());assertEquals("Other",entry.revokedBy());assertTrue(entry.revoked());
        assertFalse(journal.revoke("me@a",revoke,3000));journal.flush();
        var loaded=new StaffJournalStore();loaded.initialize(directory);assertTrue(loaded.search("me@a","",0,Long.MAX_VALUE).getFirst().revoked());loaded.flush();
    }
    @Test void commandOrPlayerChatCannotRevokeJournal() {
        for(String text:List.of("/unban Target","<me> LibertyBans » me разбанил Target","[VIP] me: me снял голосовой мут с игрока Target"))
            assertTrue(StaffActionParser.parseRevocation(text).isEmpty());
    }
    @Test void screenshotsMustStayInsideScreenshotsFolderAndHavePngSignature() throws Exception {
        var journal=new StaffJournalStore();var entry=journal.record("me@a",report("me","1"),"original",1000).orElseThrow();
        Path game=directory.resolve("game");Files.createDirectories(game.resolve("screenshots"));
        Path png=game.resolve("screenshots/test.png");Files.write(png,new byte[]{(byte)0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a});
        assertTrue(journal.attach("me@a",entry.key(),game,png));
        var attached=journal.byKey("me@a",entry.key()).orElseThrow();assertEquals(png.toAbsolutePath(),journal.screenshot(game,attached));
        Path outside=directory.resolve("outside.png");Files.copy(png,outside);
        assertThrows(java.io.IOException.class,()->journal.attach("me@a",entry.key(),game,outside));
        Files.writeString(png,"not a PNG");assertThrows(java.io.IOException.class,()->journal.screenshot(game,attached));
    }
    @Test void shiftCountsWorkSpectatorAndBreakSeparatelyAndIgnoresOfflineTime() {
        var shift=new StaffShiftClock();assertTrue(shift.start("me@a",0,1000));
        shift.tick("me@a",true,false,0);shift.tick("me@a",true,true,1000);
        shift.pause(true,2000);shift.tick("me@a",true,true,3000);shift.pause(false,4000);
        shift.tick("me@a",true,false,5000);shift.disconnect(6000);
        shift.tick("me@a",true,false,60_000);shift.tick("me@a",true,false,61_000);
        shift.accept("other@a",report("other","1"));shift.accept("me@a",report("me","2"));
        var done=shift.finish(61_000,70_000);
        assertEquals(5000,done.workMillis());assertEquals(2000,done.spectatorMillis());assertEquals(2000,done.breakMillis());assertEquals(1,done.reports());assertFalse(shift.active());
    }
    @Test void shiftDoesNotCountTimeOnAnotherServerOrInventWorkDuringLongSuspension() {
        var s=new StaffShiftClock();s.start("me@a",0,1000);s.tick("me@a",true,true,0);s.tick("me@b",true,true,1000);s.tick("me@b",true,true,20_000);
        assertEquals(1000,s.snapshot().workMillis());s.tick("me@a",true,false,30_000);s.tick("me@a",true,false,90_000);assertEquals(6000,s.snapshot().workMillis());
    }
    @Test void returnsOnlyTrackVisibleTransitionsAfterInitialListAndSameWorld() {
        var p=new StaffPlayerTracker();Object world=new Object();assertTrue(p.watch("me@a","Target"));
        assertTrue(p.updateVisible("me@a",world,List.of("Target")).isEmpty());
        assertTrue(p.updateVisible("me@a",world,List.of()).isEmpty());
        assertEquals(List.of("Target"),p.updateVisible("me@a",world,List.of("TARGET")));
        assertTrue(p.updateVisible("me@a",new Object(),List.of("Target")).isEmpty());
        assertTrue(p.updateVisible("other@a",world,List.of("Target")).isEmpty());
    }
    @Test void remindersAreOneShotScopedAndSurviveRestart() {
        var p=new StaffPlayerTracker();p.initialize(directory);assertTrue(p.remind("me@a","Target","Check again",1000));p.flush();
        var loaded=new StaffPlayerTracker();loaded.initialize(directory);
        assertTrue(loaded.due("other@a",2000).isEmpty());assertTrue(loaded.due("me@a",999).isEmpty());
        assertEquals(1,loaded.due("me@a",1000).size());assertTrue(loaded.due("me@a",2000).isEmpty());loaded.flush();
    }
    @Test void observationTotalsStayAttachedToOriginalServerAcrossVisibleListUpdates() {
        var p=new StaffPlayerTracker();p.observe("me@a","Target",0,1000);p.observe("me@a","Target",1000,2000);
        p.updateVisible("me@b",new Object(),List.of("Next"));p.observe("me@b","Next",2000,3000);p.disconnect(3000,4000);
        assertEquals(2000,p.observations("me@a").getFirst().millis());assertEquals("Target",p.observations("me@a").getFirst().nickname());
        assertEquals(1000,p.observations("me@b").getFirst().millis());
    }
}
