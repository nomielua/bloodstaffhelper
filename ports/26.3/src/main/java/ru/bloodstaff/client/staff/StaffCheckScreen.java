package ru.bloodstaff.client.staff;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.gui.GuiTextField;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Explicit calls, timer and reviewed result drafts. Commands are never invented. */
public final class StaffCheckScreen extends StaffUtilityScreen {
    private final GuiTextField nickname=field(tr("Ник игрока", "Player nickname"),16);
    private final GuiTextField seconds=field(tr("Секунды, 0 — без таймера", "Seconds, 0 = no timer"),5);
    private final GuiTextField call=field(tr("Ваша команда вызова с %nick%", "Your check call command with %nick%"),256);
    private final GuiTextField message=field("/msg %nick% <сообщение>",256);
    private final GuiTextField refusalDuration=field(tr("Срок за отказ, пусто — заполнить позже", "Refusal duration, empty = fill later"),64);
    private final GuiTextField refusalReason=field(tr("Ваша причина отказа", "Your refusal reason"),160);
    private final GuiTextField confessionDuration=field(tr("Срок за признание, пусто — заполнить позже", "Confession duration, empty = fill later"),64);
    private final GuiTextField confessionReason=field(tr("Ваша причина признания", "Your confession reason"),160);
    private boolean options;
    public StaffCheckScreen(Screen parent){
        super(parent,tr("Помощник проверок", "Check assistant"));var c=BloodStaffClient.config().staffChecks;
        seconds.setValue(Integer.toString(c.timerSeconds));seconds.setFilter(s->s.matches("[0-9]*"));call.setValue(c.callCommand);message.setValue(c.postCallMessage);
        refusalDuration.setValue(c.refusalDuration);refusalReason.setValue(c.refusalReason);confessionDuration.setValue(c.confessionDuration);confessionReason.setValue(c.confessionReason);
    }
    @Override protected int preferredPanelWidth(){return 730;}
    @Override protected int preferredPanelHeight(){return 480;}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(!begin(g,tr("Помощник проверок", "Check assistant"),mx,my))return;
        var c=BloodStaffClient.config().staffChecks;int x=left+14,y=bodyTop,w=panelWidth-28,half=(w-8)/2;
        action(g,x,y,half,c.enabled?tr("Модуль: включён","Module: on"):tr("Модуль: выключен","Module: off"),mx,my,()->{c.enabled=!c.enabled;BloodStaffClient.saveConfig();});
        action(g,x+half+8,y,half,options?tr("Проверки","Checks"):tr("Настройки","Settings"),mx,my,()->{options=!options;scroll=0;unfocus();});
        int oldTop=bodyTop;bodyTop=y+32;
        if(options)settings(g,mx,my,delta);else checks(g,mx,my,delta);
        bodyTop=oldTop;footer(g,notice.isEmpty()?tr("Локальный помощник · доступные координаты · решение и команды подтверждает стафф","Local assistant · available coordinates only · staff confirms decisions and commands"):notice);
    }
    private void settings(GuiGraphicsExtractor g,int mx,int my,float delta){
        var c=BloodStaffClient.config().staffChecks;int x=left+14,y=bodyTop-scroll,w=panelWidth-28;
        line(g,tr("Команда вызова · обязательно / и %nick%, если вызываете из меню", "Call command · use / and %nick% to call from this menu"),x,y,w,TEXT);y+=20;input(g,call,x,y,w,mx,my,delta);y+=38;
        line(g,tr("После вызова · %nick% подставится, сообщение введите сами", "After the call · %nick% is replaced; enter your own message"),x,y,w,TEXT);y+=20;input(g,message,x,y,w,mx,my,delta);y+=36;
        line(g,tr("Можно заменить /msg другой командой или убрать / для обычного чата.", "Replace /msg with another command, or omit / for ordinary chat."),x,y,w,MUTED);y+=18;
        line(g,tr("Подсказка в пустом поле ничего не отправляет.", "The empty field's placeholder is never sent."),x,y,w,MUTED);y+=28;
        line(g,tr("Длительность обратного таймера, секунды", "Countdown duration, seconds"),x,y,w,TEXT);y+=20;input(g,seconds,x,y,Math.max(100,w/3),mx,my,delta);
        action(g,x+w/3+12,y+2,Math.max(1,w-w/3-12),c.showTimer?tr("HUD таймера: включён","Timer HUD: on"):tr("HUD таймера: выключен","Timer HUD: off"),mx,my,()->{c.showTimer=!c.showTimer;BloodStaffClient.saveConfig();});y+=40;
        line(g,tr("Черновик при отказе · наказание не отправляется автоматически", "Refusal draft · punishment is never sent automatically"),x,y,w,TEXT);y+=20;
        input(g,refusalDuration,x,y,(w-8)/3,mx,my,delta);input(g,refusalReason,x+(w-8)/3+8,y,w-(w-8)/3-8,mx,my,delta);y+=40;
        line(g,tr("Черновик при признании", "Confession draft"),x,y,w,TEXT);y+=20;
        input(g,confessionDuration,x,y,(w-8)/3,mx,my,delta);input(g,confessionReason,x+(w-8)/3+8,y,w-(w-8)/3-8,mx,my,delta);y+=40;
        action(g,x,y,w,tr("Сохранить настройки", "Save settings"),mx,my,()->{
            try{
                int duration=Integer.parseInt(seconds.getValue());if(duration<0||duration>86400)throw new IllegalArgumentException();
                // Validate structure without converting a displayed placeholder into configured content.
                String command=StaffCheckSession.message(call.getValue(),"ExampleNick");
                if(!command.isEmpty()&&(!command.startsWith("/")||!call.getValue().contains("%nick%")))throw new IllegalArgumentException();
                StaffCheckSession.message(message.getValue(),"ExampleNick");
                c.timerSeconds=duration;c.callCommand=call.getValue();c.postCallMessage=message.getValue();c.refusalDuration=refusalDuration.getValue();c.refusalReason=refusalReason.getValue();
                c.confessionDuration=confessionDuration.getValue();c.confessionReason=confessionReason.getValue();c.sanitize();BloodStaffClient.saveConfig();notice=tr("Настройки сохранены", "Settings saved");
            }catch(IllegalArgumentException invalid){notice=tr("Проверьте команду, текст и таймер 0–86400. Подсказку отправлять нельзя.","Check command, message and timer 0–86400. Placeholders cannot be sent.");}
        });
        scrollbar(g,458);
    }
    private void checks(GuiGraphicsExtractor g,int mx,int my,float delta){
        int x=left+14,y=bodyTop,w=panelWidth-28;
        var active=StaffUtilityModules.checks().active();
        if(active.isEmpty()){
            input(g,nickname,x,y,w,mx,my,delta);y+=34;
            action(g,x,y,(w-8)/2,tr("Вызвать по своему шаблону", "Call using my template"),mx,my,()->prepare(false));
            action(g,x+(w+8)/2,y,(w-8)/2,tr("Вызов уже отправлен", "Call already sent"),mx,my,()->prepare(true));y+=34;
            for(String line:wrap(tr("В предпросмотре можно скопировать команду вызова и сообщение. Шаблоны задаются в настройках.","Use the preview to copy the call command and message. Set both templates in Settings."),w)){line(g,line,x,y,w,MUTED);y+=16;}
            y+=16;
        }else{
            var check=active.get();long remaining=StaffUtilityModules.checks().remainingSeconds(StaffUtilityModules.now());
            line(g,check.nickname()+" · "+(check.deadline()==0?tr("Без таймера","No timer"):StaffUtilityModules.formatTime(remaining)),x,y,w,TEXT);y+=24;
            line(g,tr("Записано локально. Принятие команды сервером не подтверждено этим таймером.","Recorded locally. This timer does not confirm that the server accepted a command."),x,y,w,MUTED);y+=24;
            var p=check.position();
            String position=p==null?tr("Позиция недоступна клиенту", "Position unavailable to this client"):
                    String.format(Locale.ROOT,"%s · %.1f, %.1f, %.1f",p.dimension(),p.x(),p.y(),p.z());
            line(g,position,x,y,w,MUTED);y+=22;
            if(p!=null){action(g,x,y,w,tr("Копировать позицию перед проверкой", "Copy position before check"),mx,my,()->copy(position));y+=30;}
            int third=(w-12)/3;
            action(g,x,y,third,tr("Отказ → черновик бана", "Refusal → ban draft"),mx,my,()->draft(check,false));
            action(g,x+third+6,y,third,tr("Признание → черновик", "Confession → draft"),mx,my,()->draft(check,true));
            action(g,x+2*(third+6),y,third,tr("Читы не найдены", "No cheats found"),mx,my,()->StaffUtilityModules.finish(tr("Читы не найдены — отмечено стаффом", "No cheats found — marked by staff")));y+=30;
            action(g,x,y,w,tr("Завершить без наказания", "Finish without punishment"),mx,my,()->StaffUtilityModules.finish(tr("Завершено вручную", "Finished manually")));y+=36;
        }
        line(g,tr("Недавние локальные результаты этого подключения", "Recent local results for this connection"),x,y,w,TEXT);y+=24;
        int listTop=y,oldTop=bodyTop;bodyTop=listTop;
        var history=StaffUtilityModules.checks().history();maximumScroll=Math.max(0,history.size()*30-(bodyBottom-listTop));scroll=Math.clamp(scroll,0,maximumScroll);
        for(int i=0;i<history.size();i++){var e=history.get(i);line(g,e.nickname()+" · "+e.outcome(),x,listTop+i*30-scroll,w,MUTED);}
        bodyTop=oldTop;
    }
    private void prepare(boolean already){
        try{minecraft.gui.setScreen(new CheckPreviewScreen(this,StaffUtilityModules.prepare(nickname.getValue(),already)));}
        catch(Exception failed){notice=tr("Включите модуль, подключитесь к серверу, проверьте ник и шаблоны", "Enable the module, connect to a server and check nickname/templates");}
    }
    private void draft(StaffCheckSession.Check check,boolean confession){
        if(!SanctionModules.available()){notice=tr("Включите конструктор наказаний для подготовки черновика", "Enable the punishment builder to prepare a draft");return;}
        var c=BloodStaffClient.config().staffChecks;
        SanctionModules.openDraft(this,check.nickname(),StaffActionParser.Kind.BAN,confession?c.confessionDuration:c.refusalDuration,confession?c.confessionReason:c.refusalReason);
        // Preparing a draft is not a confirmed punishment and does not finish the check.
    }
}
