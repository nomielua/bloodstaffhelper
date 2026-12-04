package ru.bloodstaff.client.staff;

import java.time.*;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodstaff.client.modules.ModuleDetailScreen;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Immutable reviewed command; confirmation opens chat with the displayed command. */
public final class SanctionPreviewScreen extends ModuleDetailScreen {
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    private final SanctionCommand.Prepared prepared;
    private final String scope;
    private String acceptedDuplicate="",notice="";
    private boolean sent;
    public SanctionPreviewScreen(Screen parent,SanctionCommand.Prepared prepared,String scope) {
        super(parent,tr("Предпросмотр наказания", "Punishment preview"));this.prepared=prepared;this.scope=scope;
    }
    @Override protected int preferredPanelWidth(){return 680;}
    @Override protected int preferredPanelHeight(){return 450;}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta) {
        frame(g,prepared.removal()?tr("Снятие наказания", "Remove punishment"):tr("Предпросмотр наказания", "Punishment preview"),mx,my);
        int x=left+16,w=panelWidth-32,y=bodyTop-scroll;
        g.enableScissor(left+10,bodyTop,left+panelWidth-10,bodyBottom);
        try {
            y=paragraph(g,tr("Игрок: ", "Player: ")+prepared.nickname()+" · "+SanctionScreen.kind(prepared.kind()),x,y,w,TEXT)+8;
            if(prepared.removal())y=paragraph(g,tr("Подготовлено снятие наказания", "A removal command is prepared")+(prepared.id().isEmpty()?"":" · #"+prepared.id()),x,y,w,MUTED)+8;
            else {
                if(prepared.duration()!=null)y=paragraph(g,prepared.duration().permanent()?tr("Бессрочно", "Permanent"):
                        tr("Ожидаемое окончание: ", "Expected end: ")+DATE.format(prepared.expectedEnd(Instant.now()))+" · "+ZoneId.systemDefault(),x,y,w,TEXT)+8;
                else y=paragraph(g,tr("Шаблон команды не задаёт срок; длительность определяет сервер", "The command has no duration field; the server determines it"),x,y,w,MUTED)+8;
                if(!prepared.reason().isEmpty())y=paragraph(g,tr("Причина: ", "Reason: ")+prepared.reason(),x,y,w,TEXT)+8;
            }
            y=paragraph(g,tr("Команда для чата:", "Command for chat:"),x,y,w,MUTED)+5;
            y=paragraph(g,prepared.command(),x,y,w,TEXT)+14;
            var duplicate=SanctionModules.settings().duplicateGuard?SanctionCommand.duplicate(StaffModules.journal(),scope,prepared,System.currentTimeMillis(),SanctionModules.settings().duplicateWindowMinutes):java.util.Optional.<StaffJournalStore.Entry>empty();
            if(duplicate.isPresent()) {
                var entry=duplicate.get();
                y=paragraph(g,tr("В личном журнале уже есть ваше подтверждённое наказание: ", "Your local journal already contains a confirmed punishment: ")+DATE.format(Instant.ofEpochMilli(entry.time())),x,y,w,0xFFFFC67A)+6;
                if(!entry.reason().isBlank())y=paragraph(g,entry.reason(),x,y,w,MUTED)+6;
                y=paragraph(g,tr("Это локальная история: наказание могло истечь или быть снято, пока вы были офлайн.", "This is local history: it may have expired or been removed while you were offline."),x,y,w,MUTED)+8;
                if(y>=bodyTop&&y+21<=bodyBottom)button(g,x,y,w,(acceptedDuplicate.equals(entry.key())?"☑ ":"☐ ")+tr("Я проверил запись и подтверждаю повтор", "I reviewed the entry and approve repeating"),mx,my,()->acceptedDuplicate=acceptedDuplicate.equals(entry.key())?"":entry.key());
                y+=32;
            }
            if(y>=bodyTop&&y+21<=bodyBottom)button(g,x,y,w,tr("Открыть команду в чате", "Open command in chat"),mx,my,this::confirm);
            y+=35;
            y=paragraph(g,tr("Проверьте команду в чате и нажмите Enter, чтобы отправить её.", "Review the command in chat and press Enter to send it."),x,y,w,MUTED);
        }finally{g.disableScissor();}
        scrollbar(g,y-bodyTop+scroll+10);
        footer(g,notice.isEmpty()?tr("Проверьте игрока, срок, причину и команду", "Review the player, duration, reason and command"):notice);
    }
    private int paragraph(GuiGraphicsExtractor g,String text,int x,int y,int w,int color){for(String line:wrap(text,w)){if(y>=bodyTop&&y+13<=bodyBottom)text(g,line,x,y,color);y+=16;}return y;}
    private void confirm() {
        if(sent)return;
        var duplicate=SanctionModules.settings().duplicateGuard?SanctionCommand.duplicate(StaffModules.journal(),scope,prepared,System.currentTimeMillis(),SanctionModules.settings().duplicateWindowMinutes):java.util.Optional.<StaffJournalStore.Entry>empty();
        if(duplicate.isPresent()&&!acceptedDuplicate.equals(duplicate.get().key())){notice=tr("Сначала подтвердите повтор наказания", "Approve the duplicate punishment first");return;}
        notice=SanctionModules.openReviewedChat(prepared,scope);
        if(notice.isEmpty()){sent=true;minecraft.gui.setScreen(parent);}
    }
}
