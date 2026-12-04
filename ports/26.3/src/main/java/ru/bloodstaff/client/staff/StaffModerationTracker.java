package ru.bloodstaff.client.staff;

import java.util.*;
import ru.bloodstaff.client.config.SanctionSettings;

/** Commands are only intent. A matching, timely system confirmation commits an own action. */
public final class StaffModerationTracker {
    private record Pending(String scope, String actor, StaffActionParser.Kind kind,
            String target, String id, String command, long started, long serial) {}
    private final ArrayDeque<Pending> pending = new ArrayDeque<>();
    private long nextSerial;
    private static final long TIMEOUT = 30_000;
    private static final Set<String> REPORT_END = Set.of("close", "complete", "finish", "resolve",
            "accept", "reject", "confirm", "deny", "valid", "invalid", "true", "false", "yes", "no", "verdict");

    public void sent(String scope, String actor, String command, SanctionSettings settings, long now) {
        expire(now);
        if (scope == null || scope.isBlank() || actor == null || !actor.matches("[A-Za-z0-9_]{1,16}")
                || command == null || command.length() > 256 || command.codePoints().anyMatch(Character::isISOControl)) return;
        String value = command.strip();
        if (value.startsWith("/")) value = value.substring(1);
        if (value.isBlank()) return;
        String[] words = value.split(" +");
        String root = words[0].toLowerCase(Locale.ROOT);
        root = root.substring(root.lastIndexOf(':') + 1);
        int first = 1;
        if (Set.of("libertybans", "lb").contains(root) && words.length > 1) {
            root = words[1].toLowerCase(Locale.ROOT); first = 2;
        }
        StaffActionParser.Kind kind = switch (root) {
            case "ban", "tempban", "ipban", "banip", "tban" -> StaffActionParser.Kind.BAN;
            case "mute", "tempmute", "tmute" -> StaffActionParser.Kind.MUTE;
            case "vmute", "voicemute", "voice_mute", "tempvmute", "vban" -> StaffActionParser.Kind.VOICE_MUTE;
            default -> null;
        };
        String target = "", id = "";
        var configured = settings == null ? Optional.<SanctionCommand.Prepared>empty()
                : SanctionCommand.match("/" + value, settings).filter(p -> !p.removal());
        if (configured.isPresent()) {
            kind = configured.get().kind(); target = configured.get().nickname();
        } else if (kind != null) {
            int index = first;
            while (index < words.length && words[index].startsWith("-")) index++;
            if (index >= words.length || !words[index].matches("[A-Za-z0-9_]{1,16}")) return;
            target = words[index];
        } else if (Set.of("report", "reports", "reportadmin", "reportmanager", "closereport", "reportclose").contains(root)) {
            boolean closing = root.equals("closereport") || root.equals("reportclose");
            for (int i = first; i < words.length; i++) {
                String word = words[i].toLowerCase(Locale.ROOT);
                closing |= REPORT_END.contains(word);
                if (word.matches("#?[0-9]{1,18}")) {
                    if (!id.isEmpty()) return; // A page number plus an ID is ambiguous.
                    id = word.replace("#", "");
                }
            }
            if (!closing || id.isEmpty()) return;
            kind = StaffActionParser.Kind.REPORT;
        } else return;
        for (Pending p : pending)
            if (p.scope.equals(scope) && p.actor.equalsIgnoreCase(actor) && p.command.equals(value)
                    && now >= p.started && now - p.started <= 50) return;
        pending.addLast(new Pending(scope, actor, kind, target, id, value, now, ++nextSerial));
        while (pending.size() > 16) pending.removeFirst();
    }

    public Optional<StaffActionParser.Action> accept(String scope, String actor, String systemText, long now) {
        expire(now);
        if (StaffActionParser.failure(systemText)) { pending.removeIf(p -> p.scope.equals(scope)); return Optional.empty(); }
        var parsed = StaffActionParser.confirmation(systemText);
        if (parsed.isEmpty()) return Optional.empty();
        var action = parsed.get();
        boolean foreign = !action.actor().isEmpty() && !action.actor().equalsIgnoreCase(actor);
        Pending match = null;
        for (Pending p : pending) {
            if (!p.scope.equals(scope) || !p.actor.equalsIgnoreCase(actor) || p.kind != action.kind()) continue;
            boolean targetMatches = p.kind == StaffActionParser.Kind.REPORT
                    ? p.id.equals(action.id()) : p.target.equalsIgnoreCase(action.target());
            if (targetMatches) { match = p; break; }
        }
        if (match == null) return Optional.empty();
        Pending found = match;
        // A second broadcast of the same action cannot consume another queued command.
        pending.removeIf(p -> p.scope.equals(found.scope) && p.actor.equalsIgnoreCase(found.actor)
                && p.kind == found.kind && p.target.equalsIgnoreCase(found.target) && p.id.equals(found.id));
        if (foreign) return Optional.empty();
        return Optional.of(new StaffActionParser.Action(action.kind(), found.actor,
                action.target().isEmpty() ? found.target : action.target(), action.id(), action.fingerprint() + ":intent:" + found.serial));
    }

    private void expire(long now) { pending.removeIf(p -> now < p.started || now - p.started > TIMEOUT); }
    public void clear() { pending.clear(); }
}
