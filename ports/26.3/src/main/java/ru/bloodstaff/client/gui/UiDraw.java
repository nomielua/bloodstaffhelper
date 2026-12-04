package ru.bloodstaff.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
public final class UiDraw {
    public static int alpha(int c,int a){return (Math.clamp(a,0,255)<<24)|(c&0xFFFFFF);}
    public static void rounded(GuiGraphicsExtractor g,int x,int y,int w,int h,int r,int c){
        RoundedShape.draw(g,x,y,w,h,r,c,false);
    }
    public static void outline(GuiGraphicsExtractor g,int x,int y,int w,int h,int r,int c){
        RoundedShape.draw(g,x,y,w,h,r,c,true);
    }
    public static void border(GuiGraphicsExtractor g,int x,int y,int w,int h,int r,int fill,int border){rounded(g,x,y,w,h,r,border);rounded(g,x+1,y+1,w-2,h-2,Math.max(0,r-1),fill);}
}
