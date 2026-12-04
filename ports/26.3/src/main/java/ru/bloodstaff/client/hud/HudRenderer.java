package ru.bloodstaff.client.hud;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodstaff.client.config.ClientConfig;
public final class HudRenderer {
    public record Bounds(double x,double y,double width,double height){}
    private static final Map<String,Bounds> bounds=new HashMap<>();
    private static final Map<String,Double> scales=new HashMap<>();
    public static Map<String,Bounds> bounds(){return Collections.unmodifiableMap(bounds);}
    public static double renderedScale(String key){return scales.getOrDefault(key,1d);}
    public static void clear(){bounds.clear();scales.clear();}
    public static Bounds begin(GuiGraphicsExtractor g,String key,ClientConfig.HudPosition p,String align,boolean bottom,int w,int h){
        double s=p.scale,x=p.x*g.guiWidth(),y=p.y*g.guiHeight();
        if("CENTER".equals(align))x-=w*s/2;else if("RIGHT".equals(align))x-=w*s;
        if(bottom)y-=h*s;
        x=Math.clamp(x,0,Math.max(0,g.guiWidth()-w*s));y=Math.clamp(y,0,Math.max(0,g.guiHeight()-h*s));
        var b=new Bounds(x,y,w*s,h*s);bounds.put(key,b);scales.put(key,s);
        g.pose().pushMatrix();g.pose().translate((float)x,(float)y);g.pose().scale((float)s,(float)s);return b;
    }
}
