package ru.bloodstaff.client.modules;

import java.util.ArrayList;
import java.util.List;

/** UTF-16 ranges, with Unicode word boundaries; no regular expressions or substring name matches. */
public final class ChatMentionMatcher {
    public static final int MAX_TEXT = 8192;
    private static final int MAX_MATCHES = 64;
    public record Range(int start, int end) {}
    private ChatMentionMatcher() {}

    public static List<Range> find(String text, String account, int from, int to) {
        if (text == null || account == null || account.isEmpty() || account.length() > 16
                || text.length() > MAX_TEXT || from < 0 || to > text.length() || from > to) return List.of();
        List<Range> matches = null;
        for (int index = from; index + account.length() <= to; index++) {
            if (!text.regionMatches(true, index, account, 0, account.length())) continue;
            int start = index > from && text.charAt(index - 1) == '@' ? index - 1 : index;
            int end = index + account.length();
            if (start > from && isWord(text.codePointBefore(start))) continue;
            if (end < to && isWord(text.codePointAt(end))) continue;
            if (matches == null) matches = new ArrayList<>();
            matches.add(new Range(start, end));
            if (matches.size() == MAX_MATCHES) break;
            index = end - 1;
        }
        return matches == null ? List.of() : List.copyOf(matches);
    }

    private record Sender(int start, int end, int body) {}

    /** A bounded parse of a sender header, never of a matching nickname in the message body. */
    private static Sender sender(String text) {
        if (text == null || text.length() > MAX_TEXT) return null;
        int limit = Math.min(192, text.length()), cursor = 0;
        while (cursor < limit) {
            char c = text.charAt(cursor);
            if (Character.isWhitespace(c)) { cursor++; continue; }
            if (c == '[') {
                int close = text.indexOf(']', cursor + 1);
                if (close < 0 || close >= limit) return null;
                cursor = close + 1; continue;
            }
            if (c == '<') {
                int close = text.indexOf('>', cursor + 1);
                if (close > cursor + 1 && close < limit && validName(text.substring(cursor + 1, close)))
                    return new Sender(cursor + 1, close, skipSpaces(text, close + 1));
                return null;
            }
            if (isNameChar(c)) {
                int end = cursor;
                while (end < limit && isNameChar(text.charAt(end))) end++;
                int separator = skipSpaces(text, end);
                if (end - cursor <= 16 && separator < text.length()
                        && (text.charAt(separator) == ':' || text.charAt(separator) == '»'))
                    return new Sender(cursor, end, skipSpaces(text, separator + 1));
                // Bloodstone puts a numeric level and a role/head glyph before the sender.
                // Ordinary words in a sentence cannot establish an author.
                for (int i = cursor; i < end; i++) if (!Character.isDigit(text.charAt(i))) return null;
                cursor = end; continue;
            }
            int cp = text.codePointAt(cursor);
            int type = Character.getType(cp);
            if (type != Character.PRIVATE_USE && type != Character.OTHER_SYMBOL
                    && type != Character.MATH_SYMBOL && type != Character.MODIFIER_SYMBOL) return null;
            cursor += Character.charCount(cp);
        }
        return null;
    }
    public static int systemBodyStart(String text) {
        Sender sender = sender(text);
        return sender == null ? 0 : sender.body;
    }
    public static boolean systemIsOwnMessage(String text, String account, int bodyStart) {
        Sender sender = sender(text);
        return account != null && sender != null && sender.body == bodyStart
                && text.substring(sender.start, sender.end).equalsIgnoreCase(account);
    }

    private static int skipSpaces(String text, int start) {
        while (start < text.length() && text.charAt(start) == ' ') start++;
        return start;
    }
    private static boolean validName(String text) {
        if (text.isEmpty() || text.length() > 16) return false;
        for (int i = 0; i < text.length(); i++) if (!isNameChar(text.charAt(i))) return false;
        return true;
    }
    private static boolean isNameChar(char c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_'; }
    private static boolean isWord(int codePoint) { return Character.isLetterOrDigit(codePoint) || codePoint == '_'; }
}
