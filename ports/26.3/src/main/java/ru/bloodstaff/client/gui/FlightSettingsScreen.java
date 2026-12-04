package ru.bloodstaff.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.modules.ModuleDetailScreen;
import static ru.bloodstaff.client.hud.HudStyle.tr;

public final class FlightSettingsScreen extends ModuleDetailScreen {
    public FlightSettingsScreen(Screen parent) { super(parent, tr("Скорость полёта", "Flight speed")); }
    @Override protected int preferredPanelHeight() { return 260; }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g,tr("Скорость полёта", "Flight speed"),mx,my);
        var s=BloodStaffClient.config().flightSpeed;
        int y=bodyTop+6;
        button(g,left+14,y,panelWidth-28,s.enabled?tr("Включено", "On"):tr("Выключено", "Off"),mx,my,()->{s.enabled=!s.enabled;BloodStaffClient.saveConfig();});
        row(g,tr("Креатив", "Creative"),s.creative,y+36,mx,my,false);
        row(g,tr("Спектатор", "Spectator"),s.spectator,y+76,mx,my,true);
        button(g,left+14,y+118,panelWidth-28,tr("Обычная скорость: 1×", "Normal speed: 1×"),mx,my,()->{s.creative=s.spectator=1;BloodStaffClient.saveConfig();});
        text(g,tr("От 0.25× до 5×. Колесо спектатора продолжает работать.", "0.25× to 5×. Spectator scroll still works."),left+16,y+156,MUTED);
        footer(g,tr("Сервер может ограничивать скорость полёта", "The server may limit flight speed"));
    }
    private void row(GuiGraphicsExtractor g,String label,double value,int y,int mx,int my,boolean spectator) {
        text(g,label+String.format(java.util.Locale.ROOT," · %.2f×",value),left+16,y+6,TEXT);
        button(g,left+panelWidth-162,y,65,"−",mx,my,()->change(spectator,-.25));
        button(g,left+panelWidth-88,y,65,"+",mx,my,()->change(spectator,.25));
    }
    private void change(boolean spectator,double amount) {
        var s=BloodStaffClient.config().flightSpeed;
        if(spectator)s.spectator+=amount;else s.creative+=amount;
        BloodStaffClient.saveConfig();
    }
}
