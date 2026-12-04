package ru.bloodstaff.client.config;

public final class ChatViolationsSettings {
    public boolean enabled = false;
    public boolean notification = true;
    public String phrases = "";
    public int highlightColor = 0xFFFF5555;
    public boolean wholeWords = true;
    public boolean sound = true;
    public int cooldownSeconds = 2;
    public void sanitize() {
        if (phrases == null) phrases = "";
        phrases = phrases.replace('\n', ' ').replace('\r', ' ').replace('\0', ' ');
        if (phrases.length() > 4096) phrases = phrases.substring(0, 4096);
        highlightColor |= 0xFF000000;
        cooldownSeconds = Math.clamp(cooldownSeconds, 1, 30);
    }
}
