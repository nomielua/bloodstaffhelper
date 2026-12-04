package ru.bloodstaff.client.staff;

import java.nio.file.Path;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.config.SanctionSettings;
import ru.bloodstaff.client.modules.StreamerMode;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Local staff entry points. No automatic punishment or server plugin is involved. */
public final class SanctionModules {
    private static final SanctionDraftStore DRAFTS=new SanctionDraftStore();
    private static final SanctionResults RESULTS=new SanctionResults();
    private static boolean registered;
    private static String lastResult="";
    private record ReviewedChat(ChatScreen screen, SanctionCommand.Prepared prepared, String command, String scope) {}
    private static ReviewedChat reviewedChat;
    private record QueuedPreview(Screen parent,SanctionCommand.Prepared prepared,String scope) {}
    private static QueuedPreview queuedPreview;
    private SanctionModules() {}
    public static SanctionSettings settings(){return BloodStaffClient.config().sanctions;}
    public static SanctionDraftStore drafts(){return DRAFTS;}
    public static String lastResult(){return lastResult;}
    public static boolean available(){return true&&settings().enabled;}
    public static void register(Path configDirectory) {
        if(registered)return;registered=true;DRAFTS.initialize(configDirectory);
        StaffWorkspaceScreen.setRemovalHandler((parent,entry)->{
            if(!available()){if(true)notice(tr("Включите конструктор наказаний в его настройках", "Enable the punishment builder in its settings"));return;}
            try{Minecraft.getInstance().gui.setScreen(new SanctionPreviewScreen(parent,SanctionCommand.removal(entry,settings()),StaffModules.scope()));}
            catch(IllegalArgumentException invalid){notice(SanctionScreen.error(invalid.getMessage()));}
        });
        ClientReceiveMessageEvents.GAME.register((display,overlay)->{if(!overlay&&true)receiveSystem(display.getString(8193));});
    }
    public static void tick(Minecraft client) {
        if(!available()){RESULTS.cancel();reviewedChat=null;queuedPreview=null;return;}
        if(queuedPreview!=null){
            var queued=queuedPreview;queuedPreview=null;
            if(client.player!=null&&client.getConnection()!=null&&queued.scope.equals(StaffModules.scope()))
                client.gui.setScreen(new SanctionPreviewScreen(queued.parent,queued.prepared,queued.scope));
        }
        RESULTS.tick(StaffModules.scope(),now()).ifPresent(SanctionModules::result);
        if(reviewedChat != null && client.gui.screen() != reviewedChat.screen()) reviewedChat = null;
    }
    public static void receiveSystem(String text) {
        var client=Minecraft.getInstance();
        if(!available()||client.player==null||client.getConnection()==null||text==null||text.length()>8192)return;
        String scope=StaffModules.scope();
        if(settings().duplicateGuard) {
            StaffActionParser.parse(text,client.getUser().getName()).filter(a->a.kind()!=StaffActionParser.Kind.REPORT)
                    .ifPresent(a->StaffModules.journal().record(scope,a,text,System.currentTimeMillis()));
            StaffActionParser.parseRevocation(text).ifPresent(r->StaffModules.journal().revoke(scope,r,System.currentTimeMillis()));
        }
        RESULTS.accept(scope,text,now()).ifPresent(SanctionModules::result);
    }
    /** Return true to cancel the original chat send. Only the reviewed text in the prepared chat can skip another preview. */
    public static boolean interceptChat(String message) {
        if(!available()||message==null||!message.startsWith("/"))return false;
        var reviewed = reviewedChat;
        reviewedChat = null;
        if (reviewed != null && Minecraft.getInstance().gui.screen() == reviewed.screen()
                && message.equals(reviewed.command()) && StaffModules.scope().equals(reviewed.scope())) {
            if (settings().commandResults) begin(reviewed.prepared());
            return false;
        }
        if(RESULTS.busy())RESULTS.cancel().ifPresent(SanctionModules::result);
        var parsed=SanctionCommand.match(message,settings());if(parsed.isEmpty())return false;
        var prepared=parsed.get();
        boolean preview=prepared.removal()||switch(prepared.kind()) {
            case BAN->settings().previewBan;case MUTE->settings().previewMute;case VOICE_MUTE->settings().previewVoiceMute;default->false;
        };
        boolean duplicate=settings().duplicateGuard&&SanctionCommand.duplicate(StaffModules.journal(),StaffModules.scope(),prepared,System.currentTimeMillis(),settings().duplicateWindowMinutes).isPresent();
        if(preview||duplicate) {
            var client=Minecraft.getInstance();Screen parent=client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen?null:client.gui.screen();
            // ChatScreen closes after the send handler; the next tick preserves the preview.
            queuedPreview=new QueuedPreview(parent,prepared,StaffModules.scope());
            return true;
        }
        if(settings().commandResults)begin(prepared);
        return false;
    }
    public static void openQuick(Screen parent,String nickname) {
        if(!available()||!settings().quickSanction)return;
        openDraft(parent,nickname,StaffActionParser.Kind.BAN,"","");
    }
    public static void openDraft(Screen parent,String nickname,StaffActionParser.Kind kind,String duration,String reason) {
        if(!available())return;
        try {
            SanctionCommand.nickname(nickname);
            var draft=new SanctionCommand.Draft(java.util.UUID.randomUUID().toString(),kind,nickname,duration,reason);
            Minecraft.getInstance().gui.setScreen(new SanctionScreen(parent,draft));
        }catch(IllegalArgumentException invalid){notice(SanctionScreen.error(invalid.getMessage()));}
    }
    /** Opens chat with the approved command populated. The player can edit, send or cancel it. */
    static String openReviewedChat(SanctionCommand.Prepared prepared,String scope) {
        var client=Minecraft.getInstance();
        if(!available())return tr("Модуль выключен", "Module disabled");
        if(client.player==null||client.getConnection()==null||!scope.equals(StaffModules.scope()))return tr("Аккаунт или сервер изменился — откройте предпросмотр заново", "Account or server changed — reopen the preview");
        if(prepared.removal()&&!prepared.journalKey().isEmpty()) {
            var original=StaffModules.journal().byKey(scope,prepared.journalKey());
            if(original.isEmpty()||original.get().revoked())return tr("Запись удалена или наказание уже снято — откройте журнал заново", "Entry missing or punishment already removed — reopen the journal");
        }
        if(RESULTS.busy())return tr("Дождитесь результата предыдущей команды", "Wait for the previous command result");
        try {
            String command=SanctionCommand.validateCommand(prepared.command());
            var chat = new ChatScreen(command, false);
            client.gui.setScreen(chat);
            reviewedChat = new ReviewedChat(chat, prepared, command, scope);
            return "";
        } catch (RuntimeException failure) {
            return tr("Не удалось открыть чат", "Could not open chat");
        }
    }
    private static void begin(SanctionCommand.Prepared prepared) {
        var client=Minecraft.getInstance();
        if(client.player!=null&&client.getConnection()!=null)RESULTS.begin(StaffModules.scope(),client.getUser().getName(),prepared,now(),settings().confirmationTimeoutSeconds);
    }
    private static void result(SanctionResults.Result result) {
        String status=switch(result.status()) {
            case CONFIRMED->tr("Подтверждено сервером", "Confirmed by the server");
            case ERROR->tr("Ошибка сервера", "Server error");
            case UNCONFIRMED->tr("Подтверждение не получено", "Confirmation not received");
        };
        lastResult=status+" · "+result.command().nickname();
        if(settings().commandResults) {
            notice(lastResult+(result.evidence().isEmpty()?"":" — "+result.evidence()));
            ru.bloodstaff.client.hud.NotificationSounds.play(Minecraft.getInstance(),ru.bloodstaff.client.config.NotificationSoundSettings.Event.COMMAND_RESULT,1,0);
        }
    }
    private static void notice(String text) {
        lastResult=text;var client=Minecraft.getInstance();
        if(true&&client.player!=null&&!StreamerMode.hideChat())client.gui.hud.getChat().addClientSystemMessage(Component.literal("[BloodStaff] "+text));
    }
    public static void disconnected(){RESULTS.cancel().ifPresent(SanctionModules::result);reviewedChat=null;queuedPreview=null;}
    public static void close(){RESULTS.cancel();DRAFTS.flush();}
    private static long now(){return System.nanoTime()/1_000_000L;}
}
