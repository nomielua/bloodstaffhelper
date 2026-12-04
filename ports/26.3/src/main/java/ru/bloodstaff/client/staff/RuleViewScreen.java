package ru.bloodstaff.client.staff;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Long explanations remain readable without copying them into an external editor. */
final class RuleViewScreen extends StaffUtilityScreen {
    private final StaffRulebook.Rule rule;
    private int lastWidth;
    private List<String> lines=List.of();
    RuleViewScreen(Screen parent,StaffRulebook.Rule rule){super(parent,rule.title());this.rule=rule;}
    @Override protected int preferredPanelWidth(){return 710;}
    @Override protected int preferredPanelHeight(){return 450;}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(!begin(g,rule.title(),mx,my))return;
        int x=left+14,y=bodyTop,w=panelWidth-28;
        String value=rule.title()+"\n\n"+rule.explanation()+(rule.examples().isBlank()?"":"\n\n"+tr("Примеры\n", "Examples\n")+rule.examples());
        action(g,x,y,w,tr("Копировать пункт целиком", "Copy complete rule"),mx,my,()->copy(value));
        bodyTop+=32;
        if(lastWidth!=w){lines=wrap(value,w);lastWidth=w;}
        int content=lines.size()*17;maximumScroll=Math.max(0,content-(bodyBottom-bodyTop));scroll=Math.clamp(scroll,0,maximumScroll);
        int first=Math.max(0,scroll/17),last=Math.min(lines.size(),first+(bodyBottom-bodyTop)/17+2);
        for(int i=first;i<last;i++)line(g,lines.get(i),x,bodyTop+i*17-scroll,w,TEXT);
        scrollbar(g,content);
        footer(g,notice.isEmpty()?tr("Пользовательская шпаргалка", "User-provided rulebook"):notice);
    }
}
