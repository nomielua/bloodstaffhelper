package ru.bloodstaff.client.config;

/** Commands, messages, durations and reasons have no functioning default templates. */
public final class StaffCheckSettings {
    public boolean enabled, showTimer;
    public int timerSeconds;
    public String callCommand = "", postCallMessage = "";
    public String refusalDuration = "", refusalReason = "", confessionDuration = "", confessionReason = "";
    public void sanitize() {
        timerSeconds = Math.clamp(timerSeconds, 0, 86400);
        callCommand = clean(callCommand,256); postCallMessage = clean(postCallMessage,256);
        refusalDuration = clean(refusalDuration,64); refusalReason = clean(refusalReason,160);
        confessionDuration = clean(confessionDuration,64); confessionReason = clean(confessionReason,160);
    }
    private static String clean(String s,int n) {
        if(s == null)return "";
        return s.substring(0,Math.min(n,s.length())).replace('\n',' ').replace('\r',' ').replace("\u0000", "").strip();
    }
}
