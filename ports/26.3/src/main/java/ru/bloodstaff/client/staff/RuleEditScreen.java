package ru.bloodstaff.client.staff;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodstaff.client.gui.GuiTextField;
import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Editing stays local to the import preview until its outer Save button is used. */
final class RuleEditScreen extends StaffUtilityScreen {
    private final GuiTextField title=field(tr("Номер и название пункта", "Rule number and title"),160);
    private final GuiTextField explanation=field(tr("Пояснение", "Explanation"),16000);
    private final GuiTextField examples=field(tr("Примеры, необязательно", "Examples, optional"),8000);
    private final Consumer<StaffRulebook.Rule> saved;
    RuleEditScreen(Screen parent,StaffRulebook.Rule rule,Consumer<StaffRulebook.Rule> saved){
        super(parent,tr("Редактор правила", "Rule editor"));this.saved=saved;
        title.setValue(rule.title());explanation.setValue(encode(rule.explanation()));examples.setValue(encode(rule.examples()));
    }
    private static String encode(String value){return value.replace("\\","\\\\").replace("\n","\\n");}
    private static String decode(String value){
        var text=new StringBuilder();for(int i=0;i<value.length();i++){
            char c=value.charAt(i);if(c=='\\'&&i+1<value.length()){char next=value.charAt(i+1);if(next=='n'||next=='\\'){text.append(next=='n'?'\n':'\\');i++;continue;}}text.append(c);
        }return text.toString();
    }
    @Override protected int preferredPanelWidth(){return 710;}
    @Override protected int preferredPanelHeight(){return 400;}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(!begin(g,tr("Редактор правила", "Rule editor"),mx,my))return;
        int x=left+14,y=bodyTop-scroll,w=panelWidth-28;
        line(g,tr("Номер / название", "Number / title"),x,y,w,TEXT);y+=20;input(g,title,x,y,w,mx,my,delta);y+=38;
        line(g,tr("Пояснение · \\n означает перенос строки", "Explanation · \\n inserts a line break"),x,y,w,TEXT);y+=20;input(g,explanation,x,y,w,mx,my,delta);y+=38;
        line(g,tr("Примеры · \\n означает перенос строки", "Examples · \\n inserts a line break"),x,y,w,TEXT);y+=20;input(g,examples,x,y,w,mx,my,delta);y+=36;
        action(g,x,y,(w-8)/2,tr("Вставить пояснение из буфера", "Paste full explanation"),mx,my,()->explanation.setValue(encode(minecraft.keyboardHandler.getClipboard())));
        action(g,x+(w+8)/2,y,(w-8)/2,tr("Вставить примеры из буфера", "Paste full examples"),mx,my,()->examples.setValue(encode(minecraft.keyboardHandler.getClipboard())));y+=34;
        action(g,x,y,w,tr("Применить к предпросмотру", "Apply to preview"),mx,my,()->{
            try{var rule=StaffRulebook.validate(new StaffRulebook.Rule(title.getValue(),decode(explanation.getValue()),decode(examples.getValue())));saved.accept(rule);onClose();}
            catch(IllegalArgumentException invalid){notice=tr("Нужно название; пояснение до 8000, примеры до 4000 знаков", "A title is required; explanation up to 8000, examples up to 4000 characters");}
        });
        scrollbar(g,290);footer(g,notice.isEmpty()?tr("Правило не выполняет команды и не задаёт автоматическое наказание","A rule sends no commands and defines no automatic punishment"):notice);
    }
}
