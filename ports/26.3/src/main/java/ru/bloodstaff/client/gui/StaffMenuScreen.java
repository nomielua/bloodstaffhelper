package ru.bloodstaff.client.gui;

import java.util.*;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.config.ClientConfig;
import ru.bloodstaff.client.cosmetic.NicknameColors;
import ru.bloodstaff.client.staff.*;
import static ru.bloodstaff.client.gui.UiDraw.*;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** BloodHelper's sidebar/card composition, with only independent staff tools. */
public final class StaffMenuScreen extends Screen {
    private static final int W=800,H=500,TEXT=0xFFE0E1E4,MUTED=0xFF989BA2,LINE=0xFF292B30;
    private final Screen parent;
    private final GuiTextField search=new GuiTextField(606,19,130,22,"");
    private final List<Hit> hits=new ArrayList<>();
    private final ScrollBarDrag bar=new ScrollBarDrag();
    private final long opened=System.nanoTime();
    private double scale=1,ox,oy,mx,my;
    private int page,category,scroll,maxScroll;
    private record Hit(int x,int y,int w,int h,Runnable action){boolean contains(double x,double y){return x>=this.x&&x<this.x+w&&y>=this.y&&y<this.y+h;}}
    private record Card(String name,String description,String icon,int group,BooleanSupplier enabled,Runnable toggle,Supplier<Screen> screen){}
    public StaffMenuScreen(Screen parent){super(Component.literal("BloodStaffHelper"));this.parent=parent;search.setMaxLength(64);search.setTextSize(12);search.setResponder(s->scroll=0);}
    private ClientConfig cfg(){return BloodStaffClient.config();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){BloodStaffClient.saveConfig();minecraft.gui.setScreen(parent);}
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float delta){if(minecraft.level==null)extractPanorama(g,delta);}
    private void hit(int x,int y,int w,int h,Runnable action){hits.add(new Hit(x,y,w,h,action));}
    private boolean over(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    private static void label(GuiGraphicsExtractor g,String s,float x,float y,float size,int color){CustomFont.regular().draw(g,s,x,y,size,color);}
    private static void strong(GuiGraphicsExtractor g,String s,float x,float y,float size,int color){CustomFont.medium().draw(g,s,x,y,size,color);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float delta){
        scale=Math.max(.1,Math.min(1,Math.min((width-24d)/W,(height-24d)/H)));
        double enter=Math.clamp((System.nanoTime()-opened)/180_000_000d,0,1);
        ox=(width-W*scale)/2;oy=(height-H*scale)/2+8*Math.pow(1-enter,3)*scale;
        mx=(x-ox)/scale;my=(y-oy)/scale;hits.clear();bar.hide();
        g.fill(0,0,width,height,0x98000000);
        g.pose().pushMatrix();
        try{
            g.pose().translate((float)ox,(float)oy);g.pose().scale((float)scale,(float)scale);
            rounded(g,0,4,W,H,12,0x40000000);border(g,0,0,W,H,12,0xFF151619,0xFF34363C);
            g.enableScissor(1,1,176,H-1);rounded(g,1,1,W-2,H-2,11,0xFF111215);g.disableScissor();
            g.fill(176,1,177,H-1,LINE);g.fill(190,60,774,61,LINE);
            sidebar(g);header(g,delta);
            if(page==0)modules(g);else if(page==1)appearance(g);else about(g);
            label(g,tr("26.3  ·  F8 — меню","26.3  ·  F8 — menu"),192,482,10,MUTED);
            label(g,"v1.0.3",726,482,10,MUTED);
        }finally{g.pose().popMatrix();}
    }
    private void sidebar(GuiGraphicsExtractor g){
        rounded(g,18,20,33,33,9,alpha(cfg().accent,28));UiIcons.draw(g,"shield",24,26,21,cfg().accent);
        strong(g,"BLOOD",60,18,18,TEXT);strong(g,"STAFFHELPER",60,38,12,cfg().accent);
        label(g,tr("Мод семейства BloodHelper","A BloodHelper companion"),18,70,10,MUTED);
        String[] names={tr("Модули","Modules"),tr("Оформление","Appearance"),tr("О моде","About")};
        String[] icons={"modules","palette","info"};
        for(int i=0;i<3;i++){
            int y=103+i*39;final int target=i;
            if(page==i){rounded(g,12,y,152,34,5,0xFF25282F);rounded(g,12,y+8,2,18,1,cfg().accent);}
            else if(over(12,y,152,34))rounded(g,12,y,152,34,5,0xFF1B1D22);
            UiIcons.draw(g,icons[i],25,y+8,18,page==i?cfg().accent:MUTED);strong(g,names[i],53,y+9,14,page==i?TEXT:MUTED);
            hit(12,y,152,34,()->{page=target;scroll=0;search.setFocused(false);});
        }
        smallButton(g,18,346,140,tr("Настройки модулей","Module settings"),"edit",()->minecraft.gui.setScreen(new StaffSettingsScreen(this)));
        smallButton(g,18,386,140,tr("Редактор HUD","HUD editor"),"hud",()->minecraft.gui.setScreen(new StaffHudEditor(this)));
        g.fill(18,435,158,436,LINE);
        rounded(g,18,452,28,28,8,alpha(cfg().accent,24));UiIcons.draw(g,"shield",23,457,18,cfg().accent);
        var profile=minecraft.player==null?minecraft.getGameProfile():minecraft.player.getGameProfile();
        String name=profile.name();String shown=CustomFont.medium().ellipsize(name,13,108);
        var palette=NicknameColors.palette(profile.id(),name);
        if(palette.isPresent()){
            float[] advances=CustomFont.medium().caretAdvances(shown,13);
            for(int i=0;i<shown.length();i++)strong(g,shown.substring(i,i+1),54+advances[i],452,13,0xFF000000|palette.get().at(i,name.length(),System.currentTimeMillis()));
        }else strong(g,shown,54,452,13,TEXT);
        label(g,tr("Инструменты стаффа","Staff tools"),54,470,10,MUTED);
    }
    private void header(GuiGraphicsExtractor g,float delta){
        strong(g,page==0?tr("Модули","Modules"):page==1?tr("Оформление","Appearance"):tr("О моде","About"),192,21,16,TEXT);
        if(page==0){
            border(g,594,13,166,32,5,0xFF101114,search.isFocused()?cfg().accent:LINE);
            search.setHint(tr("Поиск модулей","Search modules"));search.render(g,(int)mx,(int)my,delta);UiIcons.draw(g,"search",740,22,14,MUTED);
        }
        UiIcons.draw(g,"close",777,24,12,over(767,12,28,34)?TEXT:MUTED);hit(767,12,28,34,this::onClose);
    }
    private List<Card> cards(){
        var c=cfg();
        return List.of(
            new Card(tr("Журнал модерации","Moderation journal"),tr("Действия, доказательства и поиск","Actions, evidence and search"),"profiles",1,()->c.staffWorkspace.journal,()->c.staffWorkspace.journal=!c.staffWorkspace.journal,()->new StaffWorkspaceScreen(this)),
            new Card(tr("Смена стаффа","Staff shifts"),tr("Рабочее время, перерывы и отчёты","Work time, breaks and reports"),"clock",1,()->c.staffWorkspace.shifts,()->c.staffWorkspace.shifts=!c.staffWorkspace.shifts,()->new StaffWorkspaceScreen(this)),
            new Card(tr("Наказания","Punishments"),tr("Шаблоны и предпросмотр команд","Templates and command preview"),"shield",1,()->c.sanctions.enabled,()->c.sanctions.enabled=!c.sanctions.enabled,()->new SanctionScreen(this)),
            new Card(tr("Проверки игроков","Player checks"),tr("Вызов, таймер и результат","Call, timer and outcome"),"search",1,()->c.staffChecks.enabled,()->c.staffChecks.enabled=!c.staffChecks.enabled,()->new StaffCheckScreen(this)),
            new Card(tr("Чат стаффа","Staff chat"),tr("Сообщения и закрытые жалобы","Messages and closed reports"),"chat",2,()->c.staffChat.enabled,()->c.staffChat.enabled=!c.staffChat.enabled,()->new StaffChatScreen(this)),
            new Card(tr("Правила сервера","Server rulebook"),tr("Свой справочник с быстрым поиском","Your searchable rule reference"),"info",1,null,null,()->new StaffRulebookScreen(this)),
            new Card(tr("Таймер наблюдения","Spectator timer"),tr("Время в режиме наблюдателя","Time spent spectating"),"clock",3,()->c.spectatorTimer.enabled,()->c.spectatorTimer.enabled=!c.spectatorTimer.enabled,()->new SpectatorSettingsScreen(this)),
            new Card(tr("Скорость полёта","Flight speed"),tr("Раздельно для креатива и спектатора","Separate creative and spectator speeds"),"settings",1,()->c.flightSpeed.enabled,()->c.flightSpeed.enabled=!c.flightSpeed.enabled,()->new FlightSettingsScreen(this)),
            new Card(tr("Статистика","Statistics"),tr("Счётчики действий модерации","Moderation action counters"),"stats",3,()->c.staffStats.enabled,()->c.staffStats.enabled=!c.staffStats.enabled,()->new StaffSettingsScreen(this)),
            new Card(tr("Подсветка чата","Chat highlights"),tr("Выделение заданных слов","Highlight your chosen keywords"),"bell",2,()->c.chatViolations.enabled,()->c.chatViolations.enabled=!c.chatViolations.enabled,()->new StaffSettingsScreen(this)),
            new Card(tr("Копирование ника","Copy nickname"),tr("Клик по нику в чате","Click a nickname in chat"),"edit",2,()->c.nicknameCopy,()->c.nicknameCopy=!c.nicknameCopy,()->new StaffSettingsScreen(this)),
            new Card(tr("Возвращение игроков","Player returns"),tr("Уведомления о повторном входе","Notifications when players return"),"reset",1,()->c.staffWorkspace.returns,()->c.staffWorkspace.returns=!c.staffWorkspace.returns,()->new StaffWorkspaceScreen(this)),
            new Card(tr("Цветные ники","Nickname colors"),tr("Цвета и градиенты из BloodHelper","BloodHelper colors and gradients"),"palette",3,()->c.nicknameColors,()->c.nicknameColors=!c.nicknameColors,()->{page=1;scroll=0;return this;})
        );
    }
    private void modules(GuiGraphicsExtractor g){
        String[] groups={tr("Все","All"),tr("Модерация","Moderation"),tr("Чат","Chat"),"HUD"};
        int x=192;
        for(int i=0;i<groups.length;i++){
            int w=(int)CustomFont.medium().width(groups[i],12)+26;final int selected=i;
            rounded(g,x,74,w,27,5,category==i?alpha(cfg().accent,30):over(x,74,w,27)?0xFF24262B:0xFF1A1C20);
            label(g,groups[i],x+13,81,12,category==i?cfg().accent:MUTED);hit(x,74,w,27,()->{category=selected;scroll=0;});x+=w+8;
        }
        String q=search.getValue().strip().toLowerCase(Locale.ROOT);
        var list=cards().stream().filter(c->(category==0||c.group==category)&&(c.name+" "+c.description).toLowerCase(Locale.ROOT).contains(q)).toList();
        maxScroll=Math.max(0,((list.size()+1)/2)*112-354);scroll=Math.clamp(scroll,0,maxScroll);
        g.enableScissor(190,113,767,467);
        try{
            for(int i=0;i<list.size();i++){
                int cx=192+(i%2)*288,cy=114+(i/2)*112-scroll;
                if(cy+100<113||cy>467)continue;
                card(g,list.get(i),cx,cy);
            }
            if(list.isEmpty()){UiIcons.draw(g,"search",453,220,32,MUTED);strong(g,tr("Ничего не найдено","No matches"),410,267,16,TEXT);label(g,tr("Попробуй другое название модуля","Try another module name"),375,294,12,MUTED);}
        }finally{g.disableScissor();}
        bar.configure(772,114,4,352,28,scroll,maxScroll);
        if(maxScroll>0){int bh=Math.max(28,352*352/(maxScroll+352)),by=114+(352-bh)*scroll/maxScroll;rounded(g,772,by,3,bh,1,0xFF565B66);}
    }
    private void contentHit(int x,int y,int w,int h,Runnable action){int t=Math.max(113,y),b=Math.min(467,y+h);if(b>t)hit(x,t,w,b-t,action);}
    private void card(GuiGraphicsExtractor g,Card c,int x,int y){
        boolean on=c.enabled==null||c.enabled.getAsBoolean();
        border(g,x,y,276,100,7,over(x,y,276,100)?0xFF202227:0xFF1B1D21,LINE);
        UiIcons.draw(g,c.icon,x+13,y+13,18,on?cfg().accent:MUTED);
        strong(g,CustomFont.medium().ellipsize(c.name,14,191),x+41,y+14,14,TEXT);
        label(g,CustomFont.regular().ellipsize(c.description,11,248),x+14,y+41,11,MUTED);
        g.fill(x+13,y+64,x+263,y+65,LINE);
        label(g,tr("Настроить","Configure"),x+14,y+77,11,MUTED);UiIcons.draw(g,"chevron",x+248,y+76,12,MUTED);
        if(c.enabled!=null){
            int sx=x+237,sy=y+16;
            rounded(g,sx,sy,25,13,6,on?cfg().accent:0xFF3B3F48);rounded(g,sx+(on?14:3),sy+3,7,7,3,on?0xFFFFFFFF:0xFFABB0B9);
            contentHit(sx-4,sy-6,33,25,()->{c.toggle.run();BloodStaffClient.saveConfig();});
        }
        contentHit(x+1,y+1,231,32,()->minecraft.gui.setScreen(c.screen.get()));
        contentHit(x+1,y+33,274,66,()->minecraft.gui.setScreen(c.screen.get()));
    }
    private void smallButton(GuiGraphicsExtractor g,int x,int y,int w,String title,String icon,Runnable action){
        border(g,x,y,w,30,5,over(x,y,w,30)?0xFF292C33:0xFF1C1E23,LINE);UiIcons.draw(g,icon,x+10,y+8,14,MUTED);
        label(g,CustomFont.regular().ellipsize(title,11,w-35),x+31,y+9,11,TEXT);hit(x,y,w,30,action);
    }
    private void appearance(GuiGraphicsExtractor g){
        strong(g,tr("Акцент интерфейса","Interface accent"),205,91,16,TEXT);
        label(g,tr("Один цвет для меню, переключателей и HUD","One color for the menu, switches and HUD"),205,118,12,MUTED);
        int[] colors={0xFFE07762,0xFF9C8BF4,0xFF70A9F5,0xFF67C6AE,0xFFE1B667,0xFFE27EAC};
        for(int i=0;i<colors.length;i++){int x=205+i*55,color=colors[i];rounded(g,x,151,40,32,7,color);if(cfg().accent==color)UiIcons.draw(g,"check",x+11,158,18,0xFF161719);hit(x,151,40,32,()->{cfg().accent=color;BloodStaffClient.saveConfig();});}
        border(g,205,213,546,93,7,0xFF1B1D21,LINE);
        UiIcons.draw(g,"palette",220,231,20,cfg().accent);strong(g,tr("Цветные ники BloodHelper","BloodHelper nickname colors"),253,233,15,TEXT);
        label(g,tr("Цвет ника в меню берётся из локального кэша BloodHelper.","The menu uses the nickname color from the local BloodHelper cache."),220,264,12,MUTED);
        smallButton(g,620,226,116,cfg().nicknameColors?tr("Включено","Enabled"):tr("Выключено","Disabled"),"check",()->{cfg().nicknameColors=!cfg().nicknameColors;BloodStaffClient.saveConfig();});
        label(g,tr("Редкое обновление, общий кэш. Остальные функции работают локально.","Infrequent refresh, shared cache. Other features work locally."),205,325,12,MUTED);
        smallButton(g,205,373,180,tr("Язык: русский","Language: English"),"chat",()->{cfg().language="en".equals(cfg().language)?"ru":"en";BloodStaffClient.saveConfig();});
    }
    private void about(GuiGraphicsExtractor g){
        rounded(g,214,97,54,54,13,alpha(cfg().accent,24));UiIcons.draw(g,"shield",226,109,30,cfg().accent);
        strong(g,"BloodStaffHelper",285,99,24,TEXT);label(g,tr("Дочерний мод BloodHelper","A companion mod to BloodHelper"),286,132,13,MUTED);
        String[] lines={tr("Всё для работы стаффа — в отдельном моде.","Staff tools in a standalone mod."),tr("Журнал, смены, проверки и конструктор наказаний.","Journal, shifts, checks and punishment builder."),tr("Модули, команды и правила настраиваешь ты.","Choose your modules, commands and rules."),tr("Открыть меню: F8 или /bloodstaffhelper.","Open the menu: F8 or /bloodstaffhelper."),tr("Minecraft 26.3 · Fabric · версия 1.0.3","Minecraft 26.3 · Fabric · version 1.0.3")};
        for(int i=0;i<lines.length;i++)label(g,lines[i],214,196+i*33,14,i==0?TEXT:MUTED);
    }
    private MouseButtonEvent local(MouseButtonEvent e){return new MouseButtonEvent((e.x()-ox)/scale,(e.y()-oy)/scale,e.buttonInfo());}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        var p=local(e);if(e.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return super.mouseClicked(e,twice);
        if(page==0&&bar.press(p.x(),p.y())){scroll=(int)Math.round(bar.value());return true;}
        search.setFocused(false);if(page==0&&search.mouseClicked(p,twice))return true;
        for(var h:List.copyOf(hits))if(h.contains(p.x(),p.y())){h.action.run();return true;}return super.mouseClicked(e,twice);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        double lx=(x-ox)/scale,ly=(y-oy)/scale;
        if(page==0&&lx>=190&&lx<=780&&ly>=113&&ly<=467){scroll=Math.clamp(scroll-(int)Math.round(vertical*36),0,maxScroll);return true;}
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){var p=local(e);if(bar.drag(p.y())){scroll=(int)Math.round(bar.value());return true;}return page==0&&search.mouseDragged(p,dx/scale,dy/scale)||super.mouseDragged(e,dx,dy);}
    @Override public boolean mouseReleased(MouseButtonEvent e){return bar.release()||search.mouseReleased(local(e))||super.mouseReleased(e);}
    @Override public boolean keyPressed(KeyEvent e){
        if(e.key()==InputConstants.KEY_ESCAPE&&search.isFocused()){search.setFocused(false);return true;}
        return page==0&&search.keyPressed(e)||super.keyPressed(e);
    }
    @Override public boolean charTyped(CharacterEvent e){return page==0&&search.charTyped(e)||super.charTyped(e);}
}
