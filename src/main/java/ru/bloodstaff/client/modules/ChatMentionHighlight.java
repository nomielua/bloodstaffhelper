package ru.bloodstaff.client.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Copies only the display layer. Effective inherited styles, hover/click events and fonts survive. */
public final class ChatMentionHighlight {
    private record Span(Style style, String text) {}
    private ChatMentionHighlight() {}

    public static Component apply(Component original, List<ChatMentionMatcher.Range> ranges, int rgb) {
        if (ranges.isEmpty()) return original;
        String expected = original.getString(ChatMentionMatcher.MAX_TEXT + 1);
        if (expected.length() > ChatMentionMatcher.MAX_TEXT) return original;
        int previousEnd = 0;
        for (var range : ranges) {
            if (range.start() < previousEnd || range.start() < 0 || range.end() <= range.start()
                    || range.end() > expected.length()) return original;
            previousEnd = range.end();
        }
        List<Span> spans = new ArrayList<>();
        StringBuilder plain = new StringBuilder(expected.length());
        original.visit((style, text) -> {
            spans.add(new Span(style, text));
            plain.append(text);
            return Optional.empty();
        }, Style.EMPTY);
        // 1.21.11 inline objects expose a descriptive plain string but a render placeholder.
        // Keep those components intact instead of corrupting their offsets or accessibility text.
        if (!plain.toString().equals(expected)) return original;
        MutableComponent result = Component.empty();
        int offset = 0, rangeIndex = 0;
        for (Span span : spans) {
            int local = 0;
            while (local < span.text.length()) {
                int absolute = offset + local;
                while (rangeIndex < ranges.size() && ranges.get(rangeIndex).end() <= absolute) rangeIndex++;
                ChatMentionMatcher.Range range = rangeIndex < ranges.size() ? ranges.get(rangeIndex) : null;
                boolean highlighted = range != null && range.start() <= absolute && absolute < range.end();
                int boundary = range == null ? offset + span.text.length() : highlighted ? range.end() : range.start();
                int end = Math.min(span.text.length(), boundary - offset);
                if (end <= local) return original;
                Style style = highlighted ? span.style.withColor(rgb & 0xFFFFFF).withBold(true) : span.style;
                result.append(Component.literal(span.text.substring(local, end)).setStyle(style));
                local = end;
            }
            offset += span.text.length();
        }
        return result;
    }
}
