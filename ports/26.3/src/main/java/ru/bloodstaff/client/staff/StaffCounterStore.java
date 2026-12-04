package ru.bloodstaff.client.staff;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;

/** Local account/server counters, separate from portable appearance and configuration profiles. */
public final class StaffCounterStore {
    public static final class Counts {
        public long bans, mutes, voiceMutes, reports;
        public LinkedHashSet<String> ids = new LinkedHashSet<>();
        public Counts copy() { var c = new Counts(); c.bans=bans; c.mutes=mutes; c.voiceMutes=voiceMutes; c.reports=reports; return c; }
    }
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final class Data { LinkedHashMap<String, Counts> servers = new LinkedHashMap<>(); }
    private final LinkedHashMap<String, Long> recent = new LinkedHashMap<>();
    private final java.util.concurrent.ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        var t = new Thread(r, "BloodStaff staff counters"); t.setDaemon(true); return t;
    });
    private Data data = new Data();
    private Path file;

    public void initialize(Path configDirectory) {
        file = configDirectory.resolve("bloodstaff/staff-counters.json");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return;
        try {
            if (Files.size(file) > 2 * 1024 * 1024) throw new IllegalArgumentException("Staff counters too large");
            Data read = JSON.fromJson(Files.readString(file), Data.class);
            if (read == null || read.servers == null || read.servers.size() > 64) throw new IllegalArgumentException("Invalid staff counters");
            var safe = new Data();
            read.servers.forEach((key, counts) -> {
                if (key == null || key.length() > 320 || counts == null) return;
                counts.bans = bound(counts.bans); counts.mutes = bound(counts.mutes);
                counts.voiceMutes = bound(counts.voiceMutes); counts.reports = bound(counts.reports);
                var ids = new LinkedHashSet<String>();
                if (counts.ids != null) for (String id : counts.ids) {
                    if (id != null && id.length() <= 64) ids.add(id);
                    if (ids.size() >= 256) break;
                }
                counts.ids = ids; safe.servers.put(key, counts);
            });
            data = safe;
        } catch (Exception failure) {
            org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not read local staff counters; keeping the original file", failure);
            try { Files.copy(file, file.resolveSibling("staff-counters-invalid-" + System.currentTimeMillis() + ".json")); }
            catch (Exception ignored) { }
        }
    }
    private static long bound(long number) { return Math.clamp(number, 0, 1_000_000_000L); }
    public Counts snapshot(String scope) { Counts c = data.servers.get(scope); return c == null ? new Counts() : c.copy(); }
    public boolean accept(String scope, StaffActionParser.Action action, long now) {
        if (scope == null || scope.isBlank() || scope.length() > 320 || action == null) return false;
        if (!data.servers.containsKey(scope) && data.servers.size() >= 64) return false;
        Counts c = data.servers.computeIfAbsent(scope, key -> new Counts());
        String id = action.id().isEmpty() ? "" : action.kind() + ":" + action.id();
        if (!id.isEmpty() && c.ids.contains(id)) return false;
        String key = scope + ':' + action.fingerprint();
        recent.entrySet().removeIf(e -> now - e.getValue() > 10_000 || now < e.getValue());
        if (recent.containsKey(key)) return false;
        recent.put(key, now);
        while (recent.size() > 128) recent.remove(recent.keySet().iterator().next());
        if (!id.isEmpty()) {
            c.ids.add(id);
            while (c.ids.size() > 256) c.ids.remove(c.ids.iterator().next());
        }
        switch (action.kind()) {
            case BAN -> c.bans = bound(c.bans + 1);
            case MUTE -> c.mutes = bound(c.mutes + 1);
            case VOICE_MUTE -> c.voiceMutes = bound(c.voiceMutes + 1);
            case REPORT -> c.reports = bound(c.reports + 1);
        }
        save(); return true;
    }
    public void reset(String scope) {
        Counts old = data.servers.get(scope);
        if (old == null) return;
        // Keep known event IDs so a replay after clearing cannot inflate the new total.
        Counts fresh = new Counts(); fresh.ids.addAll(old.ids); data.servers.put(scope, fresh); save();
    }
    private void save() {
        if (file == null) return;
        String text = JSON.toJson(data); Path destination = file;
        writer.execute(() -> {
            try {
                Files.createDirectories(destination.getParent());
                Path temp = Files.createTempFile(destination.getParent(), ".staff-counters-", ".tmp");
                try {
                    Files.writeString(temp, text);
                    try { Files.move(temp, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                    catch (AtomicMoveNotSupportedException ignored) { Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING); }
                } finally { Files.deleteIfExists(temp); }
            } catch (Exception error) { org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not save staff counters", error); }
        });
    }
    public void flush() {
        try { writer.submit(() -> {}).get(); }
        catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        catch (java.util.concurrent.ExecutionException error) { throw new IllegalStateException(error); }
    }
}
