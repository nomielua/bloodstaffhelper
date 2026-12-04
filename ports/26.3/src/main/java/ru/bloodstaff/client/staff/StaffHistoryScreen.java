package ru.bloodstaff.client.staff;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodstaff.client.modules.ModuleDetailScreen;
import static ru.bloodstaff.client.hud.HudStyle.tr;

public final class StaffHistoryScreen extends ModuleDetailScreen {
    private int period=7;
    private String mode="";
    public StaffHistoryScreen(Screen parent){super(parent,"Staff history");}
    @Override protected int preferredPanelWidth(){return 740;}
    @Override protected int preferredPanelHeight(){return 460;}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        frame(g,tr("Личная статистика","Personal statistics"),mx,my);
        String account=StaffModules.scope().split("@",2)[0];
        var all=StaffModules.history().days(account,0,"",System.currentTimeMillis());
        List<String> modes=new ArrayList<>();modes.add("");all.stream().map(d->d.mode).distinct().sorted().forEach(modes::add);
        int y=bodyTop,w=(panelWidth-52)/4;
        button(g,left+14,y,w,tr("Сегодня","Today"),mx,my,()->{period=1;scroll=0;});
        button(g,left+24+w,y,w,tr("7 дней","7 days"),mx,my,()->{period=7;scroll=0;});
        button(g,left+34+w*2,y,w,tr("Всё время","All time"),mx,my,()->{period=0;scroll=0;});
        button(g,left+44+w*3,y,w,mode.isEmpty()?tr("Все режимы","All modes"):mode,mx,my,()->{mode=modes.get((modes.indexOf(mode)+1)%modes.size());scroll=0;});y+=32;
        var rows=StaffModules.history().days(account,period,mode,System.currentTimeMillis());
        long spec=0,bans=0,mutes=0,voice=0,reports=0;
        for(var d:rows){spec+=d.spectator;bans+=d.bans;mutes+=d.mutes;voice+=d.voiceMutes;reports+=d.reports;}
        text(g,(period==0?tr("Итого","Total"):period==1?tr("Сегодня","Today"):tr("За неделю","Last 7 days"))+" · "+tr("Наблюдение: ","Spectating: ")+StaffShiftClock.duration(spec),left+14,y,TEXT);y+=19;
        text(g,tr("Баны / муты / войсмуты / жалобы: ","Bans / mutes / voice mutes / reports: ")+bans+" / "+mutes+" / "+voice+" / "+reports,left+14,y,MUTED);y+=27;
        bodyTop=y;scrollbar(g,rows.size()*47);int rowY=y-scroll;
        g.enableScissor(left+10,bodyTop,left+panelWidth-10,bodyBottom);
        try{for(var d:rows){if(rowY+44>=bodyTop&&rowY<bodyBottom){
            text(g,ru.bloodstaff.client.gui.CustomFont.medium().ellipsize(d.date+" · "+d.mode,11,panelWidth-32),left+14,rowY,TEXT);
            text(g,StaffShiftClock.duration(d.spectator)+" · "+d.bans+" / "+d.mutes+" / "+d.voiceMutes+" / "+d.reports,left+14,rowY+18,MUTED);
        }rowY+=47;if(rowY>=bodyBottom)break;}}finally{g.disableScissor();}
        if(rows.isEmpty())text(g,tr("За этот период записей нет","No records for this period"),left+14,y+12,MUTED);
        footer(g,tr("Только ваши подтверждённые действия. История доступна и из хаба.","Only your confirmed actions. History is available from the hub too."));
    }
}
