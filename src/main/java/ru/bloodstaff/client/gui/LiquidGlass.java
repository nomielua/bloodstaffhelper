package ru.bloodstaff.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import ru.bloodstaff.client.config.ClientConfig;
public final class LiquidGlass {
    public static void surfaceMenu(GuiGraphics g,int x,int y,int w,int h,int r,int c,ClientConfig settings){UiDraw.rounded(g,x,y,w,h,r,c);}
    public static void surface(GuiGraphics g,int x,int y,int w,int h,int r,int c,ClientConfig settings){UiDraw.rounded(g,x,y,w,h,r,c);}
}
