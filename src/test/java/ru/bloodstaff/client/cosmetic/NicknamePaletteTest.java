package ru.bloodstaff.client.cosmetic;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.ClickEvent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class NicknamePaletteTest {
 @Test void directionHasOppositeMotionAndKeepsLegacyDefault() {
  var colors=List.of(0xFF0000,0x00FF00,0x0000FF);
  for(boolean stepped:List.of(false,true)){
   var left=new NicknamePalette(colors,true,stepped,6000,false);
   var right=new NicknamePalette(colors,true,stepped,6000,true);
   assertEquals(left.at(0,6,0),right.at(0,6,0));
   assertNotEquals(left.at(0,6,2000),right.at(0,6,2000));
   assertEquals(right,NicknamePalette.parse(right.json(),0));
   assertFalse(left.json().getAsJsonObject().has("direction"));
   for(int t=0;t<12000;t+=37)assertTrue(right.at(3,6,t)>=0);
  }
 }
 @Test void staticGradientAndMulticolorNeverDependOnTime(){
  var gradient=new NicknamePalette(List.of(0xFF0000,0x0000FF),false,false,6000);
  assertEquals(0xFF0000,gradient.at(0,3,100));assertEquals(0x800080,gradient.at(1,3,100));assertEquals(0x0000FF,gradient.at(2,3,999999));
  assertEquals(gradient.at(1,8,0),gradient.at(1,8,900000));
  var stepped=new NicknamePalette(List.of(0xFF0000,0x0000FF),false,true,6000);
  assertEquals(0xFF0000,stepped.at(2,8,900000));assertEquals(0x0000FF,stepped.at(3,8,0));
 }
 @Test void animationIsPeriodicAndJsonRejectsUnboundedOrInjectedValues(){
  var p=new NicknamePalette(List.of(0xFF0000,0x00FF00,0x0000FF),true,false,6000);
  assertNotEquals(p.at(0,8,0),p.at(0,8,1000));assertEquals(p.at(2,8,1234),p.at(2,8,7234));assertEquals(p,NicknamePalette.parse(p.json(),0));
  assertThrows(IllegalArgumentException.class,()->new NicknamePalette(List.of(0xFFFFFF),true,false,999));
  var json=p.json().getAsJsonObject();json.getAsJsonArray("colors").set(0,new com.google.gson.JsonPrimitive("#FF0000<script>"));
  assertThrows(IllegalArgumentException.class,()->NicknamePalette.parse(json,0));
 }
 @Test void perLetterGradientPreservesClicksDecorationsAndOriginal() {
  var click=new ClickEvent.RunCommand("/msg Nomie ");
  var original=Component.empty().append(Component.literal("[Staff] ").withColor(0xAABBCC)).append(Component.literal("Nomie").withStyle(Style.EMPTY.withClickEvent(click).withBold(true))).append("!");
  var result=CosmeticNameText.color(original,"Nomie",new NicknamePalette(List.of(0xFF0000,0x0000FF),false,false,6000),0);
  var colors=new java.util.ArrayList<Integer>();result.visit((style,text)->{if(style.getClickEvent()!=null){assertEquals(click,style.getClickEvent());assertTrue(style.isBold());colors.add(style.getColor().getValue());}return Optional.empty();},Style.EMPTY);
  assertEquals(5,colors.size());assertEquals(0xFF0000,colors.getFirst());assertEquals(0x0000FF,colors.getLast());assertEquals(original.getString(),result.getString());assertNull(original.getSiblings().get(1).getStyle().getColor());
 }
}
