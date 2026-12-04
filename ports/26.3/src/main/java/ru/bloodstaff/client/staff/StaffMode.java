package ru.bloodstaff.client.staff;
import java.util.Locale;
import java.util.regex.Pattern;
/** Normalize legacy scoreboard formatting without interpreting it as a game-mode name. */
public final class StaffMode {
    private static final Pattern COLOR=Pattern.compile("(?i)§[0-9a-fk-orx]");
    private static final Pattern SPACE=Pattern.compile("[^a-zа-я0-9]");
    private StaffMode(){}
    public static String detect(String raw,String fallback){
        if(raw==null)return fallback;
        String title=SPACE.matcher(COLOR.matcher(raw.substring(0,Math.min(8192,raw.length()))).replaceAll("").toLowerCase(Locale.ROOT)).replaceAll("");
        if(title.contains("ffasmp"))return "FFA SMP";if(title.contains("ffakb"))return "FFA KB";
        if(title.contains("ultratest")||title.contains("ультратест"))return "UltraTest";
        if(title.contains("lobby")||title.contains("hub")||title.contains("лобби")||title.contains("хаб"))return "Hub";
        return fallback;
    }
}
