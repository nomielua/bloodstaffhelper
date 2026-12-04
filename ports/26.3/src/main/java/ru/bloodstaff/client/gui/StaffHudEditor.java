package ru.bloodstaff.client.gui;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.config.ClientConfig;
import ru.bloodstaff.client.hud.*;
public final class StaffHudEditor extends Screen {
    private final Screen parent;private String dragged;private double offsetX,offsetY;
    public StaffHudEditor(Screen parent){super(Component.literal("HUD BloodStaff"));this.parent=parent;}
    private ClientConfig.HudPosition position(String name){var c=BloodStaffClient.config();return switch(name){case "spectatorTimer"->c.spectatorTimer.position;case "staffStats"->c.staffStats.position;default->c.staffWorkspace.statusPosition;};}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){g.fill(0,0,width,height,0x80080911);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        var c=BloodStaffClient.config();HudRenderer.clear();
        StaffWidgets.timer(g,c,true);StaffWidgets.stats(g,c,true);StaffWidgets.status(g,c,true);
        for(var b:HudRenderer.bounds().values())UiDraw.outline(g,(int)b.x(),(int)b.y(),(int)b.width(),(int)b.height(),0,0xFFDAA18B);
        String hint=HudStyle.tr("Перетаскивайте плашки · Колесо — размер · Esc — сохранить","Drag widgets · Wheel — scale · Esc — save");
        CustomFont.regular().draw(g,hint,(width-CustomFont.regular().width(hint,10))/2,height-20,10,0xFFFFFFFF);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)for(var item:HudRenderer.bounds().entrySet()){
            var b=item.getValue();if(e.x()>=b.x()&&e.x()<b.x()+b.width()&&e.y()>=b.y()&&e.y()<b.y()+b.height()){
                dragged=item.getKey();offsetX=e.x()-b.x();offsetY=e.y()-b.y();return true;
            }
        }return super.mouseClicked(e,twice);
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(dragged!=null){var p=position(dragged);p.x=Math.clamp((e.x()-offsetX)/Math.max(1,width),0,1);p.y=Math.clamp((e.y()-offsetY)/Math.max(1,height),0,1);return true;}return super.mouseDragged(e,dx,dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){if(dragged!=null){dragged=null;BloodStaffClient.saveConfig();return true;}return super.mouseReleased(e);}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        for(var item:HudRenderer.bounds().entrySet()){var b=item.getValue();if(x>=b.x()&&x<b.x()+b.width()&&y>=b.y()&&y<b.y()+b.height()){
            var p=position(item.getKey());p.scale=Math.clamp(p.scale+vertical*.05,ClientConfig.MIN_HUD_SCALE,ClientConfig.MAX_HUD_SCALE);BloodStaffClient.saveConfig();return true;
        }}return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public void onClose(){BloodStaffClient.saveConfig();minecraft.gui.setScreen(parent);}
}
