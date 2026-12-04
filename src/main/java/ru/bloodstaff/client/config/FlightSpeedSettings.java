package ru.bloodstaff.client.config;

/** Multiplies existing flight speed without changing flight permission or walking speed. */
public final class FlightSpeedSettings {
    public boolean enabled;
    public double creative = 1, spectator = 1;
    public static double bounded(double value) { return Double.isFinite(value) ? Math.clamp(value, .25, 5) : 1; }
    public void sanitize() { creative = bounded(creative); spectator = bounded(spectator); }
    public float multiplier(boolean creativeMode, boolean spectatorMode, boolean flying) {
        if (!enabled || !flying) return 1;
        return spectatorMode ? (float)bounded(spectator) : creativeMode ? (float)bounded(creative) : 1;
    }
}
