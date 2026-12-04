package ru.bloodstaff.client.cosmetic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CosmeticRosterTest {
    static final UUID OWNER = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
    static final UUID OTHER = UUID.fromString("11234567-89ab-cdef-0123-456789abcdef");
    static JsonObject json(long revision, String entries) {
        return JsonParser.parseString("{\"schema\":1,\"revision\":" + revision
                + ",\"generatedAt\":1792820000,\"entries\":[" + entries + "]}").getAsJsonObject();
    }
    static String entry(UUID uuid, String name, String color) {
        return "{\"uuid\":\"" + uuid + "\",\"name\":\"" + name + "\",\"color\":\"" + color + "\"}";
    }
    static CosmeticRoster roster(long revision, String color) throws IOException {
        return CosmeticRoster.parse(json(revision, entry(OWNER, "nomielua", color)));
    }
    @Test void strictUuidBindingDoesNotAcceptAnImpostorWithTheSameName() throws Exception {
        var roster = roster(7, "#FFCC00");
        assertEquals(7, roster.revision()); assertEquals(1, roster.size());
        assertEquals(0xFFCC00, roster.color(OWNER, "nomielua").orElseThrow());
        assertTrue(roster.color(OTHER, "nomielua").isEmpty());
        assertTrue(roster.color(OWNER, "SomebodyElse").isEmpty());
    }
    @Test void verifiedNameOnlyFallbackRequiresMissingUuidAndAnUnambiguousName() throws Exception {
        assertEquals(0x123456, roster(1, "#123456").color(null, "NOMIELUA").orElseThrow());
        var ambiguous = CosmeticRoster.parse(json(1, entry(OWNER, "nomielua", "#123456") + ","
                + entry(OTHER, "Nomielua", "#654321")));
        assertTrue(ambiguous.color(null, "nomielua").isEmpty());
        assertEquals(0x123456, ambiguous.color(OWNER, "nomielua").orElseThrow());
        assertEquals(0x654321, ambiguous.color(OTHER, "nomielua").orElseThrow());
    }
    @Test void duplicateUuidRejectsTheWholeResponseInsteadOfChoosingAnArbitraryGrant() {
        assertThrows(IOException.class, () -> CosmeticRoster.parse(json(1,
                entry(OWNER, "nomielua", "#123456") + "," + entry(OWNER, "OtherName", "#654321"))));
    }
    @Test void colorsAllowExactRgbOnly() {
        assertEquals(0, CosmeticRoster.parseColor("#000000").orElseThrow());
        assertEquals(0xFFFFFF, CosmeticRoster.parseColor("#fFfFfF").orElseThrow());
        for (String invalid : new String[]{null, "", "red", "FFCC00", "#FFF", "#FFCC00FF", " #123456", "#123456\n", "#GG0000"})
            assertTrue(CosmeticRoster.parseColor(invalid).isEmpty(), String.valueOf(invalid));
    }
    @Test void malformedIdentityCannotBecomeANameOnlyGrant() {
        for (String invalid : new String[]{"1-2-3-4-5", "0123456789abcdef0123456789abcdef", "", "not-a-uuid"}) {
            var json = json(1, entry(OWNER, "nomielua", "#123456"));
            json.getAsJsonArray("entries").get(0).getAsJsonObject().addProperty("uuid", invalid);
            assertThrows(IOException.class, () -> CosmeticRoster.parse(json));
        }
        for (String invalid : new String[]{"", "Name with space", "nomielua§c", "seventeenCharNameX", "имя"}) {
            var json = json(1, entry(OWNER, "nomielua", "#123456"));
            json.getAsJsonArray("entries").get(0).getAsJsonObject().addProperty("name", invalid);
            assertThrows(IOException.class, () -> CosmeticRoster.parse(json));
        }
    }
    @Test void boundsAndJsonTypesAreChecked() {
        var tooMany = json(1, "");
        for (int i = 0; i <= CosmeticRoster.MAX_ENTRIES; i++) tooMany.getAsJsonArray("entries").add(new JsonObject());
        assertThrows(IOException.class, () -> CosmeticRoster.parse(tooMany));
        for (String field : new String[]{"schema", "revision", "generatedAt"}) {
            var wrong = json(1, ""); wrong.addProperty(field, "1");
            assertThrows(IOException.class, () -> CosmeticRoster.parse(wrong));
        }
        var invalidColor = json(1, entry(OWNER, "nomielua", "#123456"));
        invalidColor.getAsJsonArray("entries").get(0).getAsJsonObject().addProperty("color", 123456);
        assertThrows(IOException.class, () -> CosmeticRoster.parse(invalidColor));
        var unsupported = json(1, ""); unsupported.addProperty("schema", 2);
        assertThrows(IOException.class, () -> CosmeticRoster.parse(unsupported));
    }
    @Test void emptyRosterIsARealRevocationAndUnknownFieldsDoNotCreateGrants() throws Exception {
        var response = json(8, ""); response.addProperty("nicknameColor", "#FFFFFF"); response.addProperty("admin", true);
        var roster = CosmeticRoster.parse(response);
        assertEquals(0, roster.size()); assertTrue(roster.color(OWNER, "nomielua").isEmpty());
    }
}
