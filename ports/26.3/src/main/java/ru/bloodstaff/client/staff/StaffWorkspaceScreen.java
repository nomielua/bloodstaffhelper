package ru.bloodstaff.client.staff;

import java.nio.file.Path;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Util;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.config.StaffWorkspaceSettings;
import ru.bloodstaff.client.gui.CustomFont;
import ru.bloodstaff.client.gui.GuiTextField;
import ru.bloodstaff.client.gui.ThemeColors;
import ru.bloodstaff.client.gui.UiDraw;
import ru.bloodstaff.client.modules.ModuleDetailScreen;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Local confirmed history and staff tools, with no hardcoded rules or automatically sent commands. */
public final class StaffWorkspaceScreen extends ModuleDetailScreen {
    private enum Tab { JOURNAL, SHIFT, PLAYERS, SETTINGS }
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM HH:mm:ss").withZone(ZoneId.systemDefault());
    private static BiConsumer<Screen, StaffJournalStore.Entry> removalHandler;
    private Tab tab = Tab.JOURNAL;
    private final GuiTextField search = field(tr("Ник, причина, номер жалобы", "Nickname, reason, report ID"),128);
    private final GuiTextField from = field(tr("С: ГГГГ-ММ-ДД", "From: YYYY-MM-DD"),10);
    private final GuiTextField until = field(tr("По: ГГГГ-ММ-ДД", "Until: YYYY-MM-DD"),10);
    private final GuiTextField nickname = field(tr("Ник игрока", "Nickname"),16);
    private final GuiTextField minutes = field(tr("Минуты", "Minutes"),5);
    private final GuiTextField reminder = field(tr("Текст напоминания", "Reminder text"),500);
    private final GuiTextField observe = field(tr("Команда наблюдения с %nick%", "Observation command with %nick%"),256);
    private final GuiTextField idle = field(tr("Минуты, 0 — выключено", "Minutes, 0 = disabled"),3);
    private final List<GuiTextField> visibleFields = new ArrayList<>();
    private String selected = "", notice = "";
    public StaffWorkspaceScreen(Screen parent) {
        super(parent,tr("Инструменты стаффа", "Staff workspace"));
        minutes.setValue("5"); observe.setValue(settings().observeCommand); idle.setValue(Integer.toString(settings().idleMinutes));
        minutes.setFilter(s -> s.matches("[0-9]*")); idle.setFilter(s -> s.matches("[0-9]*"));
        for (var f : List.of(search,from,until)) f.setResponder(s -> scroll = 0);
    }
    public static void setRemovalHandler(BiConsumer<Screen,StaffJournalStore.Entry> handler) { removalHandler = handler; }
    private static GuiTextField field(String hint, int length) {
        var field = new GuiTextField(0,0,100,24,hint); field.setMaxLength(length); field.setTextSize(11); return field;
    }
    private static StaffWorkspaceSettings settings() { return BloodStaffClient.config().staffWorkspace; }
    @Override protected int preferredPanelWidth() { return 740; }
    @Override protected int preferredPanelHeight() { return 480; }
    private void switchTo(Tab next) { tab = next; scroll = 0; notice = ""; visibleFields.forEach(f -> f.setFocused(false)); }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g,tr("Инструменты стаффа", "Staff workspace"),mx,my); visibleFields.clear();
        int w = Math.max(1,(panelWidth-40)/4), y = bodyTop;
        String[] labels = {tr("Журнал", "Journal"),tr("Смена", "Shift"),tr("Игроки", "Players"),tr("Настройки", "Settings")};
        for (int i=0;i<4;i++) { final var next = Tab.values()[i]; button(g,left+14+i*(w+4),y,w,(tab==next?"● ":"")+labels[i],mx,my,()->switchTo(next)); }
        bodyTop += 30;
        g.enableScissor(left+10,bodyTop,left+panelWidth-10,bodyBottom);
        try {
            switch(tab) { case JOURNAL -> journal(g,mx,my,delta); case SHIFT -> shifts(g,mx,my);
                case PLAYERS -> players(g,mx,my,delta); case SETTINGS -> options(g,mx,my,delta); }
        } finally { g.disableScissor(); }
        footer(g,notice.isEmpty()?tr("Локальные данные этого аккаунта и сервера · команды требуют подтверждения", "Local to this account and server · commands require confirmation"):notice);
    }
    private void input(GuiGraphicsExtractor g, GuiTextField field, int x,int y,int w,int mx,int my,float delta) {
        if(y<bodyTop || y+26>bodyBottom) { field.setFocused(false); return; }
        UiDraw.border(g,x,y,w,26,5,ThemeColors.surface(0xFF15151C),field.isFocused()?ThemeColors.accent():ThemeColors.surface(0xFF55555F));
        field.setX(x+6);field.setY(y+1);field.setWidth(Math.max(1,w-12));field.setHeight(24);visibleFields.add(field);field.render(g,mx,my,delta);
    }
    private void clippedButton(GuiGraphicsExtractor g,int x,int y,int w,String label,int mx,int my,Runnable action) {
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,x,y,w,label,mx,my,action);
    }
    private void line(GuiGraphicsExtractor g,String value,int x,int y,int w,int color) {
        if(y>=bodyTop&&y+12<=bodyBottom)text(g,CustomFont.regular().ellipsize(value,11,Math.max(1,w)),x,y,color);
    }
    private void journal(GuiGraphicsExtractor g,int mx,int my,float delta) {
        int x=left+14, y=bodyTop, total=panelWidth-28, dateWidth=Math.max(80,Math.min(135,total/4));
        input(g,search,x,y,total-dateWidth*2-12,mx,my,delta);
        input(g,from,x+total-dateWidth*2-8,y,dateWidth,mx,my,delta);
        input(g,until,x+total-dateWidth,y,dateWidth,mx,my,delta);
        long start=0,end=Long.MAX_VALUE;
        try {
            if(!from.getValue().isBlank())start=LocalDate.parse(from.getValue()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if(!until.getValue().isBlank())end=LocalDate.parse(until.getValue()).plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if(end<=start)throw new IllegalArgumentException();
        } catch(Exception invalid) {
            line(g,tr("Введите даты ГГГГ-ММ-ДД; пустые поля — весь период", "Use YYYY-MM-DD; empty fields include all dates"),x,y+39,total,MUTED);maximumScroll=0;return;
        }
        var entries=StaffModules.journal().search(StaffModules.scope(),search.getValue(),start,end);
        int col=Math.max(120,(total-16)/2), listTop=y+36;
        maximumScroll=Math.max(0,entries.size()*45-(bodyBottom-listTop));scroll=Math.clamp(scroll,0,maximumScroll);
        if(entries.isEmpty()) {
            line(g,settings().journal?tr("Подтверждённых действий пока нет", "No confirmed actions yet"):tr("Включите журнал в Настройках", "Enable journal in Settings"),x,listTop+5,total,MUTED);return;
        }
        for(int i=0;i<entries.size();i++) {
            var e=entries.get(i);int row=listTop+i*45-scroll;
            if(row<listTop||row+40>bodyBottom)continue;
            if(e.key().equals(selected))UiDraw.rounded(g,x-2,row-2,col+4,42,5,ThemeColors.accent());
            button(g,x,row,col,kind(e.kind())+" · "+(e.target().isEmpty()?"#"+e.id():e.target())+(e.revoked()?" ↶":""),mx,my,()->selected=e.key());
            line(g,DATE.format(Instant.ofEpochMilli(e.time()))+(e.id().isEmpty()?"":" · #"+e.id()),x+5,row+26,col-10,MUTED);
        }
        var chosen=entries.stream().filter(e->e.key().equals(selected)).findFirst().orElse(entries.getFirst());selected=chosen.key();
        int rx=x+col+16,rw=total-col-16,ry=listTop;
        line(g,kind(chosen.kind())+" · "+chosen.target(),rx,ry,rw,TEXT);ry+=19;
        line(g,DATE.format(Instant.ofEpochMilli(chosen.time())),rx,ry,rw,MUTED);ry+=19;
        if(chosen.revoked()) { line(g,tr("Отменено: ", "Revoked by: ")+chosen.revokedBy(),rx,ry,rw,0xFF8CCFA8);ry+=19; }
        clippedButton(g,rx,ry,rw,tr("Скопировать подтверждение", "Copy confirmation"),mx,my,()->copy(chosen.confirmation()));ry+=28;
        if(!chosen.revocationConfirmation().isEmpty()) { clippedButton(g,rx,ry,rw,tr("Подтверждение отмены", "Copy revocation"),mx,my,()->copy(chosen.revocationConfirmation()));ry+=28; }
        if(removalHandler!=null&&!chosen.revoked()&&chosen.kind()!=StaffActionParser.Kind.REPORT) {
            clippedButton(g,rx,ry,rw,tr("Подготовить снятие наказания", "Prepare removal"),mx,my,()->removalHandler.accept(this,chosen));ry+=28;
        }
        if(!chosen.screenshot().isEmpty()) {
            clippedButton(g,rx,ry,rw,tr("Открыть скриншот", "Open screenshot"),mx,my,()->{
                try { com.mojang.blaze3d.Blaze3D.openPath(StaffModules.journal().screenshot(minecraft.gameDirectory.toPath(),chosen)); }
                catch(Exception failure){notice=tr("Скриншот недоступен", "Screenshot unavailable");}
            });ry+=28;
        }
        clippedButton(g,rx,ry,rw,tr("Папка скриншотов", "Screenshots folder"),mx,my,()->com.mojang.blaze3d.Blaze3D.openPath(minecraft.gameDirectory.toPath().resolve("screenshots")));ry+=30;
        for(String text:wrap(tr("Перетащите PNG из папки screenshots, чтобы прикрепить к выбранной записи.", "Drop a PNG from screenshots to attach it to the selected entry."),rw)) {line(g,text,rx,ry,rw,MUTED);ry+=15;}
        ry+=8;
        for(String text:wrap(chosen.confirmation(),rw)) {line(g,text,rx,ry,rw,TEXT);ry+=15;}
    }
    private void shifts(GuiGraphicsExtractor g,int mx,int my) {
        int x=left+14,y=bodyTop,total=panelWidth-28,w=Math.max(1,(total-16)/3);
        var clock=StaffModules.shift();
        button(g,x,y,w,clock.active()?tr("Завершить смену", "Finish shift"):tr("Начать смену", "Start shift"),mx,my,()->{
            if(clock.active())StaffModules.finishShift();else if(!StaffModules.startShift())notice=tr("Включите смены и подключитесь к серверу", "Enable shifts and connect to a server");
        });
        button(g,x+w+8,y,w,clock.paused()?tr("Продолжить", "Resume"):tr("Перерыв", "Pause"),mx,my,()->StaffModules.pauseShift(!clock.paused()));
        button(g,x+2*(w+8),y,w,tr("Копировать отчёт", "Copy report"),mx,my,()->{
            var past=StaffModules.journal().shifts(StaffModules.scope());
            if(clock.active())copy(clock.snapshot().report());else if(!past.isEmpty())copy(past.getFirst().report());else notice=tr("Завершённых смен ещё нет", "No completed shifts yet");
        });
        y+=34;
        button(g,x,y,total,tr("Статистика по дням и режимам","Statistics by day and mode"),mx,my,()->minecraft.gui.setScreen(new StaffHistoryScreen(this)));y+=34;
        if(StaffModules.recoveryAvailable()){
            line(g,tr("Найдена незавершённая смена. Время вне игры не учитывается.","An unfinished shift was found. Offline time is excluded."),x,y,total,MUTED);y+=22;
            button(g,x,y,total/2-4,tr("Восстановить смену","Recover shift"),mx,my,()->{if(!StaffModules.recoverShift())notice=tr("Включите смены и войдите на тот же сервер","Enable shifts and join the same server");});
            button(g,x+total/2+4,y,total/2-4,tr("Не восстанавливать","Discard recovery"),mx,my,StaffModules::discardRecovery);y+=34;
        }
        if(clock.active()) {
            var s=clock.snapshot();
            line(g,(clock.paused()?tr("Перерыв", "Break"):tr("Смена идёт", "Shift active"))+" · "+tr("Работа ", "Work ")+StaffShiftClock.duration(s.workMillis())
                    +" · "+tr("Наблюдение ", "Spectating ")+StaffShiftClock.duration(s.spectatorMillis())+" · "+tr("Перерыв ", "Break ")+StaffShiftClock.duration(s.breakMillis()),x,y,total,TEXT);y+=22;
            line(g,tr("Баны / муты / войсмуты / жалобы: ", "Bans / mutes / voice / reports: ")+s.bans()+" / "+s.mutes()+" / "+s.voiceMutes()+" / "+s.reports(),x,y,total,MUTED);y+=22;
        }
        line(g,tr("Завершённые смены", "Completed shifts"),x,y,total,TEXT);y+=24;
        var past=StaffModules.journal().shifts(StaffModules.scope());int listTop=y;
        maximumScroll=Math.max(0,past.size()*42-(bodyBottom-listTop));scroll=Math.clamp(scroll,0,maximumScroll);
        if(past.isEmpty())line(g,tr("Отчётов пока нет", "No reports yet"),x,y,total,MUTED);
        for(int i=0;i<past.size();i++) {
            var s=past.get(i);int ry=listTop+i*42-scroll;if(ry<listTop||ry+35>bodyBottom)continue;
            line(g,DATE.format(Instant.ofEpochMilli(s.startedAt()))+" · "+StaffShiftClock.duration(s.workMillis())+" · "+tr("жалобы: ", "reports: ")+s.reports(),x,ry+5,total-112,TEXT);
            button(g,x+total-104,ry,104,tr("Копировать", "Copy"),mx,my,()->copy(s.report()));
        }
    }
    private void players(GuiGraphicsExtractor g,int mx,int my,float delta) {
        int x=left+14,y=bodyTop,total=panelWidth-28,nw=Math.max(90,total/3);
        input(g,nickname,x,y,nw,mx,my,delta);input(g,minutes,x+nw+8,y,80,mx,my,delta);
        button(g,x+nw+96,y+2,Math.max(1,total-nw-96),tr("Следить за возвращением", "Watch for return"),mx,my,()->{
            if(StaffModules.players().watch(StaffModules.scope(),nickname.getValue()))notice=tr("Игрок добавлен; включите Возвращение в Настройках", "Added; enable Returns in Settings");else notice=tr("Проверьте ник и список отслеживания", "Check nickname and watch list");
        });y+=34;
        input(g,reminder,x,y,total-130,mx,my,delta);
        button(g,x+total-122,y+2,122,tr("Напомнить", "Add reminder"),mx,my,()->{
            try {
                long delay=Long.parseLong(minutes.getValue());
                if(delay<1||delay>43200||!StaffModules.players().remind(StaffModules.scope(),nickname.getValue(),reminder.getValue(),System.currentTimeMillis()+delay*60_000))throw new IllegalArgumentException();
                notice=tr("Напоминание создано; включите напоминания в Настройках", "Created; enable Reminders in Settings");
            }catch(Exception invalid){notice=tr("Введите ник, текст и 1–43200 минут", "Enter nickname, text and 1–43200 minutes");}
        });y+=37;
        var pending=StaffModules.players().reminders(StaffModules.scope());var watched=StaffModules.players().watches(StaffModules.scope());var observed=StaffModules.players().observations(StaffModules.scope());
        int listTop=y,content=(pending.size()+watched.size()+observed.size())*31+72;
        maximumScroll=Math.max(0,content-(bodyBottom-listTop));scroll=Math.clamp(scroll,0,maximumScroll);y-=scroll;
        g.enableScissor(left+10,listTop,left+panelWidth-10,bodyBottom);
        int savedTop=bodyTop;bodyTop=listTop;
        try {
            line(g,tr("Напоминания", "Reminders"),x,y,total,MUTED);y+=24;
            for(var r:pending){ final var item=r;line(g,r.nickname()+" · "+DATE.format(Instant.ofEpochMilli(r.dueAt()))+" · "+r.text(),x,y+5,total-82,TEXT);
                clippedButton(g,x+total-74,y,74,tr("Удалить", "Delete"),mx,my,()->StaffModules.players().removeReminder(StaffModules.scope(),item.id()));y+=31;}
            line(g,tr("Возвращение в текущий режим", "Returns to the current mode"),x,y,total,MUTED);y+=24;
            for(var watch:watched){ final var item=watch;line(g,watch.nickname(),x,y+5,total-82,TEXT);
                clippedButton(g,x+total-74,y,74,tr("Убрать", "Remove"),mx,my,()->StaffModules.players().unwatch(StaffModules.scope(),item.nickname()));y+=31;}
            line(g,tr("История наблюдения", "Observation history"),x,y,total,MUTED);y+=24;
            for(var observation:observed){ final var item=observation;line(g,observation.nickname()+" · "+StaffShiftClock.duration(observation.millis())+" · "+DATE.format(Instant.ofEpochMilli(observation.startedAt())),x,y+5,total-190,TEXT);
                clippedButton(g,x+total-180,y,84,tr("Ник", "Copy nick"),mx,my,()->copy(item.nickname()));
                clippedButton(g,x+total-88,y,88,tr("Вернуться", "Return"),mx,my,()->prepareObservation(item.nickname()));y+=31;}
        }finally{bodyTop=savedTop;g.disableScissor();}
    }
    private void prepareObservation(String name) {
        String template=settings().observeCommand;
        if(template.isBlank()){notice=tr("Задайте команду наблюдения с %nick% в Настройках", "Set an observation command with %nick% in Settings");return;}
        // Clipboard is an explicit draft. The player pastes/reviews/sends it through normal chat.
        copy(template.replace("%nick%",name));notice=tr("Команда скопирована. Вставьте в чат и проверьте перед отправкой", "Command copied. Paste into chat and review before sending");
    }
    private void options(GuiGraphicsExtractor g,int mx,int my,float delta) {
        int x=left+14,y=bodyTop-scroll,total=panelWidth-28;
        boolean[] values={settings().journal,settings().shifts,settings().reminders,settings().returns,settings().observations,settings().status};
        String[] labels={tr("Журнал модерации", "Moderation journal"),tr("Смена стаффа", "Staff shifts"),tr("Напоминания по игрокам", "Player reminders"),tr("Возвращение игроков", "Player returns"),tr("История наблюдения", "Observation history"),tr("Плашка служебного режима", "Staff status HUD")};
        for(int i=0;i<labels.length;i++) {final int index=i;line(g,labels[i],x,y+5,total-110,TEXT);
            clippedButton(g,x+total-100,y,100,values[i]?tr("Включено", "On"):tr("Выключено", "Off"),mx,my,()->{
                switch(index){case 0->settings().journal=!settings().journal;case 1->settings().shifts=!settings().shifts;case 2->settings().reminders=!settings().reminders;
                    case 3->settings().returns=!settings().returns;case 4->settings().observations=!settings().observations;case 5->settings().status=!settings().status;}
                BloodStaffClient.saveConfig();
            });y+=30;}
        line(g,tr("Предложить перерыв после бездействия, минут", "Suggest a break after idle minutes"),x,y,total,TEXT);y+=20;
        input(g,idle,x,y,170,mx,my,delta);clippedButton(g,x+180,y+2,110,tr("Сохранить", "Save"),mx,my,()->{
            try{settings().idleMinutes=Integer.parseInt(idle.getValue());settings().sanitize();idle.setValue(Integer.toString(settings().idleMinutes));BloodStaffClient.saveConfig();}catch(Exception bad){notice=tr("Введите 0–120 минут", "Enter 0–120 minutes");}
        });y+=36;
        line(g,tr("Команда возврата к наблюдению · %nick% подставится", "Return-to-observation command · %nick% is replaced"),x,y,total,TEXT);y+=20;
        input(g,observe,x,y,total-120,mx,my,delta);clippedButton(g,x+total-110,y+2,110,tr("Сохранить", "Save"),mx,my,()->{settings().observeCommand=observe.getValue();settings().sanitize();BloodStaffClient.saveConfig();notice=tr("Шаблон сохранён", "Template saved");});
        maximumScroll=Math.max(0,330-(bodyBottom-bodyTop));scroll=Math.clamp(scroll,0,maximumScroll);
    }
    private void copy(String value) { minecraft.keyboardHandler.setClipboard(value); notice=tr("Скопировано", "Copied"); }
    private static String kind(StaffActionParser.Kind kind) {return switch(kind){case BAN->tr("Бан", "Ban");case MUTE->tr("Мут", "Mute");case VOICE_MUTE->tr("Войсмут", "Voice mute");case REPORT->tr("Жалоба", "Report");};}
    @Override public void onFilesDrop(List<Path> paths) {
        if(tab!=Tab.JOURNAL||selected.isEmpty()||paths.size()!=1){notice=tr("Выберите запись журнала и перетащите один PNG", "Select a journal entry and drop one PNG");return;}
        try {notice=StaffModules.journal().attach(StaffModules.scope(),selected,minecraft.gameDirectory.toPath(),paths.getFirst())?tr("Скриншот прикреплён", "Screenshot attached"):tr("Запись не найдена", "Entry not found");}
        catch(Exception failure){notice=tr("Нужен PNG из папки screenshots этой сборки", "Choose a PNG from this instance's screenshots folder");}
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event,boolean doubled) {
        visibleFields.forEach(f->f.setFocused(false));for(var field:visibleFields)if(field.mouseClicked(event,doubled))return true;
        return super.panelMouseClicked(event,doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event,double dx,double dy) {
        for(var field:visibleFields)if(field.mouseDragged(event,dx,dy))return true;return super.panelMouseDragged(event,dx,dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) {
        for(var field:visibleFields)if(field.mouseReleased(event))return true;return super.panelMouseReleased(event);
    }
    @Override public boolean keyPressed(KeyEvent event) {for(var field:visibleFields)if(field.keyPressed(event))return true;return super.keyPressed(event);}
    @Override public boolean charTyped(CharacterEvent event) {for(var field:visibleFields)if(field.charTyped(event))return true;return super.charTyped(event);}
}
