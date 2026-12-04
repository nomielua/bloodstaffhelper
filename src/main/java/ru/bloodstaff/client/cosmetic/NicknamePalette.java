package ru.bloodstaff.client.cosmetic;

import com.google.gson.*;
import java.util.List;

/** Small immutable display value. No resource paths, formatting codes or executable expressions. */
public record NicknamePalette(List<Integer> colors, boolean animated, boolean stepped, int periodMs, boolean leftToRight) {
    public NicknamePalette(List<Integer> colors,boolean animated,boolean stepped,int periodMs){this(colors,animated,stepped,periodMs,false);}
    public NicknamePalette {
        colors=List.copyOf(colors);
        if(colors.isEmpty()||colors.size()>8||colors.stream().anyMatch(c->c==null||c<0||c>0xFFFFFF)||periodMs<1000||periodMs>30000)
            throw new IllegalArgumentException("Invalid nickname palette");
    }
    public static NicknamePalette solid(int rgb){return new NicknamePalette(List.of(rgb),false,false,6000);}
    public int at(int letter,int length,long milliseconds) {
        if(colors.size()==1)return colors.getFirst();
        double phase=animated ? Math.floorMod(milliseconds,periodMs)/(double)periodMs : 0;
        if(stepped)return colors.get(Math.floorMod(letter+(leftToRight?-1:1)*(int)(phase*colors.size()),colors.size()));
        if(leftToRight)phase=-phase;
        double x=length<=1?0:Math.clamp(letter/(double)(length-1),0,1);
        double position=animated?(x+phase)*colors.size():x*(colors.size()-1);
        int first=(int)Math.floor(position),second=animated?Math.floorMod(first+1,colors.size()):Math.min(first+1,colors.size()-1);
        first=animated?Math.floorMod(first,colors.size()):Math.min(first,colors.size()-1);
        double t=position-Math.floor(position);int a=colors.get(first),b=colors.get(second),rgb=0;
        for(int shift:new int[]{16,8,0})rgb|=(int)Math.round(((a>>shift)&255)*(1-t)+((b>>shift)&255)*t)<<shift;
        return rgb;
    }
    public static NicknamePalette parse(JsonElement value,int fallback) {
        if(value==null||value.isJsonNull())return solid(fallback);
        if(!value.isJsonObject())throw new IllegalArgumentException("Invalid nickname palette");
        JsonObject json=value.getAsJsonObject();JsonElement array=json.get("colors");
        if(array==null||!array.isJsonArray()||array.getAsJsonArray().size()<2||array.getAsJsonArray().size()>8)throw new IllegalArgumentException("Invalid palette colors");
        var colors=new java.util.ArrayList<Integer>();
        for(JsonElement item:array.getAsJsonArray()){
            if(!item.isJsonPrimitive()||!item.getAsJsonPrimitive().isString())throw new IllegalArgumentException("Invalid palette color");
            var color=CosmeticRoster.parseColor(item.getAsString());if(color.isEmpty())throw new IllegalArgumentException("Invalid palette color");colors.add(color.getAsInt());
        }
        JsonElement mode=json.get("mode"),animated=json.get("animated"),period=json.get("periodMs");
        if(mode==null||!mode.isJsonPrimitive()||!mode.getAsJsonPrimitive().isString()||!List.of("GRADIENT","MULTICOLOR").contains(mode.getAsString()))throw new IllegalArgumentException("Invalid palette mode");
        if(animated==null||!animated.isJsonPrimitive()||!animated.getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException("Invalid palette animation");
        if(period==null||!period.isJsonPrimitive()||!period.getAsJsonPrimitive().isNumber()||!period.getAsString().matches("[0-9]{4,5}"))throw new IllegalArgumentException("Invalid palette period");
        JsonElement direction=json.get("direction");
        if(direction!=null&&(!direction.isJsonPrimitive()||!direction.getAsJsonPrimitive().isString()||!List.of("LEFT_TO_RIGHT","RIGHT_TO_LEFT").contains(direction.getAsString())))throw new IllegalArgumentException("Invalid palette direction");
        return new NicknamePalette(colors,animated.getAsBoolean(),mode.getAsString().equals("MULTICOLOR"),period.getAsInt(),direction!=null&&direction.getAsString().equals("LEFT_TO_RIGHT"));
    }
    public JsonElement json(){if(colors.size()==1)return JsonNull.INSTANCE;var json=new JsonObject();var array=new JsonArray();colors.forEach(c->array.add(String.format(java.util.Locale.ROOT,"#%06X",c)));json.add("colors",array);json.addProperty("mode",stepped?"MULTICOLOR":"GRADIENT");json.addProperty("animated",animated);json.addProperty("periodMs",periodMs);if(leftToRight)json.addProperty("direction","LEFT_TO_RIGHT");return json;}
}
