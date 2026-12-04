package ru.bloodstaff.client.config;

import java.util.*;

/** Optional staff command preparation. Every real command and rule starts empty. */
public final class SanctionSettings {
    public boolean enabled, quickSanction, previewBan, previewMute, previewVoiceMute, duplicateGuard, commandResults;
    public int duplicateWindowMinutes = 60, confirmationTimeoutSeconds = 15;
    public String durationFormat = "COMPACT", permanentToken = "";
    public Map<String, String> commands = new LinkedHashMap<>(), removals = new LinkedHashMap<>();
    public List<ReasonTemplate> reasons = new ArrayList<>();
    public static final class ReasonTemplate {
        public String title = "", kind = "BAN", duration = "", reason = "";
        public ReasonTemplate() {}
        public ReasonTemplate(String title, String kind, String duration, String reason) {
            this.title=title;this.kind=kind;this.duration=duration;this.reason=reason;
        }
    }
    public void sanitize() {
        duplicateWindowMinutes = Math.clamp(duplicateWindowMinutes, 1, 10_080);
        confirmationTimeoutSeconds = Math.clamp(confirmationTimeoutSeconds, 5, 60);
        if (!Set.of("COMPACT", "SECONDS", "SECONDS_SUFFIX", "MINUTES").contains(durationFormat == null ? "" : durationFormat)) durationFormat="COMPACT";
        permanentToken = safe(permanentToken,32);
        commands = cleanMap(commands); removals = cleanMap(removals);
        if(reasons==null)reasons=new ArrayList<>();
        var cleaned=new ArrayList<ReasonTemplate>();
        for(var r:reasons) {
            if(r==null||cleaned.size()>=100||!Set.of("BAN","MUTE","VOICE_MUTE").contains(r.kind==null?"":r.kind))continue;
            r.title=safe(r.title,64);r.duration=safe(r.duration,64);r.reason=safe(r.reason,180);
            if(!r.title.isEmpty())cleaned.add(r);
        }
        reasons=cleaned;
    }
    private static Map<String,String> cleanMap(Map<String,String> source) {
        var out=new LinkedHashMap<String,String>();
        if(source!=null)for(String key:List.of("BAN","MUTE","VOICE_MUTE")) {
            String value=safe(source.get(key),256); if(!value.isEmpty())out.put(key,value);
        }
        return out;
    }
    /** Reject damaged command strings instead of joining multiple commands into one. */
    private static String safe(String value,int length) {
        if(value==null||value.length()>length||value.codePoints().anyMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT))return "";
        return value.strip();
    }
}
