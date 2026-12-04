package ru.bloodstaff.client.config;

/** Matching phrases are user input, never evidence or automatic moderation instructions. */
public final class StaffChatSettings {
    public boolean enabled, highlight;
    public String reportKeywords = "", keywords = "";
    public int color = 0xFFFFC275, retainedMessages = 250;
    public void sanitize() {
        reportKeywords = clean(reportKeywords); keywords = clean(keywords);
        retainedMessages = Math.clamp(retainedMessages, 25, 500); color |= 0xFF000000;
    }
    private static String clean(String s) { return s == null ? "" : s.substring(0, Math.min(4096,s.length())).replace("\u0000", ""); }
}
