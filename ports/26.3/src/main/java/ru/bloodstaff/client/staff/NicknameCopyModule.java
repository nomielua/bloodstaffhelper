package ru.bloodstaff.client.staff;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.modules.ChatMentionMatcher;
import ru.bloodstaff.client.modules.StreamerMode;

/** Local chat click capabilities: nicknames are copied only after an explicit click. */
public final class NicknameCopyModule {
    public static final Identifier EVENT = Identifier.fromNamespaceAndPath("bloodstaff", "copy_nickname");
    private record Link(String name, Object connection) {}
    private record Match(int start, int end, String name) {}
    private record Span(int start, String text, Style style) {}
    private static final Map<ClickEvent, Link> LINKS = new HashMap<>();
    private static final Map<String, ClickEvent> NAME_EVENTS = new HashMap<>();
    private static final ArrayDeque<ClickEvent> ORDER = new ArrayDeque<>();
    private NicknameCopyModule() {}

    public static Component decorate(Component original, Collection<String> names) {
        if ((!BloodStaffClient.config().nicknameCopy && !quickEnabled()) || StreamerMode.hideChat()) return original;
        // Inline player heads can contribute a glyph only to the styled visitor.
        // Match and slice the same rendered stream so all character offsets agree.
        var spans = new ArrayList<Span>(); var plain = new StringBuilder(); boolean[] overflow = {false};
        original.visit((style, text) -> {
            if (text.length() > 8192 - plain.length()) { overflow[0] = true; return Optional.of(Boolean.TRUE); }
            spans.add(new Span(plain.length(), text, style)); plain.append(text); return Optional.<Boolean>empty();
        }, Style.EMPTY);
        if (overflow[0]) return original;
        String expected = plain.toString();
        var matches = new ArrayList<Match>();
        for (String name : names) {
            if (name == null || !name.matches("[A-Za-z0-9_]{1,16}")) continue;
            for (var r : ChatMentionMatcher.find(expected, name, 0, expected.length())) {
                int start = expected.charAt(r.start()) == '@' ? r.start() + 1 : r.start();
                matches.add(new Match(start, r.end(), name));
                if (matches.size() >= 64) break;
            }
            if (matches.size() >= 64) break;
        }
        matches.sort(Comparator.comparingInt(Match::start));
        if (matches.isEmpty()) return original;
        var distinct = new ArrayList<Match>();
        for (var match : matches) if (distinct.isEmpty() || match.start >= distinct.getLast().end) distinct.add(match);
        var events = new ArrayList<ClickEvent>();
        Object connection = Minecraft.getInstance().getConnection();
        for (Match match : distinct) {
            String key = match.name.toLowerCase(Locale.ROOT);
            ClickEvent event = NAME_EVENTS.get(key);
            Link known = event == null ? null : LINKS.get(event);
            if (known == null || known.connection != connection || !known.name.equals(match.name)) {
                event = new ClickEvent.Custom(EVENT, Optional.of(net.minecraft.nbt.StringTag.valueOf(UUID.randomUUID().toString())));
                NAME_EVENTS.put(key, event); LINKS.put(event, new Link(match.name, connection)); ORDER.add(event);
            }
            events.add(event);
        }
        while (ORDER.size() > 2048) { ClickEvent expired = ORDER.removeFirst(); Link link = LINKS.remove(expired);
            if (link != null) NAME_EVENTS.remove(link.name.toLowerCase(Locale.ROOT), expired); }
        var result = Component.empty(); int index = 0; boolean changed = false;
        for (Span span : spans) {
            int local = 0;
            while (local < span.text.length()) {
                int absolute = span.start + local;
                while (index < distinct.size() && distinct.get(index).end <= absolute) index++;
                Match match = index < distinct.size() ? distinct.get(index) : null;
                boolean inside = match != null && absolute >= match.start;
                int boundary = match == null ? span.start + span.text.length() : inside ? match.end : match.start;
                int end = Math.min(span.text.length(), boundary - span.start);
                if (end <= local) return original;
                Style style = span.style;
                if (inside) style = style.withClickEvent(events.get(index)).withHoverEvent(new HoverEvent.ShowText(
                        Component.literal("en".equals(BloodStaffClient.config().language) ? (quickEnabled() ? "Alt + click: punishment draft · Click: copy nickname" : "Click: copy nickname") : (quickEnabled() ? "Alt + ЛКМ: черновик наказания · ЛКМ: скопировать ник" : "ЛКМ: скопировать ник"))));
                changed |= !style.equals(span.style);
                result.append(Component.literal(span.text.substring(local, end)).setStyle(style)); local = end;
            }
        }
        return changed ? result : original;
    }
    public static boolean clicked(Style style, boolean insertion) {
        if (style == null || !(style.getClickEvent() instanceof ClickEvent.Custom event) || !EVENT.equals(event.id())) return false;
        if (insertion) return style.getInsertion() == null;
        var client = Minecraft.getInstance(); Link link = LINKS.get(event);
        if (!true) return true;
        if (quickEnabled() && !StreamerMode.hideChat() && link != null && link.connection == client.getConnection()
                && (com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LALT)
                    || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RALT))) {
            SanctionModules.openQuick(client.gui.screen(),link.name); return true;
        }
        if (BloodStaffClient.config().nicknameCopy && !StreamerMode.hideChat() && link != null && link.connection == client.getConnection()) {
            client.keyboardHandler.setClipboard(link.name);
            if (client.player != null) client.gui.hud.setOverlayMessage(Component.literal(
                    ("en".equals(BloodStaffClient.config().language) ? "Copied: " : "Скопировано: ") + link.name),false);
        }
        return true;
    }
    private static boolean quickEnabled() { return BloodStaffClient.config().sanctions.enabled && BloodStaffClient.config().sanctions.quickSanction; }
    public static void clear() { LINKS.clear(); ORDER.clear(); NAME_EVENTS.clear(); }
}
