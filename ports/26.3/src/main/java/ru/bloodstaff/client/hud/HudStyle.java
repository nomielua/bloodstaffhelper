package ru.bloodstaff.client.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.config.ClientConfig;
import ru.bloodstaff.client.gui.CustomFont;
public final class HudStyle {
    public static final int TEXT=0xFFEAE9EC,MUTED=0xFFACADBA,FAINT=0xFF777988;
    public static String tr(String russian,String english){return tr(BloodStaffClient.config(),russian,english);}
    public static String tr(ClientConfig c,String ru,String en){return "en".equals(c.language)?en:ru;}
    public static int strongWidth(String s){return Math.round(CustomFont.medium().width(s,11));}
    public static int labelWidth(String s){return Math.round(CustomFont.regular().width(s,10));}
    public static void strong(GuiGraphicsExtractor g,String s,int x,int y,int c,boolean shadow){CustomFont.medium().draw(g,s,x,y,11,c);}
    public static void label(GuiGraphicsExtractor g,String s,int x,int y,int c,boolean shadow){CustomFont.regular().draw(g,s,x,y,10,c);}
    public static void text(GuiGraphicsExtractor g,String s,int x,int y,int c,boolean shadow){strong(g,s,x,y,c,shadow);}
    public static void panel(GuiGraphicsExtractor g,int w,int h,ClientConfig c){ru.bloodstaff.client.gui.UiDraw.rounded(g,0,0,w,h,5,0xD9181A22);}
}
