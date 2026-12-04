package ru.bloodstaff.client.staff;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.bloodstaff.client.config.SanctionSettings;
import static org.junit.jupiter.api.Assertions.*;

class SanctionTest {
    @TempDir Path directory;
    private static SanctionSettings configured(){var s=new SanctionSettings();s.commands.put("BAN","/ban %nick% %duration% %reason%");s.removals.put("BAN","/unban %nick%");return s;}
    private static SanctionCommand.Draft draft(String duration){return new SanctionCommand.Draft("test",StaffActionParser.Kind.BAN,"Target",duration,"Configured reason");}
    private static SanctionCommand.Prepared prepared(){return SanctionCommand.prepare(draft("2ч 30м"),configured());}
    @Test void noRulesCommandsOrModulesAreEnabledByDefault() {
        var s=new SanctionSettings();s.sanitize();
        assertFalse(s.enabled||s.quickSanction||s.previewBan||s.previewMute||s.previewVoiceMute||s.duplicateGuard||s.commandResults);
        assertTrue(s.commands.isEmpty());assertTrue(s.removals.isEmpty());assertTrue(s.reasons.isEmpty());assertEquals("",s.permanentToken);
        assertThrows(IllegalArgumentException.class,()->SanctionCommand.prepare(draft("2h"),s));
        assertTrue(SanctionCommand.match("/ban Target 2h reason",s).isEmpty());
    }
    @Test void humanDurationsAreExactAndDoNotGuessUnits() {
        assertEquals(9000,SanctionDuration.parse("2ч30м").seconds());assertEquals(9000,SanctionDuration.parse("2Ч 30М").seconds());
        assertEquals(259200,SanctionDuration.parse("3д").seconds());assertEquals(604861,SanctionDuration.parse("1w 1m 1s").seconds());
        var value=SanctionDuration.parse("2ч 30м");
        assertEquals("2h30m",value.format("COMPACT",""));assertEquals("9000",value.format("SECONDS",""));
        assertEquals("9000s",value.format("SECONDS_SUFFIX",""));assertEquals("150",value.format("MINUTES",""));
        assertEquals(Instant.parse("2026-10-24T12:30:00Z"),value.endAt(Instant.parse("2026-10-24T10:00:00Z")));
        assertEquals(value,SanctionDuration.fromCommand("150","MINUTES",""));assertEquals(value,SanctionDuration.fromCommand("9000","SECONDS",""));
        assertThrows(IllegalArgumentException.class,()->SanctionDuration.parse("1s").format("MINUTES",""));
    }
    @Test void malformedZeroAmbiguousAndOverflowingDurationsAreRejected() {
        for(String value:List.of("","0s","3","-2h","2.5h","1h 2ч","1d garbage","garbage1h","1h/ban X","1h\n2m","999999999999999999999d","3651d","999999999999w","1x","1h\u202e"))
            assertThrows(IllegalArgumentException.class,()->SanctionDuration.parse(value),value);
        assertEquals(SanctionDuration.MAX_SECONDS,SanctionDuration.parse("3650d").seconds());
        assertThrows(IllegalArgumentException.class,()->SanctionDuration.fromCommand("999999999999","MINUTES",""));
    }
    @Test void permanentRequiresAnExplicitServerTokenAndHasNoInventedEndTime() {
        var duration=SanctionDuration.parse("навсегда");assertTrue(duration.permanent());assertNull(duration.endAt(Instant.now()));
        assertThrows(IllegalArgumentException.class,()->duration.format("COMPACT",""));assertEquals("-1",duration.format("COMPACT","-1"));
        assertTrue(SanctionDuration.fromCommand("-1","SECONDS","-1").permanent());
        var settings=configured();assertThrows(IllegalArgumentException.class,()->SanctionCommand.prepare(draft("perm"),settings));
        settings.permanentToken="permanent";assertEquals("/ban Target permanent Configured reason",SanctionCommand.prepare(draft("perm"),settings).command());
    }
    @Test void templatesAreExplicitAndExpandedOnceWithSafeFields() {
        var p=prepared();assertEquals("/ban Target 2h30m Configured reason",p.command());assertEquals(9000,p.duration().seconds());
        assertEquals(p,SanctionCommand.match(p.command(),configured()).orElseThrow());
        var s=configured();s.commands.put("BAN","/custom %reason% %nick%");
        var tricky=new SanctionCommand.Draft("t",StaffActionParser.Kind.BAN,"Target","","literal %nick% $1 \\name");
        assertEquals("/custom literal %nick% $1 \\name Target",SanctionCommand.prepare(tricky,s).command());
        assertNull(SanctionCommand.prepare(tricky,s).duration());
        assertThrows(IllegalArgumentException.class,()->SanctionCommand.prepare(new SanctionCommand.Draft("x",StaffActionParser.Kind.BAN,"Bad /op", "1h","reason"),configured()));
        assertThrows(IllegalArgumentException.class,()->SanctionCommand.prepare(new SanctionCommand.Draft("x",StaffActionParser.Kind.BAN,"Target", "1h","a\n/op bad"),configured()));
        assertThrows(IllegalArgumentException.class,()->SanctionCommand.prepare(new SanctionCommand.Draft("x",StaffActionParser.Kind.BAN,"Target", "1h",""),configured()));
    }
    @Test void matchingNeverInterceptsUnknownOrPartialCommands() {
        for(String text:List.of("/ban Target","/ban Target 2 reason","/ban Target 2h","/unrelated Target 2h reason","hello /ban Target 2h reason","/ban Target 2h reason\n/op Someone"))
            assertTrue(SanctionCommand.match(text,configured()).isEmpty(),text);
        assertTrue(SanctionCommand.match("/unban Target",configured()).orElseThrow().removal());
        assertEquals("Target",SanctionCommand.match("/ban   Target  2h   reason",configured()).orElseThrow().nickname());
        var s=configured();s.durationFormat="MINUTES";assertEquals(9000,SanctionCommand.match("/ban Target 150 reason",s).orElseThrow().duration().seconds());
    }
    @Test void invalidTemplatesAreNotExecutable() {
        for(String template:List.of("","ban %nick%","/%nick% reason","/ban All","/ban %nick% %unknown%","/ban %nick% %nick%","/ban %nick% 100%","/ban %nick%\n/op x","/ban %id%"))
            assertThrows(IllegalArgumentException.class,()->SanctionCommand.validateTemplate(template,false),template);
        assertDoesNotThrow(()->SanctionCommand.validateTemplate("/remove %id%",true));
        assertThrows(IllegalArgumentException.class,()->SanctionCommand.validateTemplate("/remove %nick% %reason%",true));
        var s=configured();s.commands.put("BAN","/ban %nick%\n/op x");s.sanitize();assertTrue(s.commands.isEmpty());
    }
    @Test void duplicateGuardUsesConfirmedOwnJournalScopeKindRevocationAndWindow() {
        var journal=new StaffJournalStore();String line="LibertyBans » me забанил Target на 2 часа по причине reason · #12";
        var action=StaffActionParser.parse(line,"me").orElseThrow();journal.record("me@a",action,line,1000);
        assertTrue(SanctionCommand.duplicate(journal,"me@a",prepared(),1100,1).isPresent());
        assertTrue(SanctionCommand.duplicate(journal,"me@b",prepared(),1100,1).isEmpty());
        assertTrue(SanctionCommand.duplicate(journal,"me@a",prepared(),999,1).isEmpty());
        assertTrue(SanctionCommand.duplicate(journal,"me@a",prepared(),61_001,1).isEmpty());
        journal.revoke("me@a",StaffActionParser.parseRevocation("LibertyBans » other разбанил Target · #12").orElseThrow(),2000);
        assertTrue(SanctionCommand.duplicate(journal,"me@a",prepared(),3000,1).isEmpty());
    }
    @Test void resultsRequireActualSystemEvidenceForMatchingActorTargetKindAndScope() {
        var results=new SanctionResults();results.begin("me@a","me",prepared(),1000,15);
        assertTrue(results.busy());
        for(String line:List.of("/ban Target 2h reason","<BadGuy> LibertyBans » me забанил Target","LibertyBans » other забанил Target","LibertyBans » me забанил Another","LibertyBans » me заглушил Target"))
            assertTrue(results.accept("me@a",line,1100).isEmpty(),line);
        assertTrue(results.accept("me@b","LibertyBans » me забанил Target",1200).isEmpty());
        var result=results.accept("me@a","LibertyBans » me забанил Target на 2 часа по причине Configured reason",1300).orElseThrow();
        assertEquals(SanctionResults.Status.CONFIRMED,result.status());assertFalse(results.busy());
        assertTrue(results.accept("me@a",result.evidence(),1400).isEmpty());
    }
    @Test void errorsAreAnchoredAndMissingTargetsMustMatchThePendingCommand() {
        var results=new SanctionResults();results.begin("me@a","me",prepared(),1000,15);
        assertTrue(results.accept("me@a","<Player> LibertyBans > Недостаточно прав",1100).isEmpty());
        assertTrue(results.accept("me@a","LibertyBans > Игрок Another не найден",1200).isEmpty());
        assertEquals(SanctionResults.Status.ERROR,results.accept("me@a","LibertyBans > Игрок Target не найден.",1300).orElseThrow().status());
        results.begin("me@a","me",prepared(),1400,15);
        assertEquals(SanctionResults.Status.ERROR,results.accept("me@a","LibertyBans > У вас нет прав.",1500).orElseThrow().status());
    }
    @Test void timeoutDisconnectionAndScopeChangesRemainUnconfirmed() {
        var results=new SanctionResults();results.begin("me@a","me",prepared(),1000,5);
        assertThrows(IllegalStateException.class,()->results.begin("me@a","me",prepared(),1200,5));
        assertTrue(results.tick("me@a",5999).isEmpty());assertEquals(SanctionResults.Status.UNCONFIRMED,results.tick("me@a",6000).orElseThrow().status());
        results.begin("me@a","me",prepared(),7000,5);assertEquals(SanctionResults.Status.UNCONFIRMED,results.tick("me@b",7100).orElseThrow().status());
        results.begin("me@a","me",prepared(),8000,5);assertEquals(SanctionResults.Status.UNCONFIRMED,results.cancel().orElseThrow().status());
        results.begin("me@a","me",prepared(),9000,5);assertEquals(SanctionResults.Status.UNCONFIRMED,results.accept("me@a","LibertyBans » me забанил Target",15000).orElseThrow().status());
    }
    @Test void removalPreparationDoesNotMarkJournalRevokedAndRequiresConfirmedIdWhenConfigured() {
        var journal=new StaffJournalStore();String line="LibertyBans » me забанил Target по причине reason · #12";
        var entry=journal.record("me@a",StaffActionParser.parse(line,"me").orElseThrow(),line,1000).orElseThrow();
        var s=configured();s.removals.put("BAN","/remove %id%");var removal=SanctionCommand.removal(entry,s);
        assertEquals("/remove 12",removal.command());assertFalse(journal.byKey("me@a",entry.key()).orElseThrow().revoked());
        var results=new SanctionResults();results.begin("me@a","me",removal,1100,15);
        assertTrue(results.accept("me@a","LibertyBans » other разбанил Target · #12",1200).isEmpty());
        assertTrue(results.accept("me@a","LibertyBans » me разбанил Target · #13",1200).isEmpty());
        assertTrue(results.accept("me@a","LibertyBans » me разбанил Target",1200).isEmpty());
        assertEquals(SanctionResults.Status.CONFIRMED,results.accept("me@a","LibertyBans » me разбанил Target · #12",1300).orElseThrow().status());
        assertFalse(journal.byKey("me@a",entry.key()).orElseThrow().revoked());
        String noId="LibertyBans » me забанил Another";var missing=journal.record("me@a",StaffActionParser.parse(noId,"me").orElseThrow(),noId,2000).orElseThrow();
        assertThrows(IllegalArgumentException.class,()->SanctionCommand.removal(missing,s));
    }
    @Test void draftsRemainSeparateBoundedAndAccountServerLocalAcrossReload() {
        var store=new SanctionDraftStore();store.initialize(directory);
        assertTrue(store.put("me@a",draft("1h")));assertTrue(store.put("me@b",draft("2h")));
        assertEquals("1h",store.list("me@a").getFirst().duration());assertTrue(store.list("other@a").isEmpty());
        assertTrue(store.put("me@a",draft("3h")));assertEquals(1,store.list("me@a").size());
        store.flush();var loaded=new SanctionDraftStore();loaded.initialize(directory);assertEquals("3h",loaded.list("me@a").getFirst().duration());
        for(int i=0;i<31;i++)assertTrue(loaded.put("me@a",new SanctionCommand.Draft("draft-"+i,StaffActionParser.Kind.MUTE,"","","")));
        assertFalse(loaded.put("me@a",new SanctionCommand.Draft("overflow",StaffActionParser.Kind.MUTE,"","","")));
        loaded.delete("me@a","test");assertEquals(31,loaded.list("me@a").size());assertEquals(1,loaded.list("me@b").size());loaded.flush();
    }
}
