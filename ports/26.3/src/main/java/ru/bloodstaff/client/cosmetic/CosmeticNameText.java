package ru.bloodstaff.client.cosmetic;

import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Changes only the unique complete nickname span. The server's team decoration and interactions survive. */
public final class CosmeticNameText {
    private static final int MAX_TEXT = 4096;
    private record Span(Style style, String text) {}
    private CosmeticNameText() {}

    public static Component color(Component original, String nickname, int rgb) {
        if(rgb<0||rgb>0xFFFFFF)return original;
        return color(original,nickname,NicknamePalette.solid(rgb),0);
    }
    public static Component color(Component original,String nickname,NicknamePalette palette,long time) {
        if(original==null||!CosmeticRoster.validName(nickname)||palette==null)return original;
        String expected = original.getString(MAX_TEXT + 1);
        if (expected.length() > MAX_TEXT) return original;
        int start = uniqueNameStart(expected, nickname);
        if (start < 0) return original;
        int end = start + nickname.length();
        var spans = new ArrayList<Span>();
        var plain = new StringBuilder(expected.length());
        original.visit((style, text) -> {
            spans.add(new Span(style, text)); plain.append(text); return Optional.empty();
        }, Style.EMPTY);
        // Inline objects can report descriptive text but render a placeholder; keep such components intact.
        if (!plain.toString().equals(expected)) return original;
        var result = Component.empty();
        int offset = 0;
        for (Span span : spans) {
            int local = 0;
            while (local < span.text.length()) {
                int absolute = offset + local;
                boolean inside = absolute >= start && absolute < end;
                int boundary = absolute < start ? start : inside ? end : offset + span.text.length();
                int next = Math.min(span.text.length(), boundary - offset);
                if (next <= local) return original;
                if(inside && palette.colors().size()==1) result.append(Component.literal(span.text.substring(local,next)).setStyle(span.style.withColor(palette.colors().getFirst())));
                else if(inside) {
                    for(int i=local;i<next;) { int point=span.text.codePointAt(i), count=Character.charCount(point);
                        result.append(Component.literal(new String(Character.toChars(point))).setStyle(span.style.withColor(palette.at(offset+i-start,nickname.length(),time))));i+=count; }
                } else result.append(Component.literal(span.text.substring(local,next)).setStyle(span.style));
                local = next;
            }
            offset += span.text.length();
        }
        return result;
    }

    private static int uniqueNameStart(String text, String name) {
        int found = -1;
        for (int index = 0; index <= text.length() - name.length(); index++) {
            if (!text.regionMatches(true, index, name, 0, name.length())) continue;
            int end = index + name.length();
            if ((index > 0 && nameCharacter(text.charAt(index - 1)))
                    || (end < text.length() && nameCharacter(text.charAt(end)))) continue;
            if (found >= 0) return -1;
            found = index;
        }
        return found;
    }
    private static boolean nameCharacter(char character) {
        return character >= 'A' && character <= 'Z' || character >= 'a' && character <= 'z'
                || character >= '0' && character <= '9' || character == '_';
    }
}
