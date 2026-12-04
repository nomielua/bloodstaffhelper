package ru.bloodstaff.client.gui;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.modules.ModuleDetailScreen;
import ru.bloodstaff.client.staff.StaffModules;
import static ru.bloodstaff.client.hud.HudStyle.tr;
public final class StaffSettingsScreen extends ModuleDetailScreen {
    private final GuiTextField phrases=new GuiTextField(0,0,100,24,tr("Слова через запятую","Comma-separated words"));
    private boolean fieldVisible;
    public StaffSettingsScreen(Screen parent){super(parent,tr("Настройки BloodStaffHelper","BloodStaffHelper settings"));phrases.setMaxLength(4096);phrases.setTextSize(11);phrases.setValue(BloodStaffClient.config().chatViolations.phrases);}
    @Override protected int preferredPanelWidth(){return 680;}
    @Override protected int preferredPanelHeight(){return 490;}
    private void toggle(GuiGraphicsExtractor g,String name,int y,boolean value,Runnable action,int mx,int my){
        if(y<bodyTop||y+21>bodyBottom)return;text(g,name,left+16,y+6,TEXT);
        button(g,left+panelWidth-126,y,110,value?tr("Включено","On"):tr("Выключено","Off"),mx,my,()->{action.run();BloodStaffClient.saveConfig();});
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        frame(g,tr("Настройки модулей","Module settings"),mx,my);var c=BloodStaffClient.config();int y=bodyTop-scroll;fieldVisible=false;
        String[] names={tr("Таймер наблюдения","Spectator timer"),tr("Только во время наблюдения","Only while spectating"),tr("Продолжать при смене режима","Continue across modes"),tr("Счётчик модерации","Moderation counters"),tr("Счётчик банов","Ban counter"),tr("Счётчик мутов","Mute counter"),tr("Счётчик войсмутов","Voice mute counter"),tr("Счётчик закрытых жалоб","Closed report counter"),tr("Копирование ника по клику","Click to copy nicknames"),tr("Подсветка нарушений в чате","Chat violation highlighting"),tr("Искать слова целиком","Match whole words"),tr("Уведомления о совпадениях","Match notifications"),tr("Звук совпадений","Match sounds"),tr("Звуки BloodStaff","BloodStaff sounds"),tr("Скрыть чатовые уведомления и HUD","Hide chat notices and HUD")};
        boolean[] values={c.spectatorTimer.enabled,c.spectatorTimer.onlyWhileSpectating,c.spectatorTimer.continueAcrossModes,c.staffStats.enabled,c.staffStats.showBans,c.staffStats.showMutes,c.staffStats.showVoiceMutes,c.staffStats.showReports,c.nicknameCopy,c.chatViolations.enabled,c.chatViolations.wholeWords,c.chatViolations.notification,c.chatViolations.sound,c.sounds,c.hideChat};
        Runnable[] changes={()->c.spectatorTimer.enabled=!c.spectatorTimer.enabled,()->c.spectatorTimer.onlyWhileSpectating=!c.spectatorTimer.onlyWhileSpectating,()->c.spectatorTimer.continueAcrossModes=!c.spectatorTimer.continueAcrossModes,()->c.staffStats.enabled=!c.staffStats.enabled,()->c.staffStats.showBans=!c.staffStats.showBans,()->c.staffStats.showMutes=!c.staffStats.showMutes,()->c.staffStats.showVoiceMutes=!c.staffStats.showVoiceMutes,()->c.staffStats.showReports=!c.staffStats.showReports,()->c.nicknameCopy=!c.nicknameCopy,()->c.chatViolations.enabled=!c.chatViolations.enabled,()->c.chatViolations.wholeWords=!c.chatViolations.wholeWords,()->c.chatViolations.notification=!c.chatViolations.notification,()->c.chatViolations.sound=!c.chatViolations.sound,()->c.sounds=!c.sounds,()->c.hideChat=!c.hideChat};
        for(int i=0;i<names.length;i++){toggle(g,names[i],y,values[i],changes[i],mx,my);y+=31;}
        if(y>=bodyTop&&y+16<=bodyBottom)text(g,tr("Слова для подсветки нарушений","Violation keywords"),left+16,y,TEXT);y+=23;
        if(y>=bodyTop&&y+26<=bodyBottom){fieldVisible=true;phrases.setX(left+20);phrases.setY(y);phrases.setWidth(panelWidth-42);phrases.setHeight(24);UiDraw.border(g,left+14,y,panelWidth-28,26,5,0xFF1B1C25,0xFF60616F);phrases.render(g,mx,my,delta);}else phrases.setFocused(false);y+=34;
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,left+14,y,panelWidth-28,tr("Сохранить слова","Save keywords"),mx,my,()->{c.chatViolations.phrases=phrases.getValue();BloodStaffClient.saveConfig();});y+=34;
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,left+14,y,panelWidth-28,tr("Цвет подсветки: переключить","Highlight color: cycle"),mx,my,()->{int[] colors={0xFFFF5555,0xFFFFC275,0xFF66CCFF,0xFFB18AFF};int i=0;while(i<colors.length&&colors[i]!=c.chatViolations.highlightColor)i++;c.chatViolations.highlightColor=colors[(i+1)%colors.length];BloodStaffClient.saveConfig();});y+=34;
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,left+14,y,panelWidth-28,tr("Интервал уведомлений: ","Notice cooldown: ")+c.chatViolations.cooldownSeconds+tr(" с","s"),mx,my,()->{c.chatViolations.cooldownSeconds=c.chatViolations.cooldownSeconds%30+1;BloodStaffClient.saveConfig();});y+=34;
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,left+14,y,panelWidth-28,tr("Порог и остановка таймера наблюдения","Spectator timer threshold and stop"),mx,my,()->minecraft.gui.setScreen(new SpectatorSettingsScreen(this)));y+=34;
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,left+14,y,panelWidth-28,tr("Скорость полёта","Flight speed"),mx,my,()->minecraft.gui.setScreen(new FlightSettingsScreen(this)));y+=34;
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,left+14,y,panelWidth-28,tr("Сбросить мои счётчики","Reset my counters"),mx,my,StaffModules::resetCounters);y+=34;
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,left+14,y,panelWidth-28,tr("Язык: русский","Language: English"),mx,my,()->{c.language="en".equals(c.language)?"ru":"en";BloodStaffClient.saveConfig();});y+=34;
        scrollbar(g,y-bodyTop+scroll);footer(g,tr("Настройки наказаний, проверок и журнала находятся в их окнах","Punishment, check and journal options are inside their screens"));
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e,boolean twice){phrases.setFocused(false);if(fieldVisible&&phrases.mouseClicked(e,twice))return true;return super.panelMouseClicked(e,twice);}
    @Override protected boolean panelMouseDragged(MouseButtonEvent e,double dx,double dy){return fieldVisible&&phrases.mouseDragged(e,dx,dy)||super.panelMouseDragged(e,dx,dy);}
    @Override protected boolean panelMouseReleased(MouseButtonEvent e){return fieldVisible&&phrases.mouseReleased(e)||super.panelMouseReleased(e);}
    @Override public boolean keyPressed(KeyEvent e){return fieldVisible&&phrases.keyPressed(e)||super.keyPressed(e);}
    @Override public boolean charTyped(CharacterEvent e){return fieldVisible&&phrases.charTyped(e)||super.charTyped(e);}
}
