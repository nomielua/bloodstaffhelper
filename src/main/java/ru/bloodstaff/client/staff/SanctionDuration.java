package ru.bloodstaff.client.staff;

import java.time.*;
import java.util.*;
import java.util.regex.Pattern;

/** Strict, locale-independent parsing; a bare number never silently means hours or days. */
public final class SanctionDuration {
    public static final long MAX_SECONDS = 3650L * 86_400;
    private static final Pattern PART = Pattern.compile("([0-9]{1,12})\\s*([дdчhмmсsнw])",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    public record Value(long seconds, boolean permanent) {
        public Instant endAt(Instant now) { return permanent ? null : now.plusSeconds(seconds); }
        public String format(String format,String permanentToken) {
            if(permanent) {
                if(permanentToken==null||!permanentToken.matches("[A-Za-zА-Яа-яЁё0-9_+-]{1,32}"))throw new IllegalArgumentException("permanent_token");
                return permanentToken;
            }
            return switch(format) {
                case "SECONDS" -> Long.toString(seconds);
                case "SECONDS_SUFFIX" -> seconds+"s";
                case "MINUTES" -> {if(seconds%60!=0)throw new IllegalArgumentException("whole_minutes");yield Long.toString(seconds/60);}
                default -> compact(seconds);
            };
        }
    }
    private SanctionDuration() {}
    public static Value parse(String input) {
        if(input==null||input.length()>64||input.codePoints().anyMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT))throw new IllegalArgumentException("duration");
        String text=input.strip().toLowerCase(Locale.ROOT);
        if(Set.of("permanent","perm","навсегда","бессрочно").contains(text))return new Value(0,true);
        if(text.isEmpty())throw new IllegalArgumentException("duration");
        var matcher=PART.matcher(text);var used=new HashSet<Long>();long seconds=0;int end=0;
        while(matcher.find()) {
            if(!text.substring(end,matcher.start()).isBlank())throw new IllegalArgumentException("duration");
            long unit=switch(matcher.group(2).charAt(0)){case 'д','d'->86_400;case 'ч','h'->3600;case 'м','m'->60;case 'н','w'->604_800;default->1;};
            if(!used.add(unit))throw new IllegalArgumentException("duration");
            long amount;
            try {amount=Long.parseLong(matcher.group(1));seconds=Math.addExact(seconds,Math.multiplyExact(amount,unit));}
            catch(ArithmeticException|NumberFormatException e){throw new IllegalArgumentException("duration",e);}
            if(seconds>MAX_SECONDS)throw new IllegalArgumentException("duration");
            end=matcher.end();
        }
        if(end==0||!text.substring(end).isBlank()||seconds<=0)throw new IllegalArgumentException("duration");
        return new Value(seconds,false);
    }
    public static Value fromCommand(String token,String format,String permanentToken) {
        if(permanentToken!=null&&!permanentToken.isEmpty()&&permanentToken.equalsIgnoreCase(token))return new Value(0,true);
        if("SECONDS".equals(format)||"MINUTES".equals(format)) {
            if(token==null||!token.matches("[0-9]{1,12}"))throw new IllegalArgumentException("duration");
            try {
                long seconds=Math.multiplyExact(Long.parseLong(token),"MINUTES".equals(format)?60:1);
                if(seconds<=0||seconds>MAX_SECONDS)throw new IllegalArgumentException("duration");
                return new Value(seconds,false);
            } catch(ArithmeticException ex){throw new IllegalArgumentException("duration",ex);}
        }
        return parse(token);
    }
    public static String compact(long seconds) {
        var out=new StringBuilder();long[] units={86400,3600,60,1};String[] names={"d","h","m","s"};
        for(int i=0;i<units.length;i++){long value=seconds/units[i];seconds%=units[i];if(value>0)out.append(value).append(names[i]);}
        return out.toString();
    }
}
