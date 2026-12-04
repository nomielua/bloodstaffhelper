package ru.bloodstaff.client.config;

/** Local staff tools remain individually opt-in. No server rules or commands are assumed. */
public final class StaffWorkspaceSettings {
    public boolean journal, shifts, reminders, returns, observations, status;
    public int idleMinutes;
    public String observeCommand = "";
    public ClientConfig.HudPosition statusPosition = new ClientConfig.HudPosition(.40, .03);
    public void sanitize() {
        idleMinutes = Math.clamp(idleMinutes, 0, 120);
        if (statusPosition == null) statusPosition = new ClientConfig.HudPosition(.40, .03);
        statusPosition.x = Double.isFinite(statusPosition.x) ? Math.clamp(statusPosition.x,0,1) : .40;
        statusPosition.y = Double.isFinite(statusPosition.y) ? Math.clamp(statusPosition.y,0,1) : .03;
        statusPosition.scale = Double.isFinite(statusPosition.scale) ? Math.clamp(statusPosition.scale,ClientConfig.MIN_HUD_SCALE,ClientConfig.MAX_HUD_SCALE) : ClientConfig.DEFAULT_HUD_SCALE;
        if (observeCommand == null) observeCommand = "";
        observeCommand = observeCommand.replace('\n', ' ').replace('\r', ' ').strip();
        if (observeCommand.length() > 256) observeCommand = observeCommand.substring(0, 256);
    }
}
