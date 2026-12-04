package ru.bloodstaff.client.config;

public final class SpectatorTimerSettings extends ClientConfig.WidgetSettings {
    public int exitGraceSeconds = 180;
    public void sanitize() { exitGraceSeconds = Math.clamp(exitGraceSeconds, 1, 3600); }
    public boolean continueAcrossModes = true;
    public boolean onlyWhileSpectating = false;
    public SpectatorTimerSettings() { position = new ClientConfig.HudPosition(.02, .36); }
}
