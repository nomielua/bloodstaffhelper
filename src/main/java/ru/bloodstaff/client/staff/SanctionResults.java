package ru.bloodstaff.client.staff;

import java.util.*;
import java.util.regex.Pattern;

/** A sent command is pending, never successful. Only anchored system evidence resolves it. */
public final class SanctionResults {
    public enum Status { CONFIRMED, ERROR, UNCONFIRMED }
    public record Result(Status status,SanctionCommand.Prepared command,String evidence) {}
    private record Pending(String scope,String actor,SanctionCommand.Prepared command,long started,long timeout) {}
    private static final String PREFIX="^(?:\\[\\d{1,2}:\\d{2}(?::\\d{2})?]\\s*)?(?:LibertyBans|BLOODSTONE)\\s*[»›>]\\s*";
    private static final Pattern PERMISSION=Pattern.compile(PREFIX+"(?:У вас (?:нет|недостаточно) прав(?: (?:для выполнения этой команды|на выполнение этой команды))?|Недостаточно прав|You (?:do not|don't) have permission(?: to (?:execute|use) this command)?)[.!]?$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    private static final Pattern NOT_FOUND=Pattern.compile(PREFIX+"(?:Игрок|Player)\\s+([A-Za-z0-9_]{1,16})\\s+(?:не найден|not found)[.!]?$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    private Pending pending;
    public boolean busy(){return pending!=null;}
    public void begin(String scope,String actor,SanctionCommand.Prepared command,long now,int timeoutSeconds) {
        if(pending!=null)throw new IllegalStateException("pending");
        if(scope==null||scope.isBlank()||command==null)throw new IllegalArgumentException("scope");
        SanctionCommand.nickname(actor);
        pending=new Pending(scope,actor,command,now,Math.clamp(timeoutSeconds,5,60)*1000L);
    }
    public Optional<Result> accept(String scope,String systemText,long now) {
        if(pending==null||!pending.scope.equals(scope)||systemText==null||systemText.length()>8192)return Optional.empty();
        if(now<pending.started||now-pending.started>pending.timeout)return finish(Status.UNCONFIRMED,"");
        if(pending.command.removal()) {
            var revoke=StaffActionParser.parseRevocation(systemText);
            if(revoke.filter(r->r.actor().equalsIgnoreCase(pending.actor)&&r.kind()==pending.command.kind()
                    &&r.target().equalsIgnoreCase(pending.command.nickname())
                    &&(pending.command.id().isEmpty()||pending.command.id().equals(r.id()))).isPresent())return finish(Status.CONFIRMED,systemText);
        } else {
            var action=StaffActionParser.confirmation(systemText).filter(a -> a.actor().isEmpty() || a.actor().equalsIgnoreCase(pending.actor));
            if(action.filter(a->a.kind()==pending.command.kind()&&a.target().equalsIgnoreCase(pending.command.nickname())).isPresent())return finish(Status.CONFIRMED,systemText);
        }
        String text=systemText.replaceAll("(?i)§[0-9a-fk-orx]","").replace('\u00a0',' ').strip();
        var missing=NOT_FOUND.matcher(text);
        if(PERMISSION.matcher(text).matches()||missing.matches()&&missing.group(1).equalsIgnoreCase(pending.command.nickname()))return finish(Status.ERROR,systemText);
        return Optional.empty();
    }
    public Optional<Result> tick(String scope,long now) {
        if(pending!=null&&(!pending.scope.equals(scope)||now<pending.started||now-pending.started>=pending.timeout))return finish(Status.UNCONFIRMED,"");
        return Optional.empty();
    }
    public Optional<Result> cancel(){return pending==null?Optional.empty():finish(Status.UNCONFIRMED,"");}
    private Optional<Result> finish(Status status,String evidence) {
        var result=new Result(status,pending.command,evidence);pending=null;return Optional.of(result);
    }
}
