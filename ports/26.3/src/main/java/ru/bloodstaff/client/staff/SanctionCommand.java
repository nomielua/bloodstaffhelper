package ru.bloodstaff.client.staff;

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import ru.bloodstaff.client.config.SanctionSettings;

/** Pure command construction and matching; this class never sends network messages. */
public final class SanctionCommand {
    private static final Pattern SLOT=Pattern.compile("%([A-Za-z_]+)%");
    public record Draft(String key,StaffActionParser.Kind kind,String nickname,String duration,String reason) {
        public static Draft empty(){return new Draft(UUID.randomUUID().toString(),StaffActionParser.Kind.BAN,"","","");}
    }
    public record Prepared(StaffActionParser.Kind kind,String nickname,String reason,String id,boolean removal,
                           String command,SanctionDuration.Value duration,String journalKey) {
        public Instant expectedEnd(Instant now){return duration==null?null:duration.endAt(now);}
    }
    private SanctionCommand() {}
    public static Prepared prepare(Draft draft,SanctionSettings settings) {
        requireKind(draft.kind()); String nickname=nickname(draft.nickname()),reason=safe(draft.reason(),180);
        String template=settings.commands.getOrDefault(draft.kind().name(),"");
        validateTemplate(template,false);
        SanctionDuration.Value duration=template.contains("%duration%")?SanctionDuration.parse(draft.duration()):null;
        if(template.contains("%reason%")&&reason.isEmpty())throw new IllegalArgumentException("reason");
        Map<String,String> slots=Map.of("nick",nickname,"reason",reason,"duration",duration==null?"":duration.format(settings.durationFormat,settings.permanentToken));
        return new Prepared(draft.kind(),nickname,reason,"",false,expand(template,slots),duration,"");
    }
    public static Prepared removal(StaffJournalStore.Entry entry,SanctionSettings settings) {
        requireKind(entry.kind());if(entry.revoked())throw new IllegalArgumentException("revoked");
        String template=settings.removals.getOrDefault(entry.kind().name(),"");validateTemplate(template,true);
        String nickname=nickname(entry.target()),id=safe(entry.id(),18);
        if(template.contains("%id%")&&!id.matches("[0-9]{1,18}"))throw new IllegalArgumentException("id");
        String command=expand(template,Map.of("nick",nickname,"id",id));
        return new Prepared(entry.kind(),nickname,"",id,true,command,null,entry.key());
    }
    /** Only commands matching an explicitly configured complete template are intercepted. */
    public static Optional<Prepared> match(String incoming,SanctionSettings settings) {
        String command;
        try{command=validateCommand(incoming);}catch(IllegalArgumentException invalid){return Optional.empty();}
        for(boolean removal:new boolean[]{false,true})for(var kind:List.of(StaffActionParser.Kind.BAN,StaffActionParser.Kind.MUTE,StaffActionParser.Kind.VOICE_MUTE)) {
            String template=(removal?settings.removals:settings.commands).getOrDefault(kind.name(),"");
            try {
                validateTemplate(template,removal);
                var slots=SLOT.matcher(template);var keys=new ArrayList<String>();var expression=new StringBuilder("^");int end=0;
                while(slots.find()) {
                    expression.append(literal(template.substring(end,slots.start())));
                    String key=slots.group(1);keys.add(key);
                    expression.append(switch(key){case "nick"->"([A-Za-z0-9_]{1,16})";case "id"->"([0-9]{1,18})";case "reason"->"(.{1,180})";default->"([^\\s]{1,64})";});end=slots.end();
                }
                expression.append(literal(template.substring(end))).append('$');
                var match=Pattern.compile(expression.toString(),Pattern.CASE_INSENSITIVE).matcher(command);
                if(!match.matches())continue;
                var values=new HashMap<String,String>();for(int i=0;i<keys.size();i++)values.put(keys.get(i),match.group(i+1));
                String nickname=values.getOrDefault("nick","");
                // ID-only removal is prepared from the journal, where a verified target is available.
                if(nickname.isEmpty())continue;
                SanctionDuration.Value duration=values.containsKey("duration")?SanctionDuration.fromCommand(values.get("duration"),settings.durationFormat,settings.permanentToken):null;
                return Optional.of(new Prepared(kind,nickname,values.getOrDefault("reason",""),values.getOrDefault("id",""),removal,command,duration,""));
            }catch(IllegalArgumentException ignored){ }
        }
        return Optional.empty();
    }
    public static void validateTemplate(String template,boolean removal) {
        validateCommand(template);var slots=SLOT.matcher(template);var used=new HashSet<String>();
        Set<String> allowed=removal?Set.of("nick","id"):Set.of("nick","duration","reason");
        while(slots.find())if(!allowed.contains(slots.group(1))||!used.add(slots.group(1)))throw new IllegalArgumentException("template");
        if(!used.contains("nick")&&!(removal&&used.contains("id")))throw new IllegalArgumentException("template");
        if(SLOT.matcher(template).replaceAll("").contains("%"))throw new IllegalArgumentException("template");
        int firstSpace=template.indexOf(' ');
        if(firstSpace<0||template.substring(0,firstSpace).contains("%"))throw new IllegalArgumentException("template");
    }
    public static String validateCommand(String command) {
        String value=safe(command,256);
        if(!value.matches("/[A-Za-z0-9_:.-]+(?: .*?)?"))throw new IllegalArgumentException("command");
        return value;
    }
    private static String literal(String value) {
        var result=new StringBuilder();var spaces=Pattern.compile(" +").matcher(value);int end=0;
        while(spaces.find()){result.append(Pattern.quote(value.substring(end,spaces.start()))).append(" +");end=spaces.end();}
        return result.append(Pattern.quote(value.substring(end))).toString();
    }
    public static String nickname(String nickname){if(nickname==null||!nickname.matches("[A-Za-z0-9_]{1,16}"))throw new IllegalArgumentException("nickname");return nickname;}
    private static String expand(String template,Map<String,String> values) {
        var out=new StringBuilder();var matcher=SLOT.matcher(template);
        while(matcher.find())matcher.appendReplacement(out,java.util.regex.Matcher.quoteReplacement(values.getOrDefault(matcher.group(1),"")));
        matcher.appendTail(out);return validateCommand(out.toString());
    }
    public static String safe(String value,int max) {
        if(value==null||value.length()>max||value.codePoints().anyMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT))throw new IllegalArgumentException("text");
        return value.strip();
    }
    private static void requireKind(StaffActionParser.Kind kind){if(kind==null||kind==StaffActionParser.Kind.REPORT)throw new IllegalArgumentException("kind");}
    public static Optional<StaffJournalStore.Entry> duplicate(StaffJournalStore journal,String scope,Prepared prepared,long epochNow,int minutes) {
        if(prepared.removal())return Optional.empty();
        return journal.latestActive(scope,prepared.nickname(),prepared.kind()).filter(e->epochNow>=e.time()&&epochNow-e.time()<=Math.clamp(minutes,1,10_080)*60_000L);
    }
}
