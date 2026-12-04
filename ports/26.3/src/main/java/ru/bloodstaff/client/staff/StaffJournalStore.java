package ru.bloodstaff.client.staff;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;

/** Account/server-local confirmed history. Command drafts and pending results never enter this store. */
public final class StaffJournalStore {
    public record Entry(String key, String scope, StaffActionParser.Kind kind, String actor, String target,
                        String id, long time, String reason, String confirmation, String archiveConfirmation,
                        long revokedAt, String revokedBy, String revocationConfirmation, String screenshot) {
        public boolean revoked() { return revokedAt > 0; }
    }
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int LIMIT = 2000;
    private static final class Data {
        ArrayList<Entry> entries = new ArrayList<>();
        ArrayList<StaffShiftClock.Summary> shifts = new ArrayList<>();
    }
    private Data data = new Data();
    private Path file;
    private final java.util.concurrent.ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        var t = new Thread(r, "BloodStaff staff journal"); t.setDaemon(true); return t;
    });
    public void initialize(Path configDirectory) {
        file = configDirectory.resolve("bloodstaff/staff-journal.json");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return;
        try {
            if (Files.size(file) > 24 * 1024 * 1024) throw new IOException("Journal too large");
            var read = JSON.fromJson(Files.readString(file), Data.class);
            if (read == null || read.entries == null || read.entries.size() > LIMIT || read.shifts == null || read.shifts.size() > 100)
                throw new IOException("Invalid journal");
            read.entries.removeIf(e -> e == null || e.key == null || e.key.length() > 64 || e.scope == null || e.scope.length() > 320
                    || e.kind == null || e.actor == null || e.target == null || e.id == null || e.reason == null
                    || e.confirmation == null || e.confirmation.length() > 8192 || e.archiveConfirmation == null
                    || e.revokedBy == null || e.revocationConfirmation == null || e.screenshot == null || e.time <= 0);
            read.shifts.removeIf(s -> s == null || s.scope() == null || s.startedAt() <= 0 || s.endedAt() <= 0);
            data = read;
        } catch (Exception failure) {
            org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not read staff journal; preserving original", failure);
            try { Files.copy(file, file.resolveSibling("staff-journal-invalid-" + System.currentTimeMillis() + ".json")); }
            catch (IOException ignored) { }
        }
    }
    public Optional<Entry> record(String scope, StaffActionParser.Action action, String original, long epochNow) {
        if (!validScope(scope) || action == null || original == null || original.length() > 8192) return Optional.empty();
        for (int i = data.entries.size() - 1; i >= 0; i--) {
            var entry = data.entries.get(i);
            if (!entry.scope.equals(scope) || entry.kind != action.kind()) continue;
            if (!action.id().isEmpty() && action.id().equals(entry.id)) return Optional.empty();
            if (epochNow >= entry.time && epochNow - entry.time < 10_000 && entry.confirmation.equals(original)) return Optional.empty();
        }
        var entry = new Entry(UUID.randomUUID().toString(), scope, action.kind(), action.actor(), action.target(), action.id(), epochNow,
                StaffActionParser.reason(original), original, "", 0, "", "", "");
        data.entries.add(entry); while (data.entries.size() > LIMIT) data.entries.removeFirst();
        save(); return Optional.of(entry);
    }
    public boolean archive(String scope, String reportId, String confirmation, long epochNow) {
        for (int i = data.entries.size() - 1; i >= 0; i--) {
            var e = data.entries.get(i);
            if (e.scope.equals(scope) && e.kind == StaffActionParser.Kind.REPORT && e.id.equals(reportId)
                    && epochNow >= e.time && epochNow - e.time <= 30_000 && e.archiveConfirmation.isEmpty()) {
                data.entries.set(i, new Entry(e.key,e.scope,e.kind,e.actor,e.target,e.id,e.time,e.reason,e.confirmation,confirmation,
                        e.revokedAt,e.revokedBy,e.revocationConfirmation,e.screenshot)); save(); return true;
            }
        }
        return false;
    }
    /** ID wins; without an ID annotate the most recent unrevoked own issue for this player/type. */
    public boolean revoke(String scope, StaffActionParser.Revocation revoked, long epochNow) {
        if (revoked == null) return false;
        for (int i = data.entries.size() - 1; i >= 0; i--) {
            var e = data.entries.get(i);
            if (!e.scope.equals(scope) || e.kind != revoked.kind() || e.revoked() || e.time > epochNow) continue;
            if (!e.target.equalsIgnoreCase(revoked.target())) continue;
            if (!revoked.id().isEmpty() && !e.id.equals(revoked.id())) continue;
            data.entries.set(i, new Entry(e.key,e.scope,e.kind,e.actor,e.target,e.id,e.time,e.reason,e.confirmation,e.archiveConfirmation,
                    epochNow,revoked.actor(),revoked.confirmation(),e.screenshot)); save(); return true;
        }
        return false;
    }
    public List<Entry> search(String scope, String query, long fromInclusive, long toExclusive) {
        String match = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return data.entries.reversed().stream().filter(e -> e.scope.equals(scope) && e.time >= fromInclusive && e.time < toExclusive)
                .filter(e -> match.isEmpty() || (e.target + " " + e.id + " " + e.reason + " " + e.confirmation).toLowerCase(Locale.ROOT).contains(match)).toList();
    }
    public Optional<Entry> latestActive(String scope, String target, StaffActionParser.Kind kind) {
        return data.entries.reversed().stream().filter(e -> e.scope.equals(scope) && e.kind == kind && !e.revoked()
                && e.target.equalsIgnoreCase(target)).findFirst();
    }
    public Optional<Entry> byKey(String scope, String key) {
        return data.entries.stream().filter(e -> e.scope.equals(scope) && e.key.equals(key)).findFirst();
    }
    public boolean attach(String scope, String key, Path gameDirectory, Path screenshot) throws IOException {
        Path base = gameDirectory.toAbsolutePath().normalize().resolve("screenshots");
        Path actual = screenshot.toAbsolutePath().normalize();
        if (!actual.startsWith(base) || !actual.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
            throw new IOException("Choose a PNG inside this game's screenshots folder");
        validateScreenshot(base, actual);
        String relative = base.relativize(actual).toString().replace('\\', '/');
        for (int i = 0; i < data.entries.size(); i++) {
            var e = data.entries.get(i);
            if (e.scope.equals(scope) && e.key.equals(key)) {
                data.entries.set(i, new Entry(e.key,e.scope,e.kind,e.actor,e.target,e.id,e.time,e.reason,e.confirmation,e.archiveConfirmation,
                        e.revokedAt,e.revokedBy,e.revocationConfirmation,relative)); save(); return true;
            }
        }
        return false;
    }
    public Path screenshot(Path gameDirectory, Entry e) throws IOException {
        Path base = gameDirectory.toAbsolutePath().normalize().resolve("screenshots");
        if (e == null || e.screenshot.isBlank()) throw new IOException("No attachment");
        Path path = base.resolve(e.screenshot).normalize();
        if (!path.startsWith(base) || !path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) throw new IOException("Invalid attachment");
        validateScreenshot(base, path); return path;
    }
    private static void validateScreenshot(Path base, Path actual) throws IOException {
        if (Files.isSymbolicLink(base)) throw new IOException("Screenshot folder is a link");
        Path next = base;
        for (Path part : base.relativize(actual)) { next = next.resolve(part); if (Files.isSymbolicLink(next)) throw new IOException("Screenshot path contains a link"); }
        if (!Files.isRegularFile(actual, LinkOption.NOFOLLOW_LINKS) || Files.size(actual) > 96L * 1024 * 1024) throw new IOException("Screenshot unavailable");
        try (var in = new java.io.DataInputStream(Files.newInputStream(actual))) {
            if (in.readLong() != 0x89504e470d0a1a0aL) throw new IOException("Not a PNG");
        }
    }
    public void finishShift(StaffShiftClock.Summary summary) {
        if (summary == null) return;
        data.shifts.add(summary); while (data.shifts.size() > 100) data.shifts.removeFirst(); save();
    }
    public List<StaffShiftClock.Summary> shifts(String scope) {
        return data.shifts.reversed().stream().filter(s -> s.scope().equals(scope)).toList();
    }
    private static boolean validScope(String scope) { return scope != null && !scope.isBlank() && scope.length() <= 320; }
    private void save() {
        if (file == null) return;
        String text = JSON.toJson(data); Path destination = file;
        writer.execute(() -> {
            try {
                Files.createDirectories(destination.getParent());
                Path temp = Files.createTempFile(destination.getParent(), ".staff-journal-", ".tmp");
                try {
                    Files.writeString(temp, text);
                    try { Files.move(temp,destination,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
                    catch (AtomicMoveNotSupportedException ignored) { Files.move(temp,destination,StandardCopyOption.REPLACE_EXISTING); }
                } finally { Files.deleteIfExists(temp); }
            } catch (IOException failure) { org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not save staff journal", failure); }
        });
    }
    public void flush() {
        try { writer.submit(() -> {}).get(); }
        catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        catch (java.util.concurrent.ExecutionException error) { throw new IllegalStateException(error); }
    }
}
