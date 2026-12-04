package ru.bloodstaff.client.staff;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import ru.bloodstaff.client.BloodStaffClient;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Import previews remain detached until an explicit replace/append action. */
public final class StaffRulebookScreen extends StaffUtilityScreen {
    private final ru.bloodstaff.client.gui.GuiTextField search=field(tr("Поиск по пунктам, пояснениям и примерам", "Search rules, explanations and examples"),160);
    private final ru.bloodstaff.client.gui.GuiTextField path=field(tr("Путь к .txt / .json или перетащите файл", "Path to .txt / .json, or drop a file"),2048);
    private ArrayList<StaffRulebook.Rule> preview;
    private List<StaffRulebook.Rule> undo;
    private boolean imported;
    private boolean choosing;
    private int selected=-1;
    private List<StaffRulebook.Rule> filteredValues=List.of();
    private List<Integer> filteredIndices=List.of();
    private String filteredQuery="";
    public StaffRulebookScreen(Screen parent){super(parent,tr("Шпаргалка правил", "Rulebook"));search.setResponder(s->scroll=0);}
    @Override protected int preferredPanelWidth(){return 760;}
    @Override protected int preferredPanelHeight(){return 490;}
    private List<StaffRulebook.Rule> current(){return preview==null?StaffUtilityModules.rules().all():preview;}
    private void edit(int index){
        var list=current();StaffRulebook.Rule rule=index<0?new StaffRulebook.Rule("","",""):list.get(index);
        minecraft.gui.setScreen(new RuleEditScreen(this,rule,updated->{
            if(preview==null)preview=new ArrayList<>(StaffUtilityModules.rules().all());
            if(index<0)preview.add(updated);else preview.set(index,updated);
            selected=index<0?preview.size()-1:index;
            notice=tr("Изменения подготовлены. Нажмите Сохранить.", "Changes staged. Press Save.");
        }));
    }
    private void preview(List<StaffRulebook.Rule> rules){preview=new ArrayList<>(rules);imported=true;selected=rules.isEmpty()?-1:0;scroll=0;notice=tr("Предпросмотр импорта: проверьте и отредактируйте пункты", "Import preview: review and edit the entries");}
    private void readFile(Path file){try{preview(StaffRulebook.importFile(file));}catch(Exception invalid){notice=tr("Нужен UTF-8 текст или JSON BloodStaff до 1 МБ, не более 500 пунктов", "Use UTF-8 text or BloodStaff JSON, up to 1 MB / 500 entries");}}
    private void chooseFile(){
        if(!path.getValue().isBlank()){
            try{readFile(Path.of(path.getValue()));}catch(Exception invalid){notice=tr("Проверьте путь", "Check path");}return;
        }
        if(choosing)return;choosing=true;
        Thread picker=new Thread(()->{
            try {
                javax.swing.SwingUtilities.invokeAndWait(()->{
                    var chooser=new javax.swing.JFileChooser();chooser.setDialogTitle("BloodStaff · Rulebook");
                    chooser.setMultiSelectionEnabled(false);chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("UTF-8 TXT / BloodStaff JSON","txt","json"));
                    if(chooser.showOpenDialog(null)==javax.swing.JFileChooser.APPROVE_OPTION){
                        Path selected=chooser.getSelectedFile().toPath();
                        net.minecraft.client.Minecraft.getInstance().execute(()->{
                            if(StaffUtilityModules.available()&&minecraft.gui.screen()==this)readFile(selected);
                        });
                    }
                });
            }catch(Exception|LinkageError unavailable){
                net.minecraft.client.Minecraft.getInstance().execute(()->{if(StaffUtilityModules.available()&&minecraft.gui.screen()==this)notice=tr("Выбор файла недоступен: вставьте путь или перетащите файл", "File chooser unavailable: paste a path or drop the file");});
            }finally{net.minecraft.client.Minecraft.getInstance().execute(()->choosing=false);}
        },"BloodStaff rulebook picker");picker.setDaemon(true);picker.start();
    }
    private void apply(boolean append){
        if(preview==null)return;
        var prior=StaffUtilityModules.rules().all();var next=new ArrayList<StaffRulebook.Rule>();if(append)next.addAll(prior);next.addAll(preview);
        try {StaffUtilityModules.rules().replace(next);undo=prior;preview=null;imported=false;selected=-1;notice=tr("Справочник сохранён", "Rulebook saved");}
        catch(Exception failure){notice=tr("Не удалось сохранить: проверьте размер и доступ к папке", "Could not save: check size and folder access");}
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(!begin(g,tr("Шпаргалка правил", "Rulebook"),mx,my))return;
        int x=left+14,y=bodyTop,w=panelWidth-28,bw=(w-18)/4;
        action(g,x,y,bw,BloodStaffClient.config().staffRulebook.enabled?tr("Модуль: включён","Module: on"):tr("Модуль: выключен","Module: off"),mx,my,()->{BloodStaffClient.config().staffRulebook.enabled=!BloodStaffClient.config().staffRulebook.enabled;BloodStaffClient.saveConfig();});
        action(g,x+bw+6,y,bw,tr("Добавить пункт", "Add rule"),mx,my,()->edit(-1));
        action(g,x+2*(bw+6),y,bw,tr("Из буфера обмена", "Import clipboard"),mx,my,()->{try{preview(StaffRulebook.parse(minecraft.keyboardHandler.getClipboard()));}catch(Exception invalid){notice=tr("Не удалось разобрать текст/JSON", "Could not parse text/JSON");}});
        action(g,x+3*(bw+6),y,bw,tr("Экспорт / обмен", "Export / share"),mx,my,()->{try{var file=StaffUtilityModules.rules().export();com.mojang.blaze3d.Blaze3D.openPath(file.getParent());notice=tr("Отправьте этот файл другому пользователю: ","Share this file with another user: ")+file.getFileName();}catch(Exception failed){notice=tr("Не удалось экспортировать", "Could not export");}});
        y+=30;input(g,path,x,y,w-116,mx,my,delta);action(g,x+w-108,y+2,108,tr("Выбрать файл", "Choose file"),mx,my,this::chooseFile);
        y+=34;input(g,search,x,y,w,mx,my,delta);y+=34;
        if(preview!=null){
            int third=(w-12)/3;
            action(g,x,y,third,imported?tr("Заменить справочник", "Replace rulebook"):tr("Сохранить изменения", "Save changes"),mx,my,()->apply(false));
            if(imported)action(g,x+third+6,y,third,tr("Добавить к текущим", "Append to current"),mx,my,()->apply(true));
            action(g,x+2*(third+6),y,third,tr("Отменить предпросмотр", "Discard preview"),mx,my,()->{preview=null;imported=false;selected=-1;notice="";});y+=30;
        }else if(undo!=null){
            action(g,x,y,Math.min(240,w),tr("Восстановить предыдущий справочник", "Restore previous rulebook"),mx,my,()->{try{StaffUtilityModules.rules().replace(undo);undo=null;notice=tr("Восстановлено", "Restored");}catch(Exception failure){notice=tr("Не удалось восстановить", "Restore failed");}});y+=30;
        }
        var values=current();String query=search.getValue().strip().toLowerCase(Locale.ROOT);
        if(!filteredValues.equals(values)||!filteredQuery.equals(query)){
            filteredValues=List.copyOf(values);filteredQuery=query;var matched=new ArrayList<Integer>();
            for(int i=0;i<values.size();i++){var r=values.get(i);if(query.isEmpty()||(r.title()+" "+r.explanation()+" "+r.examples()).toLowerCase(Locale.ROOT).contains(query))matched.add(i);}
            filteredIndices=List.copyOf(matched);
        }
        var indices=filteredIndices;
        int listTop=y,col=(w-16)/2;int oldTop=bodyTop;bodyTop=listTop;
        maximumScroll=Math.max(0,indices.size()*40-(bodyBottom-listTop));scroll=Math.clamp(scroll,0,maximumScroll);
        if(indices.isEmpty())line(g,values.isEmpty()?tr("Правил пока нет. Добавьте свои или импортируйте.","No rules yet. Add yours or import a file."):tr("Совпадений нет","No matches"),x,y+8,w,MUTED);
        for(int row=0;row<indices.size();row++){
            int index=indices.get(row),ry=listTop+row*40-scroll;var r=values.get(index);
            action(g,x,ry,col,(selected==index?"● ":"")+r.title(),mx,my,()->selected=index);
            line(g,r.explanation().replace('\n',' '),x+4,ry+25,col-8,MUTED);
        }
        if(!indices.isEmpty()){
            if(!indices.contains(selected))selected=indices.getFirst();int index=selected;var r=values.get(index);
            int rx=x+col+16,rw=w-col-16,ry=listTop,half=(rw-6)/2;
            action(g,rx,ry,half,tr("Редактировать", "Edit"),mx,my,()->edit(index));
            action(g,rx+half+6,ry,half,tr("Удалить пункт", "Delete rule"),mx,my,()->{if(preview==null)preview=new ArrayList<>(values);preview.remove(index);selected=-1;notice=tr("Удаление подготовлено. Нажмите Сохранить.","Deletion staged. Press Save.");});ry+=29;
            action(g,rx,ry,rw,tr("Копировать пункт целиком", "Copy complete rule"),mx,my,()->copy(r.title()+"\n"+r.explanation()+(r.examples().isBlank()?"":"\n"+r.examples())));ry+=30;
            action(g,rx,ry,rw,tr("Читать пункт целиком", "Read complete rule"),mx,my,()->minecraft.gui.setScreen(new RuleViewScreen(this,r)));ry+=30;
            for(String line:wrap(r.title()+"\n"+r.explanation()+(r.examples().isBlank()?"":"\n"+tr("Примеры: ", "Examples: ")+r.examples()),rw)){line(g,line,rx,ry,rw,TEXT);ry+=16;}
        }
        bodyTop=oldTop;
        footer(g,notice.isEmpty()?tr("Только ваши правила · импорт не отправляет команды · .json можно передать другу","Your rules only · importing sends no commands · share the .json file"):notice);
    }
    @Override public void onFilesDrop(List<Path> paths){if(!StaffUtilityModules.available())return;if(paths.size()==1)readFile(paths.getFirst());else notice=tr("Перетащите один текстовый файл или JSON", "Drop one text or JSON file");}
}
