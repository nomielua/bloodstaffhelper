package ru.bloodstaff.client.staff;

import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.hud.FeatureAlerts;
import ru.bloodstaff.client.hud.NotificationSounds;
import ru.bloodstaff.client.modules.ChatMentionHighlight;
import ru.bloodstaff.client.modules.StreamerMode;

/** Optional client staff tools. No moderation commands or automatic punishments are sent. */
public final class StaffModules {
    private record Incoming(Component component, String text, MessageSignature signature, String body, String author, long received) {}
    private static final ArrayDeque<Incoming> PENDING = new ArrayDeque<>();
    private static final SpectatorClock CLOCK = new SpectatorClock();
    private static final StaffCounterStore COUNTERS = new StaffCounterStore();
    private static final StaffModerationTracker MODERATION = new StaffModerationTracker();
    private static final StaffJournalStore JOURNAL = new StaffJournalStore();
    private static final StaffHistoryStore HISTORY = new StaffHistoryStore();
    private static long nextCheckpoint;
    private static boolean offeredRecovery;
    private static final StaffShiftClock SHIFT = new StaffShiftClock();
    private static final StaffPlayerTracker PLAYERS = new StaffPlayerTracker();
    private static final Pattern PREFIX = Pattern.compile("(?:^|\\s)(?:<([A-Za-z0-9_]{1,16})>|([A-Za-z0-9_]{1,16})\\s*[»:>→])\\s*");
    private static Object connection;
    private static String scope = "", phraseConfig = "";
    private static List<String> phrases = List.of(), names = List.of();
    private static long lastNames, lastAlert;
    private static boolean registered;
    private static long lastPlayerScan, lastActivity, lastIdleNotice;
    private static double lastX, lastY, lastZ;
    private static double lastMouseX, lastMouseY;
    private static Object lastScreen;
    private static float lastYaw, lastPitch;
    private static boolean lastSpectator;
    private StaffModules() {}

