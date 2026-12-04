package ru.bloodstaff.client.staff;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;

/** Reminders and observation notes are local. Returns use only the visible, current-mode player list. */
public final class StaffPlayerTracker {
    public record Reminder(String id, String scope, String nickname, String text, long dueAt) {}
    public record Watch(String scope, String nickname) {}
    public record Observation(String scope, String nickname, long startedAt, long millis) {}
    private static final class Data {
        ArrayList<Reminder> reminders = new ArrayList<>();
        ArrayList<Watch> watches = new ArrayList<>();
        ArrayList<Observation> observations = new ArrayList<>();
    }
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private Data data = new Data();
    private Path file;
    private Object world;
    private String scope = "", visibleScope = "", observed = "";
    private Set<String> online;
    private long observedSince, observedMillis, last;
    private final java.util.concurrent.ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        var t = new Thread(r, "BloodStaff player notes"); t.setDaemon(true); return t;
    });
    public void initialize(Path directory) {
        file = directory.resolve("bloodstaff/staff-players.json");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return;
        try {
            if (Files.size(file) > 2 * 1024 * 1024) throw new IllegalArgumentException("Player notes too large");
            var read = JSON.fromJson(Files.readString(file), Data.class);
            if (read == null || read.reminders == null || read.watches == null || read.observations == null
                    || read.reminders.size() > 128 || read.watches.size() > 128 || read.observations.size() > 500) throw new IllegalArgumentException("Invalid player notes");
            read.reminders.removeIf(r -> r == null || r.id == null || !validScope(r.scope) || !validName(r.nickname)
                    || r.text == null || r.text.length() > 500 || r.dueAt <= 0);
            read.watches.removeIf(w -> w == null || !validScope(w.scope) || !validName(w.nickname));
            read.observations.removeIf(o -> o == null || !validScope(o.scope) || !validName(o.nickname) || o.millis < 0 || o.startedAt <= 0);
            data = read;
        } catch (Exception failure) {
            org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not read staff player notes; preserving original", failure);
            try { Files.copy(file,file.resolveSibling("staff-players-invalid-" + System.currentTimeMillis() + ".json")); }
            catch (Exception ignored) { }
        }
    }
    public boolean remind(String currentScope, String nickname, String text, long dueAt) {
        if (!validScope(currentScope) || !validName(nickname) || text == null || text.isBlank() || text.length() > 500
                || dueAt <= 0 || data.reminders.size() >= 128) return false;
        data.reminders.add(new Reminder(UUID.randomUUID().toString(),currentScope,nickname,text,dueAt)); save(); return true;
    }
    public List<Reminder> due(String currentScope, long epochNow) {
        var result = data.reminders.stream().filter(r -> r.scope.equals(currentScope) && r.dueAt <= epochNow).toList();
        if (!result.isEmpty()) { data.reminders.removeAll(result); save(); }
        return result;
    }
    public List<Reminder> reminders(String currentScope) {
        return data.reminders.stream().filter(r -> r.scope.equals(currentScope)).sorted(Comparator.comparingLong(Reminder::dueAt)).toList();
    }
    public boolean removeReminder(String currentScope, String id) {
        boolean changed = data.reminders.removeIf(r -> r.scope.equals(currentScope) && r.id.equals(id)); if (changed) save(); return changed;
    }
    public boolean watch(String currentScope, String nickname) {
        if (!validScope(currentScope) || !validName(nickname) || data.watches.size() >= 128) return false;
        if (data.watches.stream().anyMatch(w -> w.scope.equals(currentScope) && w.nickname.equalsIgnoreCase(nickname))) return false;
        data.watches.add(new Watch(currentScope,nickname)); save(); return true;
    }
    public void unwatch(String currentScope, String nickname) {
        if (data.watches.removeIf(w -> w.scope.equals(currentScope) && w.nickname.equalsIgnoreCase(nickname))) save();
    }
    public List<Watch> watches(String currentScope) { return data.watches.stream().filter(w -> w.scope.equals(currentScope)).toList(); }
    public List<String> updateVisible(String currentScope, Object currentWorld, Collection<String> visibleNames) {
        Set<String> next = new HashSet<>();
        for (String name : visibleNames) if (validName(name)) next.add(name.toLowerCase(Locale.ROOT));
        var returned = new ArrayList<String>();
        // The first list after joining or changing mode establishes a baseline; it isn't a return event.
        if (online != null && world == currentWorld && visibleScope.equals(currentScope)) {
            for (var watch : data.watches) if (watch.scope.equals(currentScope)) {
                String key = watch.nickname.toLowerCase(Locale.ROOT);
                if (next.contains(key) && !online.contains(key)) returned.add(watch.nickname);
            }
        }
        world = currentWorld; visibleScope = currentScope; online = next; return returned;
    }
    public void observe(String currentScope, String nickname, long monotonicNow, long epochNow) {
        if (!validName(nickname)) nickname = "";
        if (!observed.isEmpty() && monotonicNow >= last) observedMillis += Math.min(5000,monotonicNow-last);
        if (!scope.equals(currentScope) || !observed.equalsIgnoreCase(nickname)) {
            finishObservation(); scope = currentScope; observed = nickname; observedSince = epochNow; observedMillis = 0;
        }
        last = monotonicNow;
    }
    private void finishObservation() {
        if (observed.isEmpty() || observedMillis <= 0 || !validScope(scope)) return;
        data.observations.add(new Observation(scope,observed,observedSince,observedMillis));
        while (data.observations.size() > 500) data.observations.removeFirst(); save();
    }
    public List<Observation> observations(String currentScope) {
        var result = new ArrayList<Observation>();
        if (!observed.isEmpty() && scope.equals(currentScope)) result.add(new Observation(scope,observed,observedSince,observedMillis));
        data.observations.reversed().stream().filter(o -> o.scope.equals(currentScope)).forEach(result::add); return List.copyOf(result);
    }
    public void disconnect(long monotonicNow, long epochNow) {
        observe(scope,"",monotonicNow,epochNow); world = null; online = null;
    }
    public void resetVisibleBaseline() { world = null; online = null; }
    private static boolean validName(String name) { return name != null && name.matches("[A-Za-z0-9_]{1,16}"); }
    private static boolean validScope(String value) { return value != null && !value.isBlank() && value.length() <= 320; }
    private void save() {
        if (file == null) return;
        String text = JSON.toJson(data); Path destination = file;
        writer.execute(() -> {
            try {
                Files.createDirectories(destination.getParent());
                Path temp = Files.createTempFile(destination.getParent(),".staff-players-",".tmp");
                try {
                    Files.writeString(temp,text);
                    try { Files.move(temp,destination,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
                    catch (AtomicMoveNotSupportedException ignored) { Files.move(temp,destination,StandardCopyOption.REPLACE_EXISTING); }
                } finally { Files.deleteIfExists(temp); }
            } catch (Exception failure) { org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not save staff player notes",failure); }
        });
    }
    public void flush() {
        try { writer.submit(() -> {}).get(); }
        catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        catch (java.util.concurrent.ExecutionException error) { throw new IllegalStateException(error); }
    }
}
