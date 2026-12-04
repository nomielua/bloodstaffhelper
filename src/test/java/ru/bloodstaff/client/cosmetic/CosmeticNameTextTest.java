package ru.bloodstaff.client.cosmetic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CosmeticNameTextTest {
    private record Span(Style style, String text) {}
    private static List<Span> spans(Component component) {
        var result = new ArrayList<Span>();
        component.visit((style, text) -> { if (!text.isEmpty()) result.add(new Span(style, text)); return Optional.empty(); }, Style.EMPTY);
        return result;
    }
    @Test void colorsOnlyTheNicknameAcrossFragmentsAndKeepsServerPrefixSuffixAndInteractions() {
        var click = new ClickEvent.RunCommand("/msg nomielua ");
        var hover = new HoverEvent.ShowText(Component.literal("Server tooltip"));
        var parent = Style.EMPTY.withItalic(true).withBold(true).withUnderlined(true).withStrikethrough(true)
                .withShadowColor(0xAA010203).withClickEvent(click).withHoverEvent(hover).withInsertion("nomielua");
        var original = Component.empty().setStyle(parent)
                .append(Component.literal("[Staff] ").withColor(0xAA0000))
                .append(Component.literal("nomie").withColor(0xABCDEF))
                .append(Component.literal("lua").withColor(0xFEDCBA))
                .append(Component.literal(" [Team] 100").withColor(0x0000AA));
        Component before = original.copy();
        var result = CosmeticNameText.color(original, "nomielua", 0x123456);
        assertEquals(before, original); assertEquals(original.getString(), result.getString());
        var segments = spans(result);
        assertEquals(List.of("[Staff] ", "nomie", "lua", " [Team] 100"), segments.stream().map(Span::text).toList());
        assertEquals(List.of(0xAA0000, 0x123456, 0x123456, 0x0000AA), segments.stream().map(s -> s.style.getColor().getValue()).toList());
        for (var span : segments) {
            assertTrue(span.style.isItalic()); assertTrue(span.style.isBold());
            assertTrue(span.style.isUnderlined()); assertTrue(span.style.isStrikethrough());
            assertEquals(click, span.style.getClickEvent()); assertEquals(hover, span.style.getHoverEvent());
            assertEquals(parent.getFont(), span.style.getFont()); assertEquals(parent.getShadowColor(), span.style.getShadowColor());
            assertEquals("nomielua", span.style.getInsertion());
        }
    }
    @Test void doesNotMutateStylingOrInventBoldWhenJustChangingColor() {
        var original = Component.literal("nomielua").setStyle(Style.EMPTY.withBold(false).withItalic(false));
        var result = CosmeticNameText.color(original, "nomielua", 0);
        assertFalse(spans(result).getFirst().style.isBold());
        assertFalse(spans(result).getFirst().style.isItalic());
        assertNull(original.getStyle().getColor());
    }
    @Test void avoidsSubstringAndAmbiguousDuplicateNicknameRecoloring() {
        for (String value : List.of("prefixnomielua", "nomieluaSuffix", "_nomielua", "nomielua_", "nomielua nomielua", "[nomielua] nomielua", "Other")) {
            var original = Component.literal(value);
            assertSame(original, CosmeticNameText.color(original, "nomielua", 0x123456), value);
        }
        var original = Component.literal("[Owner] NoMiElUa!");
        assertEquals(List.of("[Owner] ", "NoMiElUa", "!"), spans(CosmeticNameText.color(original, "nomielua", 0x123456)).stream().map(Span::text).toList());
    }
    @Test void translatedVisibleTextAndOriginalTranslationRemainIntact() {
        var original = Component.translatableWithFallback("test.cosmetic.unregistered", "Player %s [%s]",
                Component.literal("nomielua").withColor(0xABCDEF), Component.literal("VIP").withColor(0xFFEEDD));
        var result = CosmeticNameText.color(original, "nomielua", 0x123456);
        assertEquals(original.getString(), result.getString());
        assertTrue(spans(result).stream().anyMatch(s -> s.text.equals("nomielua") && s.style.getColor().getValue() == 0x123456));
        assertTrue(spans(original).stream().anyMatch(s -> s.text.equals("nomielua") && s.style.getColor().getValue() == 0xABCDEF));
    }
    @Test void maliciousOversizedOrInvalidInputsRemainUnchanged() {
        var original = Component.literal("nomielua" + " ".repeat(4096));
        assertSame(original, CosmeticNameText.color(original, "nomielua", 0x123456));
        var valid = Component.literal("nomielua");
        assertSame(valid, CosmeticNameText.color(valid, "nomielua", -1));
        assertSame(valid, CosmeticNameText.color(valid, "nomielua", 0x1000000));
        assertSame(valid, CosmeticNameText.color(valid, "nomielua§c", 0x123456));
        assertNull(CosmeticNameText.color(null, "nomielua", 0x123456));
    }
}
