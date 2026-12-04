package ru.bloodstaff.client.staff;

import java.nio.file.Path;
import java.util.*;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.gui.CustomFont;
import ru.bloodstaff.client.gui.UiDraw;
import ru.bloodstaff.client.modules.ChatMentionHighlight;
import ru.bloodstaff.client.modules.StreamerMode;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Local staff tools packaged with the standalone mod. */
public final class StaffUtilityModules {
    public record CheckPlan(String scope,Object connection,String nickname,int timerSeconds,String call,String message) {}
    private static final StaffRulebook RULES=new StaffRulebook();
    private static final StaffReportBuffer REPORTS=new StaffReportBuffer();
    private static final StaffCheckSession CHECKS=new StaffCheckSession();
    private static boolean registered, timerNotified;
    private static Object connection;
    private StaffUtilityModules() {}
    public static void register(Path configDirectory){
        if(registered)return;registered=true;RULES.initialize(configDirectory);
        ClientReceiveMessageEvents.CHAT.register((display,signed,sender,params,received)->receive(display));
        ClientReceiveMessageEvents.GAME.register((display,overlay)->{if(!overlay)receive(display);});
    }
    public static StaffRulebook rules(){return RULES;}
    public static StaffReportBuffer reports(){return REPORTS;}
    public static StaffCheckSession checks(){return CHECKS;}
    public static boolean available(){return true;}
    private static void receive(Component component){
        var c=BloodStaffClient.config().staffChat;var mc=Minecraft.getInstance();
        if(!available()||!c.enabled||mc.player==null||mc.getConnection()==null||StreamerMode.hideChat())return;
        if(connection!=mc.getConnection()){REPORTS.clear();connection=mc.getConnection();}
        REPORTS.accept(component.getString(8193),c.reportKeywords,c.keywords,c.retainedMessages,System.currentTimeMillis());
    }
    public static Component display(Component original){
        var c=BloodStaffClient.config().staffChat;
        if(!available()||!c.enabled||!c.highlight||StreamerMode.hideChat())return original;
        String text=original.getString(8193);if(text.length()>8192)return original;
        var words=new LinkedHashSet<>(StaffReportBuffer.phrases(c.reportKeywords));words.addAll(StaffReportBuffer.phrases(c.keywords));
        return ChatMentionHighlight.apply(original,ViolationMatcher.find(text,List.copyOf(words),0,text.length(),false),c.color);
    }
    public static void tick(Minecraft mc){
        if(!available()){disconnected();return;}
        if(connection!=null&&connection!=mc.getConnection()){disconnected();connection=mc.getConnection();}
        var active=CHECKS.active();var c=BloodStaffClient.config().staffChecks;
        if(active.isPresent()&&(!c.enabled||mc.player==null||mc.getConnection()==null||!active.get().scope().equals(StaffModules.scope())))CHECKS.finish(tr("Прервано: режим или подключение изменились","Interrupted: mode or connection changed"));
        if(CHECKS.expired(now())&&!timerNotified){
            timerNotified=true;
            ru.bloodstaff.client.hud.NotificationSounds.play(mc,ru.bloodstaff.client.config.NotificationSoundSettings.Event.STAFF_CHECK,1,0);
            if(mc.player!=null&&!StreamerMode.hideChat())mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[BloodStaff] "+tr("Время проверки истекло: ","Check timer expired: ")+CHECKS.active().orElseThrow().nickname()+tr(". Решение принимает стафф.",". A staff decision is required.")));
        }
    }
    public static CheckPlan prepare(String nickname,boolean callAlreadySent){
        var mc=Minecraft.getInstance();var c=BloodStaffClient.config().staffChecks;
        if(!available()||!c.enabled)throw new IllegalStateException("disabled");
        if(mc.player==null||mc.getConnection()==null||StaffModules.scope().isBlank())throw new IllegalStateException("connection");
        if(CHECKS.active().isPresent())throw new IllegalStateException("active");
        nickname=StaffCheckSession.nickname(nickname);
        String call=callAlreadySent?"":StaffCheckSession.message(c.callCommand,nickname);
        if(!callAlreadySent&&(call.isEmpty()||!call.startsWith("/")||!c.callCommand.contains("%nick%")))throw new IllegalArgumentException("call");
        return new CheckPlan(StaffModules.scope(),mc.getConnection(),nickname,c.timerSeconds,call,StaffCheckSession.message(c.postCallMessage,nickname));
    }
    /** Explicit preview confirmation; nickname/scope/connection are frozen in the plan. */
    public static void start(CheckPlan plan){
        var mc=Minecraft.getInstance();
        if(!available()||!BloodStaffClient.config().staffChecks.enabled||mc.player==null||mc.level==null
                ||mc.getConnection()!=plan.connection||!StaffModules.scope().equals(plan.scope))throw new IllegalStateException("connection");
        if(CHECKS.active().isPresent())throw new IllegalStateException("active");
        StaffCheckSession.Position position=null;
        boolean visible=mc.getConnection().getOnlinePlayers().stream().anyMatch(p->p.getProfile().name().equalsIgnoreCase(plan.nickname));
        if(visible)for(var player:mc.level.players())if(player.getGameProfile().name().equalsIgnoreCase(plan.nickname)){
            position=new StaffCheckSession.Position(mc.level.dimension().identifier().toString(),player.getX(),player.getY(),player.getZ());break;
        }
        // Start is a local record, not a claim that the server accepted a command.
        CHECKS.start(plan.scope,plan.nickname,plan.timerSeconds,position,now());timerNotified=false;
    }
    public static void finish(String outcome){if(available())CHECKS.finish(outcome);}
    public static void renderChecks(GuiGraphicsExtractor g){
        if(!available()||!BloodStaffClient.config().staffChecks.enabled||!BloodStaffClient.config().staffChecks.showTimer||StreamerMode.hideChat())return;
        var active=CHECKS.active();if(active.isEmpty())return;var check=active.get();
        String value=tr("Проверка · ","Check · ")+check.nickname()+" · "+(check.deadline()==0?tr("без таймера","no timer"):formatTime(CHECKS.remainingSeconds(now())));
        int width=g.guiWidth(),height=g.guiHeight();var font=CustomFont.medium();
        float size=11;String shown=font.ellipsize(value,size,Math.max(1,width-24));int box=Math.min(width,Math.round(font.width(shown,size))+20),x=Math.max(0,(width-box)/2),y=Math.clamp(30,0,Math.max(0,height-26));
        UiDraw.rounded(g,x,y,box,25,6,0xD918181D);font.draw(g,shown,x+10,y+7,size,CHECKS.expired(now())?0xFFFFA871:0xFFEAE9EC);
    }
    public static String formatTime(long seconds){return String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);}
    public static long now(){return System.nanoTime()/1_000_000L;}
    public static void disconnected(){REPORTS.clear();CHECKS.clear();connection=null;timerNotified=false;}
    public static void close(){disconnected();}
}
