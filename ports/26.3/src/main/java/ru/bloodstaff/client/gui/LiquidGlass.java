package ru.bloodstaff.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodstaff.client.config.ClientConfig;
public final class LiquidGlass {
    public static void surfaceMenu(GuiGraphicsExtractor g,int x,int y,int w,int h,int r,int c,ClientConfig settings){UiDraw.rounded(g,x,y,w,h,r,c);}
    public static void surface(GuiGraphicsExtractor g,int x,int y,int w,int h,int r,int c,ClientConfig settings){UiDraw.rounded(g,x,y,w,h,r,c);}
}
