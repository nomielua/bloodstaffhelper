package ru.bloodstaff.client.config;

public final class ClientConfig {
    public static final double DEFAULT_HUD_SCALE=.85, MIN_HUD_SCALE=.35, MAX_HUD_SCALE=2;
    public String language="ru", surfaceStyle="SOLID";
    public int accent=0xFFE07762, backgroundColor=0xFF181A22;
    public boolean nicknameColors=true;
    public boolean background=true, nicknameCopy=false, hideChat=false, sounds=true;
    public StaffCheckSettings staffChecks=new StaffCheckSettings();
    public StaffChatSettings staffChat=new StaffChatSettings();
    public StaffRulebookSettings staffRulebook=new StaffRulebookSettings();
    public StaffWorkspaceSettings staffWorkspace=new StaffWorkspaceSettings();
    public SanctionSettings sanctions=new SanctionSettings();
    public FlightSpeedSettings flightSpeed=new FlightSpeedSettings();
    public SpectatorTimerSettings spectatorTimer=new SpectatorTimerSettings();
    public StaffStatsSettings staffStats=new StaffStatsSettings();
    public ChatViolationsSettings chatViolations=new ChatViolationsSettings();
    public static class HudPosition {
        public double x,y,scale=DEFAULT_HUD_SCALE;
        public HudPosition(){} public HudPosition(double x,double y){this.x=x;this.y=y;}
    }
    public static class WidgetSettings {
        public boolean enabled=false,background=true,shadow=true,bottom=false;
        public String alignment="LEFT";
        public HudPosition position=new HudPosition(.02,.5);
    }
    public boolean hudTitle(String widget){return true;}
    public void sanitize(){
        language="en".equals(language)?"en":"ru";
        if(staffChecks==null)staffChecks=new StaffCheckSettings();staffChecks.sanitize();
        if(staffChat==null)staffChat=new StaffChatSettings();staffChat.sanitize();
        if(staffRulebook==null)staffRulebook=new StaffRulebookSettings();staffRulebook.sanitize();
        if(staffWorkspace==null)staffWorkspace=new StaffWorkspaceSettings();staffWorkspace.sanitize();
        if(sanctions==null)sanctions=new SanctionSettings();sanctions.sanitize();
        if(spectatorTimer==null)spectatorTimer=new SpectatorTimerSettings();widget(spectatorTimer,.02,.36);spectatorTimer.sanitize();
        if(flightSpeed==null)flightSpeed=new FlightSpeedSettings();flightSpeed.sanitize();
        if(staffStats==null)staffStats=new StaffStatsSettings();widget(staffStats,.02,.47);
        if(chatViolations==null)chatViolations=new ChatViolationsSettings();chatViolations.sanitize();
    }
    private static void widget(WidgetSettings s,double x,double y){
        if(s.position==null)s.position=new HudPosition(x,y);
        var p=s.position;p.x=Double.isFinite(p.x)?Math.clamp(p.x,0,1):x;p.y=Double.isFinite(p.y)?Math.clamp(p.y,0,1):y;
        p.scale=Double.isFinite(p.scale)?Math.clamp(p.scale,MIN_HUD_SCALE,MAX_HUD_SCALE):DEFAULT_HUD_SCALE;
        if(!java.util.Set.of("LEFT","CENTER","RIGHT").contains(s.alignment==null?"":s.alignment))s.alignment="LEFT";
    }
}