    public static void register(Path configDirectory) {
        if (registered) return;
        registered = true; HISTORY.initialize(configDirectory); COUNTERS.initialize(configDirectory); JOURNAL.initialize(configDirectory); PLAYERS.initialize(configDirectory);
        ClientReceiveMessageEvents.CHAT.register((display, signed, sender, params, received) -> {
            String author = sender == null ? params.name().getString(64) : sender.name();
            Component body = signed == null ? null : signed.filterMask().isEmpty()
                    ? signed.decoratedContent() : signed.filterMask().applyWithFormatting(signed.signedContent());
            incoming(display, signed == null ? null : signed.signature(), body == null ? null : body.getString(8193), author, false);
        });
        ClientReceiveMessageEvents.GAME.register((display, overlay) -> {
            if (!overlay) incoming(display, null, null, "", true);
        });
    }
    public static void commandSent(String command) {
        if (!true) return;
        var client = Minecraft.getInstance(); var config = BloodStaffClient.config();
        if (client.player == null || client.level == null || client.getConnection() == null) return;
        if (!config.staffStats.enabled && !config.staffWorkspace.journal && !config.staffWorkspace.shifts) return;
        sync(client);
        MODERATION.sent(scope, client.getUser().getName(), command, config.sanctions, now());
    }
    private static void incoming(Component display, MessageSignature signature, String body, String author, boolean system) {
        if (!true) return;
        var client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.getConnection() == null) return;
        sync(client);
        String text = display.getString(8193);
        if (text.length() > 8192) return;
        var c = BloodStaffClient.config();
        if (system && (c.staffStats.enabled || c.staffWorkspace.journal || c.staffWorkspace.shifts)) {
            MODERATION.accept(scope, client.getUser().getName(), text, now()).ifPresent(action -> {
                if (COUNTERS.accept(scope, action, now())) {
                    HISTORY.action(scope,mode(),action,System.currentTimeMillis());
                    if (c.staffWorkspace.journal) JOURNAL.record(scope, action, text, System.currentTimeMillis());
                    if (c.staffWorkspace.shifts) SHIFT.accept(scope, action);
                }
            });
            if (c.staffWorkspace.journal) {
                StaffActionParser.archivedReportId(text).ifPresent(id -> JOURNAL.archive(scope, id, text, System.currentTimeMillis()));
                StaffActionParser.parseRevocation(text).ifPresent(revocation -> JOURNAL.revoke(scope, revocation, System.currentTimeMillis()));
            }
        }
        if ((!c.chatViolations.enabled && !c.nicknameCopy && !(c.sanctions.enabled && c.sanctions.quickSanction)) || StreamerMode.hideChat()) return;
        PENDING.add(new Incoming(display, text, signature, body, author, now()));
        while (PENDING.size() > 32) PENDING.removeFirst();
    }
    public static Component receiveForDisplay(Component original, MessageSignature signature) {
        var client = Minecraft.getInstance(); var c = BloodStaffClient.config();
        if (client.getConnection() == null || StreamerMode.hideChat() || (!c.chatViolations.enabled && !c.nicknameCopy && !(c.sanctions.enabled && c.sanctions.quickSanction))) return original;
        sync(client);
        String text = original.getString(8193); if (text.length() > 8192) return original;
        Incoming found = null;
        for (var it = PENDING.iterator(); it.hasNext();) {
            var next = it.next();
            if (now() - next.received > 2000) { it.remove(); continue; }
            if (next.component == original || Objects.equals(signature, next.signature) && next.text.equals(text)) { found = next; it.remove(); break; }
        }
        if (found == null) return decorateNicknames(original);
        String author = found.author; int from = -1, to = text.length();
        if (found.body != null && !found.body.isEmpty() && found.body.length() <= 8192) from = text.lastIndexOf(found.body);
        if (from >= 0) to = from + found.body.length();
        else {
            var prefix = PREFIX.matcher(text);
            while (prefix.find() && prefix.start() < 128) {
                String candidate = prefix.group(1) == null ? prefix.group(2) : prefix.group(1);
                if (names.stream().anyMatch(name -> name.equalsIgnoreCase(candidate))) { author = candidate; from = prefix.end(); break; }
            }
        }
        Component result = original;
        if (c.chatViolations.enabled && from >= 0 && !author.equalsIgnoreCase(client.getUser().getName())) {
            if (!Objects.equals(phraseConfig, c.chatViolations.phrases)) { phraseConfig = c.chatViolations.phrases; phrases = ViolationMatcher.phrases(phraseConfig); }
            var matches = ViolationMatcher.find(text, phrases, from, to, c.chatViolations.wholeWords);
            if (!matches.isEmpty()) {
                result = ChatMentionHighlight.apply(result, matches, c.chatViolations.highlightColor);
                long now = now();
                if (lastAlert == 0 || now - lastAlert >= c.chatViolations.cooldownSeconds * 1000L) {
                    lastAlert = now;
                    String word = text.substring(matches.getFirst().start(), matches.getFirst().end());
                    FeatureAlerts.push("chatViolations", "match", "en".equals(c.language) ? "Chat violation" : "Нарушение в чате",
                            (author.isBlank() ? "" : author + ": ") + word, "shield");
                    if (c.chatViolations.sound) NotificationSounds.play(client, ru.bloodstaff.client.config.NotificationSoundSettings.Event.CHAT_VIOLATION, 1.2f, .12f);
                }
            }
        }
        if (c.nicknameCopy || c.sanctions.enabled && c.sanctions.quickSanction) {
            var known = new LinkedHashSet<>(names);
            if (author.matches("[A-Za-z0-9_]{1,16}")) known.add(author);
            result = NicknameCopyModule.decorate(result, known);
        }
        return result;
    }
    public static Component decorateNicknames(Component original) {
        var client = Minecraft.getInstance();
        if (client.getConnection() == null || StreamerMode.hideChat()) return original;
        sync(client);
        return NicknameCopyModule.decorate(original, names);
    }
    private static void sync(Minecraft client) {
        if (connection != client.getConnection()) {
            PENDING.clear(); MODERATION.clear(); NicknameCopyModule.clear(); lastAlert = lastNames = 0;
            names = List.of(); connection = client.getConnection();
        }
        if (client.player != null) {
            String server = client.getCurrentServer() == null ? "singleplayer" : client.getCurrentServer().ip.toLowerCase(Locale.ROOT);
            scope = client.player.getUUID() + "@" + server;
        }
        long now = now();
        if (connection != null && (lastNames == 0 || now - lastNames >= 1000)) {
            lastNames = now;
            names = client.getConnection().getOnlinePlayers().stream().limit(512).map(info -> info.getProfile().name()).toList();
        }
    }
    public static void tick(Minecraft client) {
        sync(client);
        var c = BloodStaffClient.config();
        boolean wasPrompting = CLOCK.prompting();
        if (!c.spectatorTimer.enabled) CLOCK.reset();
        else CLOCK.update(scope, client.player == null ? null : client.level, client.player != null && client.player.isSpectator(), c.spectatorTimer.continueAcrossModes, now(), c.spectatorTimer.exitGraceSeconds * 1000L);
        if (!wasPrompting && CLOCK.prompting()) {
            ru.bloodstaff.client.hud.FeatureAlerts.push("spectatorTimer", "continue-" + CLOCK.responseDeadline(),
                    "en".equals(c.language) ? "Tracking mode" : "Режим слежки",
                    "en".equals(c.language) ? "Stay in tracking mode? Open chat and choose in the timer panel."
                            : "Оставлять вас в режиме слежки? Откройте чат и выберите в плашке таймера.", "clock");
        } else if (wasPrompting && !CLOCK.prompting()) ru.bloodstaff.client.hud.FeatureAlerts.clearOwner("spectatorTimer");
        if (!c.nicknameCopy && !(c.sanctions.enabled && c.sanctions.quickSanction)) NicknameCopyModule.clear();
        long monotonicNow = now(), epochNow = System.currentTimeMillis();
        HISTORY.tick(scope,mode(),connected(),CLOCK.running(),monotonicNow,epochNow);
        if(SHIFT.active()&&monotonicNow>=nextCheckpoint){nextCheckpoint=monotonicNow+15_000;HISTORY.checkpoint(SHIFT.snapshot());}
        if(!offeredRecovery&&connected()&&HISTORY.recovery()!=null&&HISTORY.recovery().scope().equals(scope)){
            offeredRecovery=true;
            if(!ru.bloodstaff.client.hud.FeatureAlerts.push("spectatorTimer","shift-recovery","Найдена незавершённая смена","Откройте инструменты стаффа → Смена. Время вне игры не учитывается.","clock"))
                ru.bloodstaff.client.hud.NotificationInbox.record("Смена стаффа","Найдена незавершённая смена","Откройте инструменты стаффа → Смена, чтобы восстановить её. Время вне игры не учитывается.");
        }
        if (SHIFT.active() && (!c.staffWorkspace.shifts || client.player != null && !SHIFT.scope().equals(scope))) finishShift();
        SHIFT.tick(scope, client.player != null && client.level != null && client.getConnection() != null,
                client.player != null && client.player.isSpectator(), monotonicNow);
        if (client.player != null && client.level != null && client.getConnection() != null) {
            if (c.staffWorkspace.reminders && !StreamerMode.hideChat()) for (var reminder : PLAYERS.due(scope, epochNow)) {
                playerNotice(client, reminder.nickname(), reminder.text());
                NotificationSounds.play(client, ru.bloodstaff.client.config.NotificationSoundSettings.Event.REMINDER, 1, 0);
            }
            if (monotonicNow - lastPlayerScan >= 1000) {
                lastPlayerScan = monotonicNow;
                if (c.staffWorkspace.returns) for (String name : PLAYERS.updateVisible(scope, client.level, names)) {
                    if (!StreamerMode.hideChat()) { playerNotice(client, name, "en".equals(c.language)
                            ? "Appeared in this mode's player list" : "Появился в списке игроков текущего режима");
                        NotificationSounds.play(client, ru.bloodstaff.client.config.NotificationSoundSettings.Event.PLAYER_RETURN, 1, 0);
                    }
                }
                else PLAYERS.resetVisibleBaseline();
            }
            String observed = "";
            if (c.staffWorkspace.observations && client.player.isSpectator()
                    && client.getCameraEntity() instanceof net.minecraft.world.entity.player.Player player && player != client.player
                    && names.stream().anyMatch(n -> n.equalsIgnoreCase(player.getGameProfile().name()))) observed = player.getGameProfile().name();
            PLAYERS.observe(scope, observed, monotonicNow, epochNow);
            boolean moved = client.player.getX() != lastX || client.player.getY() != lastY || client.player.getZ() != lastZ
                    || client.player.getYRot() != lastYaw || client.player.getXRot() != lastPitch || client.gui.screen() != lastScreen
                    || client.mouseHandler.xpos() != lastMouseX || client.mouseHandler.ypos() != lastMouseY;
            if (moved || lastActivity == 0) lastActivity = monotonicNow;
            lastX = client.player.getX(); lastY = client.player.getY(); lastZ = client.player.getZ();
            lastYaw = client.player.getYRot(); lastPitch = client.player.getXRot(); lastSpectator = client.player.isSpectator();
            lastMouseX = client.mouseHandler.xpos(); lastMouseY = client.mouseHandler.ypos(); lastScreen = client.gui.screen();
            if (c.staffWorkspace.shifts && SHIFT.active() && !SHIFT.paused() && c.staffWorkspace.idleMinutes > 0
                    && monotonicNow - lastActivity >= c.staffWorkspace.idleMinutes * 60_000L
                    && monotonicNow - lastIdleNotice >= c.staffWorkspace.idleMinutes * 60_000L && !StreamerMode.hideChat()) {
                lastIdleNotice = monotonicNow;
                client.gui.hud.getChat().addClientSystemMessage(Component.literal("[BloodStaff] " + ("en".equals(c.language)
                        ? "No activity detected. You can pause your shift in Staff workspace."
                        : "Давно нет активности. Можно поставить смену на паузу в инструментах стаффа.")));
            }
        }
        while (!PENDING.isEmpty() && now() - PENDING.getFirst().received > 2000) PENDING.removeFirst();
    }
    public static SpectatorClock clock() { return CLOCK; }
    public static void stopTimer() {
        CLOCK.stop(now());
        ru.bloodstaff.client.hud.FeatureAlerts.clearOwner("spectatorTimer");
    }
    public static StaffCounterStore.Counts counters() { return COUNTERS.snapshot(scope); }
    public static void resetCounters() { COUNTERS.reset(scope); }
    public static StaffJournalStore journal() { return JOURNAL; }
    public static StaffShiftClock shift() { return SHIFT; }
    public static StaffHistoryStore history(){return HISTORY;}
    public static boolean recoveryAvailable(){return !SHIFT.active()&&HISTORY.recovery()!=null&&HISTORY.recovery().scope().equals(scope);}
    public static boolean recoverShift(){
        if(!connected()||!BloodStaffClient.config().staffWorkspace.shifts||!recoveryAvailable())return false;
        boolean restored=SHIFT.restore(HISTORY.recovery(),now());if(restored)HISTORY.checkpoint(SHIFT.snapshot());return restored;
    }
    public static void discardRecovery(){HISTORY.checkpoint(null);}
    private static String cachedMode="Сервер";
    private static long modeChecked;
    private static Object modeWorld;
    public static String mode(){
        var mc=Minecraft.getInstance();long now=now();
        if(modeWorld==mc.level&&now-modeChecked<1000)return cachedMode;
        modeWorld=mc.level;modeChecked=now;cachedMode=resolveMode();return cachedMode;
    }
    private static String resolveMode(){
        var mc=Minecraft.getInstance();if(mc.level==null)return "Сервер";
        var objective=mc.level.getScoreboard().getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
        String raw=objective==null?"":objective.getDisplayName().getString();
        if(objective!=null)for(var line:mc.level.getScoreboard().listPlayerScores(objective).stream().limit(32).toList()) {
            if(!line.isHidden()) {
                var team=mc.level.getScoreboard().getPlayersTeam(line.owner());
                raw+=" "+net.minecraft.world.scores.PlayerTeam.formatNameForTeam(team,Component.literal(line.owner())).getString();
            }
        }
        return StaffMode.detect(raw,mc.getCurrentServer()==null?"Одиночная игра":mc.getCurrentServer().ip.toLowerCase(Locale.ROOT));
    }

    public static StaffPlayerTracker players() { return PLAYERS; }
    public static String scope() { return scope; }
    public static boolean connected() { return Minecraft.getInstance().player != null && Minecraft.getInstance().getConnection() != null; }
    public static boolean startShift() {
        if (!BloodStaffClient.config().staffWorkspace.shifts || !connected()) return false;
        sync(Minecraft.getInstance());
        boolean started = SHIFT.start(scope,now(),System.currentTimeMillis());
        if (started) {lastActivity = lastIdleNotice = now();HISTORY.checkpoint(SHIFT.snapshot());}
        return started;
    }
    public static void pauseShift(boolean pause) { SHIFT.pause(pause,now()); lastActivity = now(); }
    public static StaffShiftClock.Summary finishShift() {
        var summary = SHIFT.finish(now(),System.currentTimeMillis()); JOURNAL.finishShift(summary); if(summary!=null)HISTORY.checkpoint(null); return summary;
    }
    public static String statusLabel() {
        boolean en = "en".equals(BloodStaffClient.config().language);
        return (lastSpectator ? (en ? "Spectator" : "Наблюдение") : (en ? "Staff" : "Стафф"))
                + (SHIFT.active() ? " · " + (SHIFT.paused() ? (en ? "Break" : "Перерыв") : (en ? "Shift" : "Смена")) : "");
    }
    private static void playerNotice(Minecraft client, String nickname, String message) {
        client.gui.hud.getChat().addClientSystemMessage(Component.literal("[BloodStaff] " + nickname + ": " + message)
                .withStyle(style -> style.withClickEvent(new net.minecraft.network.chat.ClickEvent.CopyToClipboard(nickname))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("en".equals(BloodStaffClient.config().language)
                                ? "Click to copy nickname" : "Нажми, чтобы скопировать ник")))));
    }
    public static void disconnected() {
        MODERATION.clear();
        CLOCK.disconnect(now()); SHIFT.disconnect(now()); PLAYERS.disconnect(now(),System.currentTimeMillis());
        PENDING.clear(); NicknameCopyModule.clear(); connection = null; lastNames = lastAlert = lastActivity = lastPlayerScan = 0; lastSpectator = false;
    }
    public static void close() { if (SHIFT.active()) finishShift(); PLAYERS.disconnect(now(),System.currentTimeMillis()); COUNTERS.flush(); JOURNAL.flush(); PLAYERS.flush(); HISTORY.flush(); }
    private static long now() { return System.nanoTime() / 1_000_000L; }
}
