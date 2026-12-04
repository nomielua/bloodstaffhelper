package ru.bloodstaff.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.modules.ModuleDetailScreen;
import ru.bloodstaff.client.staff.StaffModules;
import static ru.bloodstaff.client.hud.HudStyle.tr;

public final class SpectatorSettingsScreen extends ModuleDetailScreen {
    public SpectatorSettingsScreen(Screen parent) { super(parent,tr("Таймер наблюдения", "Spectator timer")); }
    @Override protected int preferredPanelHeight() { return 340; }
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta) {
        frame(g,tr("Таймер наблюдения", "Spectator timer"),mx,my);
        var s=BloodStaffClient.config().spectatorTimer; int y=bodyTop+6;
        button(g,left+14,y,panelWidth-28,s.enabled?tr("Таймер включён", "Timer on"):tr("Таймер выключен", "Timer off"),mx,my,()->{s.enabled=!s.enabled;BloodStaffClient.saveConfig();});
        y+=35;text(g,tr("Порог вне спектатора: ", "Time outside spectator: ")+String.format(java.util.Locale.ROOT,"%d:%02d",s.exitGraceSeconds/60,s.exitGraceSeconds%60),left+16,y+6,TEXT);
        button(g,left+panelWidth-162,y,65,"−30"+tr(" с","s"),mx,my,()->change(-30));
        button(g,left+panelWidth-88,y,65,"+30"+tr(" с","s"),mx,my,()->change(30));
        y+=32;int[] times={60,180,300,600};
        for(int i=0;i<times.length;i++){int value=times[i];button(g,left+14+i*(panelWidth-28)/4,y,(panelWidth-40)/4,(value/60)+tr(" мин", " min"),mx,my,()->{s.exitGraceSeconds=value;BloodStaffClient.saveConfig();});}
        y+=38;button(g,left+14,y,panelWidth-28,tr("Принудительно завершить таймер", "Stop timer now"),mx,my,StaffModules::stopTimer);
        y+=32;button(g,left+14,y,panelWidth-28,tr("Сбросить накопленное время", "Reset elapsed time"),mx,my,()->StaffModules.clock().reset());
        y+=32;button(g,left+14,y,panelWidth-28,tr("Только при наблюдении: ", "Only while watching: ")+(s.onlyWhileSpectating?tr("да", "yes"):tr("нет", "no")),mx,my,()->{s.onlyWhileSpectating=!s.onlyWhileSpectating;BloodStaffClient.saveConfig();});
        y+=32;button(g,left+14,y,panelWidth-28,tr("Сохранять при переходе: ", "Keep across modes: ")+(s.continueAcrossModes?tr("да", "yes"):tr("нет", "no")),mx,my,()->{s.continueAcrossModes=!s.continueAcrossModes;BloodStaffClient.saveConfig();});
        footer(g,tr("Порог применяется при следующем выходе из спектатора. /bloodstaff timer stop", "Applies on the next spectator exit. /bloodstaff timer stop"));
    }
    private void change(int seconds) { BloodStaffClient.config().spectatorTimer.exitGraceSeconds+=seconds; BloodStaffClient.saveConfig(); }
}
