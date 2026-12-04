package ru.bloodstaff.client.staff;

import java.time.*;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.gui.GuiTextField;
import static ru.bloodstaff.client.hud.HudStyle.tr;

public final class StaffChatScreen extends StaffUtilityScreen {
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private final GuiTextField search=field(tr("Поиск в полученных сообщениях", "Search received messages"),128);
    private final GuiTextField reports=field(tr("Слова жалоб / report через запятую", "Report keywords, comma separated"),4096);
    private final GuiTextField words=field(tr("Другие ключевые слова через запятую", "Other keywords, comma separated"),4096);
    private boolean reportsOnly, options;
    private record Row(StaffReportBuffer.Entry entry,java.util.List<String> lines,int offset,int height) {}
    private java.util.List<Row> rows=java.util.List.of();
    private long cachedRevision=-1;
    private int cachedWidth,contentHeight;
    private String cachedQuery="";
    private boolean cachedReports;
    public StaffChatScreen(Screen parent){super(parent,tr("Чат стаффа", "Staff chat"));var c=BloodStaffClient.config().staffChat;reports.setValue(c.reportKeywords);words.setValue(c.keywords);search.setResponder(s->scroll=0);}
    @Override protected int preferredPanelWidth(){return 750;}
    @Override protected int preferredPanelHeight(){return 450;}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(!begin(g,tr("Чат стаффа", "Staff chat"),mx,my))return;
        var c=BloodStaffClient.config().staffChat;int x=left+14,y=bodyTop,w=panelWidth-28,bw=(w-18)/4;
        action(g,x,y,bw,c.enabled?tr("Модуль: включён","Module: on"):tr("Модуль: выключен","Module: off"),mx,my,()->{c.enabled=!c.enabled;BloodStaffClient.saveConfig();});
        action(g,x+bw+6,y,bw,options?tr("Сообщения","Messages"):tr("Настройки","Settings"),mx,my,()->{options=!options;scroll=0;unfocus();});
        action(g,x+2*(bw+6),y,bw,reportsOnly?tr("Только жалобы","Reports only"):tr("Все совпадения","All matches"),mx,my,()->{reportsOnly=!reportsOnly;scroll=0;});
        action(g,x+3*(bw+6),y,bw,tr("Очистить окно","Clear window"),mx,my,()->StaffUtilityModules.reports().clear());y+=34;
        if(options){
            int oldTop=bodyTop;bodyTop=y;y-=scroll;
            line(g,tr("Признаки report/жалоб в уже доступном чате", "Report markers in chat you already receive"),x,y,w,TEXT);y+=20;input(g,reports,x,y,w,mx,my,delta);y+=38;
            line(g,tr("Другие слова для выделения", "Other words to highlight"),x,y,w,TEXT);y+=20;input(g,words,x,y,w,mx,my,delta);y+=38;
            action(g,x,y,w,c.highlight?tr("Подсветка обычного чата: включена","Highlight regular chat: on"):tr("Подсветка обычного чата: выключена","Highlight regular chat: off"),mx,my,()->{c.highlight=!c.highlight;BloodStaffClient.saveConfig();});y+=32;
            action(g,x,y,w,tr("Сохранить слова","Save keywords"),mx,my,()->{c.reportKeywords=reports.getValue();c.keywords=words.getValue();c.sanitize();BloodStaffClient.saveConfig();notice=tr("Слова сохранены. Они применяются к новым сообщениям.","Keywords saved. They apply to new messages.");});y+=34;
            for(String line:wrap(tr("Совпадение слова не доказывает нарушение. Здесь нет автоматических наказаний. Пустые списки ничего не собирают.","A keyword match is not evidence. There are no automatic punishments. Empty keyword lists collect nothing."),w)){line(g,line,x,y,w,MUTED);y+=16;}
            scrollbar(g,y-(bodyTop-scroll)+16);bodyTop=oldTop;
        }else{
            input(g,search,x,y,w,mx,my,delta);y+=36;int listTop=y,oldTop=bodyTop;bodyTop=listTop;
            updateRows(w);
            maximumScroll=Math.max(0,contentHeight-(bodyBottom-listTop));scroll=Math.clamp(scroll,0,maximumScroll);
            if(rows.isEmpty())line(g,tr("Совпадений нет. Настройте слова и включите модуль.","No matches. Configure keywords and enable the module."),x,listTop+8,w,MUTED);
            for(var row:rows){
                y=listTop+row.offset-scroll;if(y+row.height<listTop||y>bodyBottom)continue;var e=row.entry;
                line(g,TIME.format(Instant.ofEpochMilli(e.time()))+" · "+(e.report()?tr("Жалоба / report","Report"):tr("Ключевое слово","Keyword"))+" · "+String.join(", ",e.matched()),x,y+5,w-100,MUTED);
                action(g,x+w-92,y,92,tr("Копировать","Copy"),mx,my,()->copy(e.text()));y+=28;
                for(String line:row.lines){line(g,line,x+8,y,w-28,TEXT);y+=16;}
            }
            bodyTop=oldTop;
        }
        footer(g,notice.isEmpty()?tr("Только полученный чат · очищается при смене подключения · ключевые слова — подсказка","Received chat only · cleared on connection change · keywords are hints"):notice);
    }
    private void updateRows(int width){
        var buffer=StaffUtilityModules.reports();String query=search.getValue();
        if(cachedRevision==buffer.revision()&&cachedWidth==width&&cachedReports==reportsOnly&&cachedQuery.equals(query))return;
        cachedRevision=buffer.revision();cachedWidth=width;cachedReports=reportsOnly;cachedQuery=query;
        var result=new java.util.ArrayList<Row>();int offset=0;
        for(var entry:buffer.search(query,reportsOnly)){
            var lines=wrap(entry.text(),width-28);lines=java.util.List.copyOf(lines.subList(0,Math.min(6,lines.size())));
            int height=lines.size()*16+44;result.add(new Row(entry,lines,offset,height));offset+=height;
        }
        rows=java.util.List.copyOf(result);contentHeight=offset;
    }
}
