package ru.bloodstaff.client.staff;

import java.util.*;

/** Local workflow, never server confirmation, freezing, hidden tracking or punishment. */
public final class StaffCheckSession {
    public record Position(String dimension,double x,double y,double z) {
        public Position {if(dimension==null||dimension.length()>160||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("position");}
    }
    public record Check(String scope,String nickname,long startedAt,long deadline,Position position,String outcome) {}
    private Check active;
    private final ArrayDeque<Check> history=new ArrayDeque<>();
    public Check start(String scope,String nickname,int seconds,Position position,long now) {
        if(active!=null)throw new IllegalStateException("active");
        nickname=nickname(nickname);if(scope==null||scope.isBlank()||scope.length()>320||seconds<0||seconds>86400||now<0)throw new IllegalArgumentException("input");
        active=new Check(scope,nickname,now,seconds==0?0:Math.addExact(now,seconds*1000L),position,"");return active;
    }
    public Optional<Check> active(){return Optional.ofNullable(active);}
    public List<Check> history(){return List.copyOf(history);}
    public long remainingSeconds(long now) {return active==null||active.deadline==0?0:Math.max(0,(active.deadline-now+999)/1000);}
    public boolean expired(long now){return active!=null&&active.deadline>0&&now>=active.deadline;}
    public void finish(String outcome) {
        if(active==null)return;
        String status=outcome==null?"":outcome.strip();if(status.isEmpty()||status.length()>160)throw new IllegalArgumentException("outcome");
        history.addFirst(new Check(active.scope,active.nickname,active.startedAt,active.deadline,active.position,status));
        while(history.size()>100)history.removeLast();active=null;
    }
    public void clear(){active=null;history.clear();}
    public static String nickname(String value) {
        if(value==null||!value.matches("[A-Za-z0-9_]{1,16}"))throw new IllegalArgumentException("nickname");return value;
    }
    /** No slash is prepended: a user may deliberately choose plain chat. */
    public static String message(String template,String nickname) {
        nickname=nickname(nickname);if(template==null||template.isBlank())return "";
        String value=template.strip().replace("%nick%",nickname);
        if(value.length()>256||value.codePoints().anyMatch(c->c<32||c==127||c==0xA7)||value.equals("/")
                ||value.contains("<сообщение>")||value.contains("<message>")||value.contains("%nick%"))throw new IllegalArgumentException("message");
        return value;
    }
}
