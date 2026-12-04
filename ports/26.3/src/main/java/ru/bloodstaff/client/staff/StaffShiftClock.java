package ru.bloodstaff.client.staff;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Counts only connected time in the selected account/server. Work includes spectator time. */
public final class StaffShiftClock {
    public record Summary(String scope, long startedAt, long endedAt, long workMillis,
                          long spectatorMillis, long breakMillis, long bans, long mutes, long voiceMutes, long reports) {
        public String report() {
            var date = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());
            return "BloodStaff · Смена " + date.format(Instant.ofEpochMilli(startedAt))
                    + (endedAt > 0 ? " — " + date.format(Instant.ofEpochMilli(endedAt)) : " (идёт)")
                    + "\nРабота: " + duration(workMillis) + " · Наблюдение: " + duration(spectatorMillis)
                    + " · Перерыв: " + duration(breakMillis) + "\nБаны: " + bans + " · Муты: " + mutes
                    + " · Войсмуты: " + voiceMutes + " · Закрытые жалобы: " + reports;
        }
    }
    private String scope = "";
    private long started, last, work, spectator, breaks, bans, mutes, voiceMutes, reports;
    private boolean active, paused, connected, watching;
    public boolean start(String nextScope, long monotonicNow, long epochNow) {
        if (active || nextScope == null || nextScope.isBlank()) return false;
        scope = nextScope; started = epochNow; last = monotonicNow;
        work = spectator = breaks = bans = mutes = voiceMutes = reports = 0;
        active = true; paused = connected = watching = false; return true;
    }
    public static boolean validRecovery(Summary s) {
        return s!=null&&s.scope()!=null&&!s.scope().isBlank()&&s.scope().length()<=320&&s.startedAt()>0&&s.endedAt()==0
            &&s.workMillis()>=0&&s.spectatorMillis()>=0&&s.spectatorMillis()<=s.workMillis()&&s.breakMillis()>=0
            &&s.bans()>=0&&s.mutes()>=0&&s.voiceMutes()>=0&&s.reports()>=0;
    }
    public boolean restore(Summary s,long now) {
        if(active||!validRecovery(s))return false;
        scope=s.scope();started=s.startedAt();work=s.workMillis();spectator=s.spectatorMillis();breaks=s.breakMillis();
        bans=s.bans();mutes=s.mutes();voiceMutes=s.voiceMutes();reports=s.reports();
        last=now;active=true;paused=connected=watching=false;return true;
    }
    public void tick(String currentScope, boolean online, boolean spectating, long now) {
        advance(now);
        connected = active && online && Objects.equals(scope, currentScope);
        watching = connected && spectating;
    }
    private void advance(long now) {
        if (active && connected && now >= last) {
            // A suspended client must not turn hours of absence into staff work.
            long delta = Math.min(5000, now - last);
            if (paused) breaks += delta;
            else { work += delta; if (watching) spectator += delta; }
        }
        last = now;
    }
    public void pause(boolean value, long now) { advance(now); if (active) paused = value; }
    public void disconnect(long now) { advance(now); connected = watching = false; }
    public void accept(String currentScope, StaffActionParser.Action action) {
        if (!active || !Objects.equals(scope, currentScope) || action == null) return;
        switch (action.kind()) { case BAN -> bans++; case MUTE -> mutes++; case VOICE_MUTE -> voiceMutes++; case REPORT -> reports++; }
    }
    public Summary snapshot() { return new Summary(scope, started, 0, work, spectator, breaks, bans, mutes, voiceMutes, reports); }
    public Summary finish(long monotonicNow, long epochNow) {
        if (!active) return null;
        advance(monotonicNow);
        var result = new Summary(scope, started, epochNow, work, spectator, breaks, bans, mutes, voiceMutes, reports);
        active = connected = watching = paused = false; return result;
    }
    public boolean active() { return active; }
    public boolean paused() { return paused; }
    public String scope() { return scope; }
    public static String duration(long millis) {
        long s = Math.max(0, millis) / 1000;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }
}
