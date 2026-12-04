package ru.bloodstaff.client.hud;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodstaff.client.modules.StreamerMode;
/** Small in-memory notices with bounded retention. */
public final class FeatureAlerts {
    private record Notice(String owner,String key,String title,String body,long expiry){}
    private static final ArrayDeque<Notice> items=new ArrayDeque<>();
    public static boolean push(String owner,String key,String title,String body,String icon){
        if(StreamerMode.hideChat())return false;
        if(owner.equals("chatViolations")&&!ru.bloodstaff.client.BloodStaffClient.config().chatViolations.notification)return false;
        long now=System.nanoTime()/1_000_000;
        items.removeIf(n->n.expiry<=now||n.owner.equals(owner)&&n.key.equals(key));
        while(items.size()>=4)items.removeFirst();items.addLast(new Notice(owner,key,title,body,now+8000));return true;
    }
    public static void clearOwner(String owner){items.removeIf(n->n.owner.equals(owner));}
    public static void clear(){items.clear();}
    public static void render(GuiGraphicsExtractor g){
        long now=System.nanoTime()/1_000_000;items.removeIf(n->n.expiry<=now);
        if(StreamerMode.hideChat())return;
        int y=g.guiHeight()-16;
        var font=ru.bloodstaff.client.gui.CustomFont.regular();
        for(var n:items){int w=Math.min(300,g.guiWidth()-16);y-=48;int x=g.guiWidth()-w-8;
            ru.bloodstaff.client.gui.UiDraw.rounded(g,x,y,w,42,5,0xE51A1C24);
            font.draw(g,font.ellipsize(n.title,11,w-16),x+8,y+7,11,0xFFFFB694);
            font.draw(g,font.ellipsize(n.body,10,w-16),x+8,y+24,10,0xFFEDEDF2);
        }
    }
}
