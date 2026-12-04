package ru.bloodstaff.client.staff;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import ru.bloodstaff.client.gui.*;
import ru.bloodstaff.client.modules.ModuleDetailScreen;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Shared bounded controls: no invisible row can receive clicks or keyboard input. */
abstract class StaffUtilityScreen extends ModuleDetailScreen {
    private final List<GuiTextField> visible=new ArrayList<>();
    protected String notice="";
    StaffUtilityScreen(Screen parent,String title){super(parent,title);}
    protected static GuiTextField field(String hint,int length){var f=new GuiTextField(0,0,100,24,hint);f.setMaxLength(length);f.setTextSize(11);return f;}
    protected boolean begin(GuiGraphicsExtractor g,String title,int mx,int my){
        frame(g,title,mx,my);visible.clear();
        if(!true){
            line(g,tr("Стафф-доступ недоступен. Откройте вкладку Стафф заново.","Staff access unavailable. Reopen the Staff tab."),left+14,bodyTop+12,panelWidth-28,MUTED);
            footer(g,tr("Действия недоступны", "Actions unavailable"));return false;
        }
        return true;
    }
    protected void input(GuiGraphicsExtractor g,GuiTextField f,int x,int y,int w,int mx,int my,float delta){
        if(y<bodyTop||y+26>bodyBottom){f.setFocused(false);return;}
        UiDraw.border(g,x,y,w,26,5,ThemeColors.surface(0xFF15151C),f.isFocused()?ThemeColors.accent():ThemeColors.surface(0xFF55555F));
        f.setX(x+6);f.setY(y+1);f.setWidth(Math.max(1,w-12));f.setHeight(24);visible.add(f);f.render(g,mx,my,delta);
    }
    protected void action(GuiGraphicsExtractor g,int x,int y,int w,String text,int mx,int my,Runnable callback){
        if(y>=bodyTop&&y+21<=bodyBottom)button(g,x,y,w,text,mx,my,()->{if(true)callback.run();});
    }
    protected void line(GuiGraphicsExtractor g,String value,int x,int y,int w,int color){
        if(y>=bodyTop&&y+12<=bodyBottom)text(g,CustomFont.regular().ellipsize(value,11,Math.max(1,w)),x,y,color);
    }
    protected void copy(String text){minecraft.keyboardHandler.setClipboard(text);notice=tr("Скопировано", "Copied");}
    protected void unfocus(){visible.forEach(f->f.setFocused(false));}
    @Override protected boolean panelMouseClicked(MouseButtonEvent e,boolean twice){
        if(!true)return super.panelMouseClicked(e,twice);
        unfocus();for(var f:visible)if(f.mouseClicked(e,twice))return true;return super.panelMouseClicked(e,twice);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e,double dx,double dy){for(var f:visible)if(f.mouseDragged(e,dx,dy))return true;return super.panelMouseDragged(e,dx,dy);}
    @Override protected boolean panelMouseReleased(MouseButtonEvent e){for(var f:visible)if(f.mouseReleased(e))return true;return super.panelMouseReleased(e);}
    @Override public boolean keyPressed(KeyEvent e){if(true)for(var f:visible)if(f.keyPressed(e))return true;return super.keyPressed(e);}
    @Override public boolean charTyped(CharacterEvent e){if(true)for(var f:visible)if(f.charTyped(e))return true;return super.charTyped(e);}
}
