package ru.bloodstaff.client.staff;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.config.SanctionSettings;
import ru.bloodstaff.client.gui.*;
import ru.bloodstaff.client.modules.ModuleDetailScreen;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Editable constructor, separate local drafts and empty-by-default user templates. */
public final class SanctionScreen extends ModuleDetailScreen {
    private enum Tab { DRAFTS, TEMPLATES, SETTINGS }
    private Tab tab=Tab.DRAFTS;
    private StaffActionParser.Kind selectedKind=StaffActionParser.Kind.BAN,templateKind=StaffActionParser.Kind.BAN;
    private final String scope;
    private String key=UUID.randomUUID().toString(),notice="";
    private int selectedReason=-1;
    private boolean loading,dirty;
    private long editedAt;
    private final List<GuiTextField> visible=new ArrayList<>();
    private final GuiTextField nickname=field(tr("Ник игрока", "Nickname"),16),duration=field(tr("Например: 2ч 30м или 3д", "For example: 2h 30m or 3d"),64),reason=field(tr("Введите свою причину", "Enter your reason"),180);
    private final GuiTextField command=field(tr("Пример: /ban %nick% %duration% %reason%", "Example: /ban %nick% %duration% %reason%"),256),removal=field(tr("Команда снятия с %nick% или %id%", "Removal command with %nick% or %id%"),256);
    private final GuiTextField reasonTitle=field(tr("Название шаблона", "Template title"),64),reasonDuration=field(tr("Срок шаблона", "Template duration"),64),reasonText=field(tr("Причина шаблона", "Template reason"),180);
    private final GuiTextField duplicateWindow=field(tr("Минуты: 1–10080", "Minutes: 1–10080"),5),timeout=field(tr("Секунды: 5–60", "Seconds: 5–60"),2),permanent=field(tr("Серверное обозначение бессрочного срока", "Server token for permanent duration"),32);
    public SanctionScreen(Screen parent){this(parent,null);}
    public SanctionScreen(Screen parent,SanctionCommand.Draft initial) {
        super(parent,tr("Конструктор наказаний", "Punishment builder"));scope=StaffModules.scope();
        for(var field:List.of(nickname,duration,reason))field.setResponder(value->{if(!loading){dirty=true;editedAt=System.nanoTime();}});
        var drafts=SanctionModules.drafts().list(scope);
        if(initial!=null)load(initial);else if(!drafts.isEmpty())load(drafts.getFirst());
        loadCommandFields();duplicateWindow.setValue(Integer.toString(settings().duplicateWindowMinutes));timeout.setValue(Integer.toString(settings().confirmationTimeoutSeconds));permanent.setValue(settings().permanentToken);
        duplicateWindow.setFilter(s->s.matches("[0-9]*"));timeout.setFilter(s->s.matches("[0-9]*"));
    }
    private static SanctionSettings settings(){return SanctionModules.settings();}
    private static GuiTextField field(String hint,int max){var f=new GuiTextField(0,0,100,26,hint);f.setMaxLength(max);f.setTextSize(11);return f;}
    private void load(SanctionCommand.Draft draft){loading=true;key=draft.key();selectedKind=draft.kind();nickname.setValue(draft.nickname());duration.setValue(draft.duration());reason.setValue(draft.reason());loading=false;dirty=false;}
    private SanctionCommand.Draft current(){return new SanctionCommand.Draft(key,selectedKind,nickname.getValue(),duration.getValue(),reason.getValue());}
    private boolean saveDraft() {
        if(nickname.getValue().isEmpty()&&duration.getValue().isEmpty()&&reason.getValue().isEmpty()){dirty=false;return true;}
        if(!SanctionModules.drafts().put(scope,current())){notice=tr("Не удалось сохранить: подключитесь к серверу или удалите лишние черновики (максимум 32)", "Could not save: connect to a server or remove extra drafts (maximum 32)");return false;}
        dirty=false;return true;
    }
    @Override public void tick(){if(dirty&&System.nanoTime()-editedAt>750_000_000L)saveDraft();}
    @Override public void onClose(){saveDraft();super.onClose();}
    @Override public void removed(){saveDraft();super.removed();}
    @Override protected int preferredPanelWidth(){return 740;}
    @Override protected int preferredPanelHeight(){return 490;}
    private void switchTab(Tab next){saveDraft();tab=next;scroll=0;notice="";visible.forEach(f->f.setFocused(false));}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta) {
        frame(g,tr("Конструктор наказаний", "Punishment builder"),mx,my);visible.clear();
        int w=Math.max(1,(panelWidth-36)/3);String[] names={tr("Черновики", "Drafts"),tr("Шаблоны", "Templates"),tr("Настройки", "Settings")};
        for(int i=0;i<3;i++){final Tab next=Tab.values()[i];button(g,left+14+i*(w+4),bodyTop,w,(tab==next?"● ":"")+names[i],mx,my,()->switchTab(next));}
        bodyTop+=30;g.enableScissor(left+10,bodyTop,left+panelWidth-10,bodyBottom);
        int height;
        try{height=switch(tab){case DRAFTS->drafts(g,mx,my,delta);case TEMPLATES->templates(g,mx,my,delta);case SETTINGS->options(g,mx,my,delta);};}
        finally{g.disableScissor();}
        scrollbar(g,height);footer(g,notice.isEmpty()?(SanctionModules.lastResult().isEmpty()?tr("Правила, причины, сроки и команды заполняете вы", "Rules, reasons, durations and commands are yours to configure"):SanctionModules.lastResult()):notice);
    }
    private int drafts(GuiGraphicsExtractor g,int mx,int my,float delta) {
        int x=left+14,w=panelWidth-28,y=bodyTop-scroll;
        if(!settings().enabled)y=paragraph(g,tr("Включите конструктор в Настройках. Команды по умолчанию пустые.", "Enable the builder in Settings. Command templates start empty."),x,y,w,MUTED)+8;
        var drafts=SanctionModules.drafts().list(scope);int index=-1;for(int i=0;i<drafts.size();i++)if(drafts.get(i).key().equals(key))index=i;
        final int currentIndex=index;
        clippedButton(g,x,y,80,"←",mx,my,()->cycle(-1));clippedButton(g,x+86,y,80,"→",mx,my,()->cycle(1));
        clippedButton(g,x+172,y,Math.max(50,(w-184)/2),tr("Новый", "New"),mx,my,()->{if(saveDraft()){load(SanctionCommand.Draft.empty());notice="";}});
        clippedButton(g,x+178+Math.max(50,(w-184)/2),y,Math.max(50,(w-184)/2),tr("Удалить", "Delete"),mx,my,()->{SanctionModules.drafts().delete(scope,key);var rest=SanctionModules.drafts().list(scope);load(rest.isEmpty()?SanctionCommand.Draft.empty():rest.get(Math.clamp(currentIndex,0,rest.size()-1)));});y+=30;
        y=paragraph(g,tr("Черновик ", "Draft ")+(index<0?tr("новый", "new"):Integer.toString(index+1))+" / "+drafts.size(),x,y,w,MUTED)+7;
        input(g,nickname,x,y,w,mx,my,delta);y+=34;
        int column=(w-12)/3;
        for(int i=0;i<3;i++){var k=kinds().get(i);clippedButton(g,x+i*(column+6),y,column,(selectedKind==k?"● ":"")+kind(k),mx,my,()->{selectedKind=k;dirty=true;editedAt=System.nanoTime();});}y+=32;
        input(g,duration,x,y,w,mx,my,delta);y+=34;input(g,reason,x,y,w,mx,my,delta);y+=35;
        if(!settings().reasons.isEmpty()) {
            y=paragraph(g,tr("Ваши причины", "Your reasons"),x,y,w,MUTED)+6;
            for(var r:settings().reasons)if(r.kind.equals(selectedKind.name())){clippedButton(g,x,y,w,r.title,mx,my,()->{duration.setValue(r.duration);reason.setValue(r.reason);});y+=27;}
        }
        clippedButton(g,x,y,w,tr("Проверить и открыть предпросмотр", "Review command"),mx,my,()->{
            if(!SanctionModules.available()){notice=tr("Включите модуль; требуется включённый модуль", "Enable the module; an enabled module is required");return;}
            if(!scope.equals(StaffModules.scope())){notice=tr("Аккаунт или сервер изменился — откройте окно заново", "Account or server changed — reopen this window");return;}
            if(!saveDraft())return;
            try{minecraft.gui.setScreen(new SanctionPreviewScreen(this,SanctionCommand.prepare(current(),settings()),scope));}
            catch(IllegalArgumentException invalid){notice=error(invalid.getMessage());}
        });y+=35;
        y=paragraph(g,tr("Каждый черновик отправляется отдельно после подтверждения. Нажатие на ник само по себе ничего не отправляет.", "Each draft is submitted separately after confirmation. Clicking a nickname never submits anything."),x,y,w,MUTED);
        return y-bodyTop+scroll+10;
    }
    private void cycle(int direction){if(!saveDraft())return;var list=SanctionModules.drafts().list(scope);if(list.isEmpty())return;int index=0;for(int i=0;i<list.size();i++)if(list.get(i).key().equals(key))index=i;load(list.get(Math.floorMod(index+direction,list.size())));}
    private void loadCommandFields(){command.setValue(settings().commands.getOrDefault(templateKind.name(),""));removal.setValue(settings().removals.getOrDefault(templateKind.name(),""));}
    private int templates(GuiGraphicsExtractor g,int mx,int my,float delta) {
        int x=left+14,w=panelWidth-28,y=bodyTop-scroll,column=(w-12)/3;
        for(int i=0;i<3;i++){var k=kinds().get(i);clippedButton(g,x+i*(column+6),y,column,(templateKind==k?"● ":"")+kind(k),mx,my,()->{templateKind=k;selectedReason=-1;loadCommandFields();reasonTitle.setValue("");reasonDuration.setValue("");reasonText.setValue("");});}y+=32;
        y=paragraph(g,tr("Команда выдачи: %nick% — игрок, %duration% — срок, %reason% — причина", "Issue command: %nick% = player, %duration% = duration, %reason% = reason"),x,y,w,MUTED)+5;
        input(g,command,x,y,w,mx,my,delta);y+=34;
        y=paragraph(g,tr("Снятие: %nick% — игрок, %id% — подтверждённый ID из журнала", "Removal: %nick% = player, %id% = confirmed ID from the journal"),x,y,w,MUTED)+5;
        input(g,removal,x,y,w,mx,my,delta);y+=34;
        clippedButton(g,x,y,w,tr("Сохранить команды", "Save commands"),mx,my,()->{
            try{String issue=command.getValue().strip(),revoke=removal.getValue().strip();if(!issue.isEmpty())SanctionCommand.validateTemplate(issue,false);if(!revoke.isEmpty())SanctionCommand.validateTemplate(revoke,true);settings().commands.put(templateKind.name(),issue);settings().removals.put(templateKind.name(),revoke);saveSettings();notice=tr("Команды сохранены", "Commands saved");}
            catch(IllegalArgumentException invalid){notice=error("template");}
        });y+=36;
        y=paragraph(g,tr("Сохранить свою причину / изменить выбранную", "Save your reason / edit the selected one"),x,y,w,TEXT)+6;
        input(g,reasonTitle,x,y,w,mx,my,delta);y+=34;input(g,reasonDuration,x,y,w,mx,my,delta);y+=34;input(g,reasonText,x,y,w,mx,my,delta);y+=34;
        clippedButton(g,x,y,(w-6)/2,tr("Сохранить причину", "Save reason"),mx,my,()->{
            if(reasonTitle.getValue().isBlank()){notice=tr("Введите название причины", "Enter a reason title");return;}
            var preset=new SanctionSettings.ReasonTemplate(reasonTitle.getValue(),templateKind.name(),reasonDuration.getValue(),reasonText.getValue());
            if(selectedReason>=0&&selectedReason<settings().reasons.size())settings().reasons.set(selectedReason,preset);
            else if(settings().reasons.size()<100){settings().reasons.add(preset);selectedReason=settings().reasons.size()-1;}
            else{notice=tr("Максимум 100 причин", "Maximum 100 reasons");return;}
            saveSettings();notice=tr("Причина сохранена", "Reason saved");
        });
        clippedButton(g,x+(w+6)/2,y,(w-6)/2,tr("Новая причина", "New reason"),mx,my,()->{selectedReason=-1;reasonTitle.setValue("");reasonDuration.setValue("");reasonText.setValue("");});y+=35;
        if(settings().reasons.isEmpty())y=paragraph(g,tr("Причин пока нет — добавьте свои. Встроенных правил нет.", "No reasons yet — add your own. No rules are bundled."),x,y,w,MUTED);
        for(int i=0;i<settings().reasons.size();i++){final int idx=i;var r=settings().reasons.get(i);if(!r.kind.equals(templateKind.name()))continue;
            clippedButton(g,x,y,w-84,r.title,mx,my,()->{selectedReason=idx;reasonTitle.setValue(r.title);reasonDuration.setValue(r.duration);reasonText.setValue(r.reason);});
            clippedButton(g,x+w-78,y,78,tr("Удалить", "Delete"),mx,my,()->{settings().reasons.remove(idx);selectedReason=-1;saveSettings();});y+=27;
        }
        return y-bodyTop+scroll+10;
    }
    private int options(GuiGraphicsExtractor g,int mx,int my,float delta) {
        int x=left+14,w=panelWidth-28,y=bodyTop-scroll;
        String[] labels={tr("Конструктор наказаний", "Punishment builder"),tr("Быстрое наказание по нику", "Quick sanction by nickname"),tr("Предпросмотр банов из чата", "Preview bans from chat"),tr("Предпросмотр мутов из чата", "Preview mutes from chat"),tr("Предпросмотр войсмутов из чата", "Preview voice mutes from chat"),tr("Проверять повторы по личному журналу", "Check duplicates in your local journal"),tr("Сообщать результат команды", "Show command outcomes")};
        boolean[] values={settings().enabled,settings().quickSanction,settings().previewBan,settings().previewMute,settings().previewVoiceMute,settings().duplicateGuard,settings().commandResults};
        for(int i=0;i<labels.length;i++){final int option=i;clippedButton(g,x,y,w,(values[i]?"☑ ":"☐ ")+labels[i],mx,my,()->{switch(option){case 0->settings().enabled=!settings().enabled;case 1->settings().quickSanction=!settings().quickSanction;case 2->settings().previewBan=!settings().previewBan;case 3->settings().previewMute=!settings().previewMute;case 4->settings().previewVoiceMute=!settings().previewVoiceMute;case 5->settings().duplicateGuard=!settings().duplicateGuard;case 6->settings().commandResults=!settings().commandResults;}saveSettings();});y+=28;}
        y=paragraph(g,tr("Интервал проверки повторов, минуты", "Duplicate check window, minutes"),x,y,w,MUTED)+5;input(g,duplicateWindow,x,y,w,mx,my,delta);y+=34;
        y=paragraph(g,tr("Ожидание подтверждения, секунды", "Confirmation timeout, seconds"),x,y,w,MUTED)+5;input(g,timeout,x,y,w,mx,my,delta);y+=34;
        clippedButton(g,x,y,w,tr("Формат срока: ", "Duration format: ")+settings().durationFormat,mx,my,()->{var formats=List.of("COMPACT","SECONDS","SECONDS_SUFFIX","MINUTES");settings().durationFormat=formats.get((formats.indexOf(settings().durationFormat)+1)%formats.size());saveSettings();});y+=30;
        y=paragraph(g,tr("COMPACT: 2h30m · SECONDS: 9000 · SECONDS_SUFFIX: 9000s · MINUTES: 150. Выберите формат вашего сервера.", "COMPACT: 2h30m · SECONDS: 9000 · SECONDS_SUFFIX: 9000s · MINUTES: 150. Select your server's format."),x,y,w,MUTED)+8;
        input(g,permanent,x,y,w,mx,my,delta);y+=34;
        clippedButton(g,x,y,w,tr("Сохранить интервалы и бессрочный срок", "Save intervals and permanent token"),mx,my,()->{
            try{int window=Integer.parseInt(duplicateWindow.getValue()),seconds=Integer.parseInt(timeout.getValue());if(window<1||window>10080||seconds<5||seconds>60)throw new IllegalArgumentException();
                String token=permanent.getValue().strip();if(!token.isEmpty())new SanctionDuration.Value(0,true).format(settings().durationFormat,token);
                settings().duplicateWindowMinutes=window;settings().confirmationTimeoutSeconds=seconds;settings().permanentToken=token;saveSettings();notice=tr("Настройки сохранены", "Settings saved");
            }catch(IllegalArgumentException invalid){notice=tr("Интервал: 1–10080 минут; ожидание: 5–60 секунд; обозначение срока — одно слово", "Window: 1–10080 minutes; timeout: 5–60 seconds; duration token: one word");}
        });y+=34;
        y=paragraph(g,tr("Предпросмотр чата распознаёт только ваши заполненные шаблоны. Результат без распознанного ответа остаётся неподтверждённым.", "Chat previews recognize only your configured templates. Without a recognized response, an outcome remains unconfirmed."),x,y,w,MUTED);
        return y-bodyTop+scroll+10;
    }
    private static void saveSettings(){settings().sanitize();BloodStaffClient.saveConfig();}
    private void input(GuiGraphicsExtractor g,GuiTextField f,int x,int y,int w,int mx,int my,float delta){if(y<bodyTop||y+26>bodyBottom){f.setFocused(false);return;}UiDraw.border(g,x,y,w,26,5,ThemeColors.surface(0xFF15151C),f.isFocused()?ThemeColors.accent():ThemeColors.surface(0xFF55555F));f.setX(x+6);f.setY(y+1);f.setWidth(Math.max(1,w-12));f.setHeight(24);visible.add(f);f.render(g,mx,my,delta);}
    private void clippedButton(GuiGraphicsExtractor g,int x,int y,int w,String text,int mx,int my,Runnable action){if(y>=bodyTop&&y+21<=bodyBottom)button(g,x,y,Math.max(1,w),text,mx,my,action);}
    private int paragraph(GuiGraphicsExtractor g,String value,int x,int y,int w,int color){for(String line:wrap(value,w)){if(y>=bodyTop&&y+13<=bodyBottom)text(g,line,x,y,color);y+=16;}return y;}
    private static List<StaffActionParser.Kind> kinds(){return List.of(StaffActionParser.Kind.BAN,StaffActionParser.Kind.MUTE,StaffActionParser.Kind.VOICE_MUTE);}
    public static String kind(StaffActionParser.Kind kind){return switch(kind){case BAN->tr("Бан", "Ban");case MUTE->tr("Мут", "Mute");case VOICE_MUTE->tr("Войсмут", "Voice mute");case REPORT->tr("Жалоба", "Report");};}
    public static String error(String code){return switch(code==null?"":code){
        case "nickname"->tr("Введите корректный ник игрока", "Enter a valid player nickname");
        case "duration"->tr("Срок: 2ч 30м, 3д или «навсегда»; максимум 3650 дней", "Duration: 2h 30m, 3d or permanent; maximum 3650 days");
        case "whole_minutes"->tr("Серверный формат требует целые минуты", "The server format requires whole minutes");
        case "permanent_token"->tr("Сначала настройте серверное обозначение бессрочного срока", "Configure your server's permanent duration token first");
        case "reason"->tr("Введите причину наказания", "Enter the punishment reason");
        case "id"->tr("В записи нет подтверждённого ID; используйте шаблон с %nick%", "No confirmed ID in this entry; use a template with %nick%");
        case "revoked"->tr("Наказание уже отмечено как снятое", "This punishment is already marked as removed");
        case "command","template"->tr("Настройте команду с / и %nick% (для снятия также доступен %id%). Другие поля: %duration%, %reason%", "Configure a /command with %nick% (removal also supports %id%). Other fields: %duration%, %reason%");
        default->tr("Проверьте длину и содержимое полей; переносы строк недопустимы", "Check field lengths and content; line breaks are not allowed");
    };}
    @Override protected boolean panelMouseClicked(MouseButtonEvent event,boolean doubled){visible.forEach(f->f.setFocused(false));for(var f:visible)if(f.mouseClicked(event,doubled))return true;return super.panelMouseClicked(event,doubled);}
    @Override protected boolean panelMouseDragged(MouseButtonEvent event,double dx,double dy){for(var f:visible)if(f.mouseDragged(event,dx,dy))return true;return super.panelMouseDragged(event,dx,dy);}
    @Override protected boolean panelMouseReleased(MouseButtonEvent event){for(var f:visible)if(f.mouseReleased(event))return true;return super.panelMouseReleased(event);}
    @Override public boolean keyPressed(KeyEvent event){for(var f:visible)if(f.keyPressed(event))return true;return super.keyPressed(event);}
    @Override public boolean charTyped(CharacterEvent event){for(var f:visible)if(f.charTyped(event))return true;return super.charTyped(event);}
}
