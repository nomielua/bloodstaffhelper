package ru.bloodstaff.client.staff;

import java.util.Objects;

/** Monotonic local timer with a delayed, expiring choice after leaving spectator mode. */
public final class SpectatorClock {
    public static final long JOIN_GRACE_MILLIS = 2000;
    public static final long EXIT_GRACE_MILLIS = 180_000;
    public static final long ANSWER_MILLIS = 20_000;
    private Object world;
    private String scope;
    private long elapsed, last, deadline;
    private long askAt = -1, answerUntil = -1;
    private boolean running, waiting, wasSpectator, retained, completed, stoppedInSpectator;

    public void update(String nextScope, Object nextWorld, boolean spectator, boolean carry, long now) {
        update(nextScope, nextWorld, spectator, carry, now, EXIT_GRACE_MILLIS);
    }
    public void update(String nextScope, Object nextWorld, boolean spectator, boolean carry, long now, long exitGraceMillis) {
        if (nextWorld == null) { disconnect(now); return; }
        boolean changed = world != nextWorld || !Objects.equals(scope, nextScope);
        if (!changed) advance(now);
        if (changed) {
            if (!carry || completed || !Objects.equals(scope, nextScope)) elapsed = 0;
            scope = nextScope; world = nextWorld; last = now; running = false;
            clearDecision(); wasSpectator = false; completed = false; stoppedInSpectator = false;
            waiting = true; deadline = now + JOIN_GRACE_MILLIS;
        }
        if (waiting) {
            if (now > deadline || now == deadline && !spectator) { elapsed = 0; waiting = false; }
            else if (spectator) waiting = false;
        }
        if (!spectator) stoppedInSpectator = false;
        if (spectator && stoppedInSpectator) { last = now; return; }
        if (spectator) {
            if (completed) elapsed = 0;
            completed = false; waiting = false; running = true; wasSpectator = true;
            clearDecision();
        } else {
            if (wasSpectator) {
                wasSpectator = false; retained = false; askAt = now + Math.clamp(exitGraceMillis, 1000, 3_600_000); answerUntil = -1;
            }
            if (askAt >= 0 && !retained && now >= askAt) {
                if (answerUntil < 0) answerUntil = askAt + ANSWER_MILLIS;
                if (now >= answerUntil) finish(false, now);
            }
        }
        last = now;
    }
    private void advance(long now) {
        // A suspended/lagging client must stop at the deadline, not count the entire pause.
        long cutoff = answerUntil >= 0 ? answerUntil : askAt >= 0 ? askAt + ANSWER_MILLIS : Long.MAX_VALUE;
        long until = Math.min(now, cutoff);
        if (running && until >= last) elapsed = Math.min(Long.MAX_VALUE - (until - last), elapsed) + until - last;
        last = now;
    }
    /** Returns false for stale clicks, including a late Yes after the automatic No. */
    public boolean choose(boolean keep, long now) {
        if (!prompting()) return false;
        if (now >= answerUntil) { finish(false, now); return false; }
        finish(keep, now); return true;
    }
    private void finish(boolean keep, long now) {
        advance(now); running = keep; completed = !keep; waiting = false; clearDecision(); retained = keep;
    }
    private void clearDecision() { askAt = answerUntil = -1; retained = false; }
    public void disconnect(long now) {
        if (world != null) advance(now);
        world = null; running = false; waiting = false; wasSpectator = false; clearDecision();
    }
    /** Stops during the grace period, a retained session, or spectator mode without erasing the total. */
    public void stop(long now) {
        advance(now); stoppedInSpectator |= wasSpectator;
        running = waiting = wasSpectator = false; completed = true; clearDecision();
    }
    public void reset() {
        elapsed = 0; running = waiting = wasSpectator = completed = stoppedInSpectator = false;
        world = null; scope = null; last = deadline = 0; clearDecision();
    }
    public long millis() { return elapsed; }
    public boolean running() { return running; }
    public boolean waiting() { return waiting; }
    public boolean exitGrace() { return askAt >= 0 && answerUntil < 0; }
    public boolean prompting() { return answerUntil >= 0; }
    public boolean retained() { return retained; }
    public long responseDeadline() { return answerUntil; }
    public long remainingSeconds(long now) {
        long remaining = (prompting() ? answerUntil : askAt) - now;
        return remaining <= 0 ? 0 : 1 + (remaining - 1) / 1000;
    }
}
