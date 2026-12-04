package ru.bloodstaff.client.staff;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.bloodstaff.client.config.*;
import static org.junit.jupiter.api.Assertions.*;

class StaffToolsTest {
    @TempDir Path directory;
    private static String report(String actor, int id) { return "[22:26:46] BLOODSTONE » " + actor + " закрыл жалобу #" + id + " на Frostisha с вердиктом: Ложно."; }
    @Test void suppliedScreenshotsContainOtherStaffAndMustNotCountForMe() {
        for (String line : List.of("LibertyBans » gghe4kaa заглушил gghe4kaa на 2 час(а/ов) по причине spam",
                "wendex33 выдал голосовой мут игроку Cla3e\nПричина: оск родни · #957", report("pronyx69",28478)))
            assertTrue(StaffActionParser.parse(line,"nomielua").isEmpty());
    }
    @ParameterizedTest @ValueSource(strings={"nomielua", "NOMIELUA", "pronyx69", "Test_2"})
    void actorIsAlwaysTheCurrentAccount(String local) {
        var action=StaffActionParser.parse(report(local,28478),local.toLowerCase(Locale.ROOT)).orElseThrow();
        assertEquals(StaffActionParser.Kind.REPORT,action.kind()); assertEquals("28478",action.id());
    }
    @ParameterizedTest @ValueSource(strings={"забанил", "заблокировал", "заглушил"})
    void punishmentCommandsAreCountedOnlyFromConfirmation(String verb) {
        var action=StaffActionParser.parse("[23:15:06] §cLibertyBans » §rnomielua "+verb+" BadPlayer на 2 часа по причине spam","nomielua").orElseThrow();
        assertEquals(verb.equals("заглушил")?StaffActionParser.Kind.MUTE:StaffActionParser.Kind.BAN,action.kind());
        assertEquals("BadPlayer",action.target());
    }
    @Test void voiceMutesRemainSeparateFromTextMutes() {
        var action=StaffActionParser.parse("nomielua выдал голосовой мут игроку Cla3e\nПричина: оск родни · #957","nomielua").orElseThrow();
        assertEquals(StaffActionParser.Kind.VOICE_MUTE,action.kind());assertEquals("957",action.id());
    }
    @ParameterizedTest @ValueSource(strings={
        "[VIP] BadGuy » LibertyBans » nomielua заглушил BadGuy по причине test",
        "<BadGuy> nomielua выдал голосовой мут игроку Test", "/ban Test", "Жалоба закрыта успешно", "BLOODSTONE » nomielua не закрыл жалобу #10 на Test"})
    void unrelatedMessagesAndChatQuotesAreIgnored(String text) { assertTrue(StaffActionParser.parse(text,"nomielua").isEmpty()); }
    @Test void sameReportCountsOnceAcrossDifferentVerdictsAndRestarts() {
        var store=new StaffCounterStore();store.initialize(directory);
        var a=StaffActionParser.parse(report("nomielua",28478),"nomielua").orElseThrow();
        assertTrue(store.accept("me@bloodstone.gg",a,10)); assertFalse(store.accept("me@bloodstone.gg",a,20_000));
        assertFalse(store.accept("me@bloodstone.gg",StaffActionParser.parse(report("nomielua",28478).replace("Ложно","Верно"),"nomielua").orElseThrow(),30_000));
        store.flush();var loaded=new StaffCounterStore();loaded.initialize(directory);
        assertEquals(1,loaded.snapshot("me@bloodstone.gg").reports);assertFalse(loaded.accept("me@bloodstone.gg",a,40_000));
        assertTrue(loaded.accept("me@other.example",a,40_000)); assertEquals(0,loaded.snapshot("otherAccount@bloodstone.gg").reports);
        loaded.reset("me@bloodstone.gg");assertEquals(0,loaded.snapshot("me@bloodstone.gg").reports);assertFalse(loaded.accept("me@bloodstone.gg",a,50_000));loaded.flush();
    }
    @Test void duplicateWithoutIdUsesShortWindowButAllowsLaterIndependentAction() {
        var s=new StaffCounterStore();var a=StaffActionParser.parse("LibertyBans » nomielua заглушил Test по причине spam","nomielua").orElseThrow();
        assertTrue(s.accept("me@server",a,10));assertFalse(s.accept("me@server",a,100));assertTrue(s.accept("me@server",a,10011));assertEquals(2,s.snapshot("me@server").mutes);
    }
    @Test void malformedStorePreservesOriginalAndStartsWithZero() throws Exception {
        Files.createDirectories(directory.resolve("bloodstaff"));Path file=directory.resolve("bloodstaff/staff-counters.json");Files.writeString(file,"not json");
        var s=new StaffCounterStore();s.initialize(directory);assertEquals(0,s.snapshot("me").bans);assertEquals("not json",Files.readString(file));
        try(var files=Files.list(file.getParent())) {assertEquals(2,files.count());}
    }
    @Test void spectatorClockCountsExitGraceAndExcludesLoadingTime() {
        var c=new SpectatorClock();Object w=new Object();c.update("me@a",w,true,true,100);c.update("me@a",w,true,true,1100);assertEquals(1000,c.millis());
        c.update("me@a",w,false,true,2100);c.update("me@a",w,false,true,5000);assertEquals(4900,c.millis());
        c.update("me@a",w,true,true,6000);c.update("me@a",w,true,true,6500);assertEquals(6400,c.millis());
        c.disconnect(7000);c.update("me@a",new Object(),true,true,70_000);assertEquals(6900,c.millis());
    }
    @ParameterizedTest @ValueSource(longs={0,1999,2000})
    void transitionWithinTwoSecondsContinuesTotal(long delay) {
        var c=new SpectatorClock();Object a=new Object(),b=new Object();c.update("me@a",a,true,true,0);c.update("me@a",a,true,true,1000);
        c.update("me@a",b,false,true,2000);c.update("me@a",b,true,true,2000+delay);assertEquals(1000,c.millis());
        c.update("me@a",b,true,true,3000+delay);assertEquals(2000,c.millis());
    }
    @ParameterizedTest @ValueSource(longs={2001,5000})
    void lateSpectatorEntryStartsNewTotal(long delay) {
        var c=new SpectatorClock();Object a=new Object(),b=new Object();c.update("me@a",a,true,true,0);c.update("me@a",a,true,true,1000);
        c.update("me@a",b,false,true,2000);c.update("me@a",b,true,true,2000+delay);assertEquals(0,c.millis());
    }
    @Test void differentAccountServerAndDisabledCarryResetTotal() {
        var c=new SpectatorClock();Object w=new Object();c.update("me@a",w,true,true,0);c.update("me@a",w,true,true,1000);
        c.update("other@a",w,true,true,2000);assertEquals(0,c.millis());c.update("other@a",w,true,true,3000);
        c.update("other@b",w,true,true,4000);assertEquals(0,c.millis());c.update("other@b",w,true,true,5000);
        c.update("other@b",new Object(),true,false,6000);assertEquals(0,c.millis());c.reset();assertFalse(c.running());
    }
    @Test void timeoutWithoutSpectatorClearsSavedValue() {
        var c=new SpectatorClock();Object w=new Object(),next=new Object();c.update("x",w,true,true,0);c.update("x",w,true,true,1000);
        c.update("x",next,false,true,2000);assertTrue(c.waiting());c.update("x",next,false,true,4000);assertFalse(c.waiting());assertEquals(0,c.millis());
    }
    @Test void phrasesAreLiteralCommaSeparatedAndKeepInternalSpaces() {
        assertEquals(List.of("плохое слово","a.*b","два  пробела"),ViolationMatcher.phrases(" , плохое слово, a.*b,два  пробела, плохое слово,"));
        String text="Nick: ПЛОХОЕ СЛОВО, a.*b, axxxb";var ranges=ViolationMatcher.find(text,ViolationMatcher.phrases("плохое слово,a.*b"),6,text.length(),true);
        assertEquals(List.of("ПЛОХОЕ СЛОВО","a.*b"),ranges.stream().map(r->text.substring(r.start(),r.end())).toList());
    }
    @Test void wholeWordsAndBodyBoundariesPreventPrefixMatches() {
        String text="badNick: bad badger BAD";
        assertEquals(2,ViolationMatcher.find(text,List.of("bad"),9,text.length(),true).size());
        assertEquals(3,ViolationMatcher.find(text,List.of("bad"),9,text.length(),false).size());
    }
    @Test void unicodeOffsetsAndOverlappingPhrasesStayValid() {
        String text="😀 очень плохое слово!";var ranges=ViolationMatcher.find(text,List.of("плохое","плохое слово"),0,text.length(),true);
        assertEquals(1,ranges.size());assertEquals("плохое слово",text.substring(ranges.getFirst().start(),ranges.getFirst().end()));
    }
}
