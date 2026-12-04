package ru.bloodstaff.client.staff;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import ru.bloodstaff.client.modules.ChatMentionMatcher.Range;

/** Literal comma-separated phrases. Matching preserves UTF-16 offsets and never compiles user regexes. */
public final class ViolationMatcher {
    private ViolationMatcher() {}
    public static List<String> phrases(String input) {
        if (input == null || input.length() > 4096) return List.of();
        var out = new LinkedHashSet<String>();
        for (String part : input.split(",", -1)) {
            String value = part.strip();
            if (!value.isEmpty() && value.length() <= 128) out.add(value);
            if (out.size() == 64) break;
        }
        return List.copyOf(out);
    }
    public static List<Range> find(String text, List<String> phrases, int from, int to, boolean wholeWords) {
        if (text == null || text.length() > 8192 || from < 0 || to < from || to > text.length()) return List.of();
        var found = new ArrayList<Range>();
        for (String phrase : phrases) {
            if (phrase == null || phrase.isEmpty() || phrase.length() > 128) continue;
            for (int i = from; i + phrase.length() <= to; i++) {
                if (!text.regionMatches(true, i, phrase, 0, phrase.length())) continue;
                int end = i + phrase.length();
                if (wholeWords && (i > from && word(text.codePointBefore(i)) || end < to && word(text.codePointAt(end)))) continue;
                found.add(new Range(i, end));
                if (found.size() == 256) break;
            }
            if (found.size() == 256) break;
        }
        found.sort(Comparator.comparingInt(Range::start).thenComparingInt(Range::end));
        var merged = new ArrayList<Range>();
        for (Range r : found) {
            if (!merged.isEmpty() && r.start() <= merged.getLast().end()) {
                Range last = merged.removeLast(); merged.add(new Range(last.start(), Math.max(last.end(), r.end())));
            } else merged.add(r);
        }
        return List.copyOf(merged);
    }
    private static boolean word(int codePoint) { return Character.isLetterOrDigit(codePoint) || codePoint == '_'; }
}
