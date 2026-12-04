package ru.bloodstaff.client.staff;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.bloodstaff.client.config.*;
import static org.junit.jupiter.api.Assertions.*;

class StaffUtilityTest {
    @TempDir Path directory;
    @Test void allNewModulesAndRulesBeginEmptyWithoutWorkingServerTemplates() {
        assertFalse(new StaffRulebookSettings().enabled);
        var chat=new StaffChatSettings();assertFalse(chat.enabled);assertFalse(chat.highlight);assertEquals("",chat.reportKeywords);assertEquals("",chat.keywords);
        var check=new StaffCheckSettings();assertFalse(check.enabled);assertFalse(check.showTimer);assertEquals(0,check.timerSeconds);
        for(var text:List.of(check.callCommand,check.postCallMessage,check.refusalDuration,check.refusalReason,check.confessionDuration,check.confessionReason))assertEquals("",text);
        var book=new StaffRulebook();book.initialize(directory);assertTrue(book.all().isEmpty());assertFalse(Files.exists(directory.resolve("bloodstaff/staff-rules.json")));
    }
    @Test void importPreviewDoesNotMutateLibraryAndKeepsNumberedContinuationLines() throws Exception {
        var book=new StaffRulebook();book.initialize(directory);
        var preview=StaffRulebook.parse("1.1 Заголовок\nПодробности\nещё детали\n\n2) Второй пункт\nПояснение");
        assertEquals(2,preview.size());assertEquals("1.1 Заголовок",preview.getFirst().title());assertEquals("Подробности\nещё детали",preview.getFirst().explanation());
        assertTrue(book.all().isEmpty());book.replace(preview);assertEquals(List.of(preview.getFirst()),book.search("ДЕТАЛИ"));
    }
    @Test void portableJsonRoundTripRetainsUnicodeMultilineAndExamples() throws Exception {
        var rules=List.of(new StaffRulebook.Rule("自分のルール", "Строка 1\nСтрока 2", "Пример 🌲"));
        String json=StaffRulebook.serialize(rules);assertEquals(rules,StaffRulebook.parse(json));
        var book=new StaffRulebook();book.initialize(directory);book.replace(rules);
        Path exported=book.export();assertEquals(rules,StaffRulebook.importFile(exported));
        var restored=new StaffRulebook();restored.initialize(directory);assertEquals(rules,restored.all());
        assertThrows(UnsupportedOperationException.class,()->restored.all().clear());
    }
    @Test void longPlainTextParagraphGetsShortHeadingWithoutLosingItsText() {
        String paragraph="Описание ".repeat(30);
        var rule=StaffRulebook.parse(paragraph).getFirst();
        assertTrue(rule.title().length()<=160);assertEquals(paragraph.strip(),rule.explanation());
    }
    @Test void malformedAndOversizedImportsLeaveExistingDataIntact() throws Exception {
        var book=new StaffRulebook();book.initialize(directory);var original=List.of(new StaffRulebook.Rule("My rule","", ""));book.replace(original);
        assertThrows(IllegalArgumentException.class,()->StaffRulebook.parse("{bad json"));
        assertThrows(IllegalArgumentException.class,()->StaffRulebook.parse("{\"format\":2,\"rules\":[]}"));
        assertThrows(IllegalArgumentException.class,()->StaffRulebook.parse("{\"format\":1,\"rules\":[null]}"));
        assertThrows(IllegalArgumentException.class,()->StaffRulebook.parse("x".repeat(StaffRulebook.MAX_BYTES+1)));
        assertThrows(IllegalArgumentException.class,()->book.replace(Collections.nCopies(501,original.getFirst())));
        assertEquals(original,book.all());assertEquals(original,StaffRulebook.importFile(directory.resolve("bloodstaff/staff-rules.json")));
        Path big=directory.resolve("large.txt");Files.writeString(big,"x".repeat(StaffRulebook.MAX_BYTES+1));assertThrows(java.io.IOException.class,()->StaffRulebook.importFile(big));
    }
    @Test void emptyDocumentIsAnExplicitValidReplacementAndSearchIncludesExamples() throws Exception {
        var book=new StaffRulebook();book.initialize(directory);book.replace(List.of(new StaffRulebook.Rule("Rule", "Text", "Unique example")));
        assertEquals(1,book.search("UNIQUE").size());assertTrue(StaffRulebook.parse(" \n").isEmpty());
        book.replace(List.of());var reopened=new StaffRulebook();reopened.initialize(directory);assertTrue(reopened.all().isEmpty());
    }
    @Test void reportMatchesAreLiteralBoundedAndNeverInventDefaultWords() {
        assertEquals(List.of("report","attention","other"),StaffReportBuffer.phrases("report\nattention;other"));
        var buffer=new StaffReportBuffer();assertTrue(buffer.accept("report cheater","","",250,1).isEmpty());
        var matched=buffer.accept("REPORT: Target said чит?","report, жалоба","чит, ЧИТ",25,2).orElseThrow();
        assertTrue(matched.report());assertEquals(List.of("report","чит"),matched.matched());
        assertTrue(buffer.accept("plain chat", ".*", "[a-z]",25,3).isEmpty());
        for(int i=0;i<40;i++)buffer.accept("report "+i,"report","",25,4+i);
        assertEquals(25,buffer.search("",true).size());assertEquals("report 39",buffer.search("",true).getFirst().text());
        buffer.accept("a keyword","report","keyword",25,99);assertEquals(24,buffer.search("",true).size());assertEquals(1,buffer.search("KEYWORD",false).size());
        buffer.clear();assertTrue(buffer.search("",false).isEmpty());
    }
    @Test void templatesSubstituteNicknameAndKeepCommandsOrPlainChatExactly() {
        assertEquals("",StaffCheckSession.message("", "Target"));
        assertEquals("/msg Target hello",StaffCheckSession.message("/msg %nick% hello", "Target"));
        assertEquals("/tell Target hello",StaffCheckSession.message("/tell %nick% hello", "Target"));
        assertEquals("Target, write here",StaffCheckSession.message("%nick%, write here", "Target"));
        assertEquals("write here",StaffCheckSession.message("write here", "Target"));
    }
    @Test void placeholdersControlCharactersOversizedMessagesAndInjectedNicknamesAreRejected() {
        assertThrows(IllegalArgumentException.class,()->StaffCheckSession.message("/msg %nick% <сообщение>","Target"));
        assertThrows(IllegalArgumentException.class,()->StaffCheckSession.message("/msg %nick% <message>","Target"));
        assertThrows(IllegalArgumentException.class,()->StaffCheckSession.message("hello\n/ban Target","Target"));
        assertThrows(IllegalArgumentException.class,()->StaffCheckSession.message("x".repeat(257),"Target"));
        assertThrows(IllegalArgumentException.class,()->StaffCheckSession.message("hello","Target command"));
        assertThrows(IllegalArgumentException.class,()->StaffCheckSession.message("/","Target"));
    }
    @Test void checkTimerUsesMonotonicDeadlineAndExpiryDoesNotPunishOrFinish() {
        var session=new StaffCheckSession();var check=session.start("account@server","Target",60,null,1000);
        assertNull(check.position());assertEquals(60,session.remainingSeconds(1000));assertEquals(1,session.remainingSeconds(60999));
        assertTrue(session.expired(61000));assertEquals(0,session.remainingSeconds(62000));assertTrue(session.active().isPresent());assertTrue(session.history().isEmpty());
        assertThrows(IllegalStateException.class,()->session.start("account@server","Other",30,null,2000));
        session.finish("No cheats found — marked by staff");assertTrue(session.active().isEmpty());assertEquals(1,session.history().size());
    }
    @Test void optionalTimerAndAvailablePositionStayLocalAndClearOnDisconnect() {
        var session=new StaffCheckSession();var p=new StaffCheckSession.Position("minecraft:overworld",1,2,3);
        session.start("account@server","Target",0,p,100);assertFalse(session.expired(999999));assertEquals(0,session.remainingSeconds(999999));assertEquals(p,session.active().orElseThrow().position());
        session.finish("Finished manually");session.clear();assertTrue(session.active().isEmpty());assertTrue(session.history().isEmpty());
        assertThrows(IllegalArgumentException.class,()->new StaffCheckSession.Position("world",Double.NaN,2,3));
    }
    @Test void timerAndTextSettingsAreBoundedWithoutCreatingRulesOrCommands() {
        var check=new StaffCheckSettings();check.timerSeconds=Integer.MAX_VALUE;check.callCommand=null;check.postCallMessage=null;check.sanitize();assertEquals(86400,check.timerSeconds);assertEquals("",check.callCommand);assertEquals("",check.postCallMessage);
        var chat=new StaffChatSettings();chat.retainedMessages=99999;chat.reportKeywords=null;chat.keywords=null;chat.sanitize();assertEquals(500,chat.retainedMessages);assertEquals("",chat.reportKeywords);assertEquals("",chat.keywords);
    }
}
