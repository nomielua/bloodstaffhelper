package ru.bloodstaff.client.gui;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Explicit physical font fallback; never asks the OS to choose a substitute. */
final class BundledFontFallback {
    static final String RESOURCE = BundledCjkFont.RESOURCE;

    private BundledFontFallback() {}

    private static final class Holder {
        private static final Font FONT = load();
    }

    // Loaded once, only when a primary font cannot display a codepoint. Menus
    // containing only Latin/Cyrillic never parse the larger CJK font on opening.
    static Font font() { return Holder.FONT; }

    private static Font load() {
        try (InputStream stream = BundledCjkFont.open()) {
            return Font.createFont(Font.TRUETYPE_FONT, stream);
        } catch (IOException | FontFormatException exception) {
            throw new IllegalStateException("Cannot load bundled CJK font " + RESOURCE, exception);
        }
    }

    static List<Run> runs(String text, Font primary) {
        if (text.isEmpty()) return List.of();
        List<Run> result = new ArrayList<>();
        int start = 0, face = -1;
        for (int index = 0; index < text.length();) {
            int cp = text.codePointAt(index);
            int nextFace;
            // Variation selectors and combining marks follow their base when
            // possible, including supplementary variation selectors. Splitting
            // such a cluster would lose the OpenType composition/variation.
            Font previous = face == 1 ? font() : primary;
            if (face >= 0 && continuation(cp) && (previous.canDisplay(cp)
                    || Character.getType(cp) == Character.FORMAT || variationSelector(cp))) nextFace = face;
            else nextFace = primary.canDisplay(cp) || !font().canDisplay(cp) ? 0 : 1;
            if (nextFace != face) {
                if (face >= 0) result.add(new Run(start, index, face));
                start = index;
                face = nextFace;
            }
            index += Character.charCount(cp);
        }
        result.add(new Run(start, text.length(), face));
        return result;
    }

    private static boolean continuation(int cp) {
        int type = Character.getType(cp);
        return type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK || type == Character.FORMAT;
    }

    private static boolean variationSelector(int cp) {
        return (cp >= 0xFE00 && cp <= 0xFE0F) || (cp >= 0xE0100 && cp <= 0xE01EF);
    }

    static long glyphKey(int face, int glyph) { return ((long) face << 32) | Integer.toUnsignedLong(glyph); }
    static int face(long glyphKey) { return (int) (glyphKey >>> 32); }

    record Run(int start, int end, int face) {}
}
