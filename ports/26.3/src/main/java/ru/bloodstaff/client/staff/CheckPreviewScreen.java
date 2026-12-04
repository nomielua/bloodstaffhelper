package ru.bloodstaff.client.staff;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import static ru.bloodstaff.client.hud.HudStyle.tr;

final class CheckPreviewScreen extends StaffUtilityScreen {
    private final StaffUtilityModules.CheckPlan plan;
    private boolean submitted;
    CheckPreviewScreen(Screen parent,StaffUtilityModules.CheckPlan plan){super(parent,tr("Предпросмотр проверки", "Check preview"));this.plan=plan;}
    @Override protected int preferredPanelWidth(){return 700;}
    @Override protected int preferredPanelHeight(){return 420;}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(!begin(g,tr("Предпросмотр проверки", "Check preview"),mx,my))return;
        int x=left+14,y=bodyTop-scroll,w=panelWidth-28;
        String[] sections={tr("Игрок: ", "Player: ")+plan.nickname(),
            tr("Команда вызова: ", "Call command: ")+(plan.call().isEmpty()?tr("уже отправлена вами", "already sent by you"):plan.call()),
            tr("После вызова: ", "Follow-up: ")+(plan.message().isEmpty()?tr("ничего не отправлять", "send nothing"):plan.message()),
            tr("Таймер: ", "Timer: ")+(plan.timerSeconds()==0?tr("выключен", "off"):StaffUtilityModules.formatTime(plan.timerSeconds())),
            tr("Команду и сообщение можно скопировать и отправить вручную в игровом чате.", "Copy the command and message to send them manually in game chat.")};
        for(String section:sections){for(String line:wrap(section,w)){line(g,line,x,y,w,TEXT);y+=17;}y+=14;}
        if (!plan.call().isEmpty()) {
            action(g,x,y,w,tr("Скопировать команду вызова", "Copy call command"),mx,my,()->copy(plan.call()));
            y+=32;
        }
        if (!plan.message().isEmpty()) {
            action(g,x,y,w,tr("Скопировать сообщение", "Copy follow-up message"),mx,my,()->copy(plan.message()));
            y+=32;
        }
        int content=y-(bodyTop-scroll)+36;
        action(g,x,y,w,submitted?tr("Таймер запущен", "Timer started"):tr("Подтвердить и начать локальную проверку", "Confirm and start local check"),mx,my,()->{
            if(submitted)return;
            try{StaffUtilityModules.start(plan);submitted=true;onClose();}
            catch(Exception failure){notice=tr("Подключение изменилось, модуль выключен или проверка уже идёт", "Connection changed, module disabled, or a check is already active");}
        });
        scrollbar(g,content);footer(g,notice.isEmpty()?tr("Без автоматического наказания, заморозки и удалённого баннера", "No automatic punishment, freezing, or remote banner"):notice);
    }
}
