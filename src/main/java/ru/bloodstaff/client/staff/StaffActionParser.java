package ru.bloodstaff.client.staff;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Confirmed server messages, anchored before player chat and matched to the local actor. */
public final class StaffActionParser {
    public enum Kind { BAN, MUTE, VOICE_MUTE, REPORT }
    public record Action(Kind kind, String actor, String target, String id, String fingerprint) {}
    public record Revocation(Kind kind, String actor, String target, String id, String confirmation) {}
    private static final String NAME = "([A-Za-z0-9_]{1,16})";
    private static final String CLOCK = "^(?:\\[\\d{1,2}:\\d{2}(?::\\d{2})?]\\s*)?";
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL;
    private static final Pattern PUNISHMENT = Pattern.compile(CLOCK + "LibertyBans\\s*[»›>]\\s*" + NAME
            + "\\s+(забанил|заблокировал|заглушил)(?:\\s+игрок[ау])?\\s+" + NAME + "(?=\\s|$).*$", FLAGS);
    private static final Pattern VOICE = Pattern.compile(CLOCK + NAME
            + "\\s+выдал голосовой мут игроку\\s+" + NAME + "(?=\\s|$).*$", FLAGS);
    private static final Pattern REPORT = Pattern.compile(CLOCK + "BLOODSTONE\\s*[»›>]\\s*" + NAME
            + "\\s+закрыл жалобу\\s+#([0-9]{1,18})\\s+на\\s+" + NAME + "(?=\\s|$).*$", FLAGS);
    private static final Pattern PROCESSED_REPORT = Pattern.compile(CLOCK + "BLOODSTONE\\s*[»›>]\\s*" + NAME
            + "\\s+обработал жалобу\\s+#([0-9]{1,18})\\s+как\\s+(?:ложную|верную|обоснованную)(?=\\s|[.!]|$).*$", FLAGS);
    private static final Pattern ARCHIVED_REPORT = Pattern.compile(CLOCK + "BLOODSTONE\\s*[»›>]\\s*Жалоба\\s+#([0-9]{1,18})\\s+отправлена в архив[.!]?$", FLAGS);
    private static final Pattern REVOKE = Pattern.compile(CLOCK + "LibertyBans\\s*[»›>]\\s*" + NAME
            + "\\s+(разбанил|размутил|снял бан с|снял мут с)(?:\\s+игрок[ау])?\\s+" + NAME + "(?=\\s|$).*$", FLAGS);
    private static final Pattern REVOKE_VOICE = Pattern.compile(CLOCK + NAME
            + "\\s+снял голосовой мут (?:с игрока|игроку)\\s+" + NAME + "(?=\\s|$).*$", FLAGS);
    private static final String DECOR = "(?:[\\p{Co}\\p{So}\\uFE0F]+\\s*)*";
    private static final Pattern PASSIVE_PUNISHMENT = Pattern.compile(CLOCK + "LibertyBans\\s*[»›>]\\s*" + DECOR
            + "(?:Игрок\\s+)?" + NAME + "\\s+(заблокирован|забанен|заглуш[её]н)(?=\\s|[.!]|$).*$", FLAGS);
    private static final Pattern PASSIVE_VOICE = Pattern.compile(CLOCK + "(?:BLOODSTONE\\s*[»›>]\\s*)?Игроку\\s+"
            + DECOR + NAME + "\\s+запрещено говорить[.!](?:\\s.*)?$", FLAGS);
    private static final Pattern COMPLETED_REPORT = Pattern.compile(CLOCK + "BLOODSTONE\\s*[»›>]\\s*Жалоба\\s+#([0-9]{1,18})\\s+"
            + "(?:завершена и )?отправлена в архив(?: как (?:верная|ложная|обоснованная))?[.!]?$", FLAGS);
    private static final Pattern FAILURE = Pattern.compile(CLOCK + "(?:(?:LibertyBans|BLOODSTONE)\\s*[»›>]\\s*)?"
            + "(?:У вас (?:нету?|недостаточно) прав(?:а)?.*|Недостаточно прав[.!]?|You (?:do not|don't) have permission.*"
            + "|(?:Игрок|Player) [A-Za-z0-9_]{1,16} (?:не найден|not found).*|Этот игрок уже (?:забанен|заглуш[её]н|заблокирован).*)$", FLAGS);
    private static final Pattern PLUGIN_FAILURE = Pattern.compile(CLOCK + "(?:LibertyBans\\s*[»›>]\\s*)?"
            + "(?:[A-Za-z0-9_]{1,16} (?:уже (?:заблокирован|забанен|заглуш[её]н)|cannot be (?:banned|muted)|is already (?:banned|muted)).*"
            + "|У игрока [A-Za-z0-9_]{1,16} уже есть голосовой мут.*"
            + "|(?:Неизвестная(?: или неполная)? команда|Unknown(?: or incomplete)? command).*"
            + "|Вам нельзя (?:банить|мутить|заглушать|блокировать).*"
            + "|Некорректный срок[.!].*|Операцию не удалось подтвердить[.!].*"
            + "|Подождите перед следующей командой модерации[.!].*"
            + "|Плагин запускается или перезагружается[.!].*)$", FLAGS);
    private static final Pattern ID = Pattern.compile("(?:^|[\\s·])#([0-9]{1,18})(?:\\s|$)");
    private StaffActionParser() {}

    /** Actorless lines require command correlation; parse() alone never assigns them to anyone. */
    public static Optional<Action> parse(String incoming, String localName) {
        if (localName == null || !localName.matches("[A-Za-z0-9_]{1,16}")) return Optional.empty();
        return confirmation(incoming).filter(a -> a.actor().equalsIgnoreCase(localName));
    }
    public static Optional<Action> confirmation(String incoming) {
        if (incoming == null || incoming.length() > 8192) return Optional.empty();
        String text = clean(incoming);
        var report = REPORT.matcher(text);
        if (report.matches()) return event(Kind.REPORT, report.group(1), report.group(3), report.group(2), text);
        var processed = PROCESSED_REPORT.matcher(text);
        if (processed.matches()) return event(Kind.REPORT, processed.group(1), "", processed.group(2), text);
        var voice = VOICE.matcher(text);
        if (voice.matches()) return event(Kind.VOICE_MUTE, voice.group(1), voice.group(2), id(text), text);
        var punishment = PUNISHMENT.matcher(text);
        if (punishment.matches()) return event(punishment.group(2).equalsIgnoreCase("заглушил") ? Kind.MUTE : Kind.BAN,
                punishment.group(1), punishment.group(3), id(text), text);
        var passive = PASSIVE_PUNISHMENT.matcher(text);
        if (passive.matches()) return event(passive.group(2).toLowerCase(Locale.ROOT).startsWith("заглуш") ? Kind.MUTE : Kind.BAN,
                "", passive.group(1), id(text), text);
        var passiveVoice = PASSIVE_VOICE.matcher(text);
        if (passiveVoice.matches()) return event(Kind.VOICE_MUTE, "", passiveVoice.group(1), id(text), text);
        var completed = COMPLETED_REPORT.matcher(text);
        if (completed.matches()) return event(Kind.REPORT, "", "", completed.group(1), text);
        return Optional.empty();
    }
    public static boolean failure(String incoming) {
        return incoming != null && incoming.length() <= 8192 && (FAILURE.matcher(clean(incoming)).matches() || PLUGIN_FAILURE.matcher(clean(incoming)).matches());
    }
    /** An actorless archive line may enrich a previously confirmed own report, never create one. */
    public static Optional<String> archivedReportId(String incoming) {
        if (incoming == null || incoming.length() > 8192) return Optional.empty();
        var m = ARCHIVED_REPORT.matcher(clean(incoming));
        return m.matches() ? Optional.of(m.group(1)) : Optional.empty();
    }
    public static Optional<Revocation> parseRevocation(String incoming) {
        if (incoming == null || incoming.length() > 8192) return Optional.empty();
        String text = clean(incoming);
        var m = REVOKE.matcher(text);
        if (m.matches()) return Optional.of(new Revocation(m.group(2).toLowerCase(Locale.ROOT).contains("мут") ? Kind.MUTE : Kind.BAN,
                m.group(1), m.group(3), id(text), text));
        m = REVOKE_VOICE.matcher(text);
        return m.matches() ? Optional.of(new Revocation(Kind.VOICE_MUTE, m.group(1), m.group(2), id(text), text)) : Optional.empty();
    }
    public static String reason(String text) {
        if (text == null) return "";
        var m = Pattern.compile("(?:по причине\\s+|Причина:\\s*|с вердиктом:\\s*)(.*)", FLAGS).matcher(clean(text));
        return m.find() ? m.group(1).strip() : "";
    }
    private static String clean(String text) { return text.replaceAll("(?i)§[0-9a-fk-orx]", "").replace('\u00a0', ' ').replaceAll("\\s+", " ").strip(); }
    private static Optional<Action> event(Kind kind, String actor, String target, String id, String text) {
        return Optional.of(new Action(kind, actor, target, id,
                text.replaceFirst("^\\[\\d{1,2}:\\d{2}(?::\\d{2})?]\\s*", "").toLowerCase(Locale.ROOT)));
    }
    private static String id(String text) { var m = ID.matcher(text); String result = ""; while (m.find()) result = m.group(1); return result; }
}
