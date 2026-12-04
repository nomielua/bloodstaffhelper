package ru.bloodstaff.client.staff;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Bounded portable JSON or plain text, with atomic replacement only after user review. */
public final class StaffRulebook {
    public record Rule(String title, String explanation, String examples) {}
    private record Document(int format, List<Rule> rules) {}
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final int MAX_RULES = 500, MAX_BYTES = 1024 * 1024;
    private List<Rule> rules = List.of();
    private Path file, exportDirectory;
    public void initialize(Path configDirectory) {
        file = configDirectory.resolve("bloodstaff/staff-rules.json");
        exportDirectory = configDirectory.resolve("bloodstaff/rulebook-exports");
        if(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)) {
            try { rules = importFile(file); }
            catch(Exception failure) {
                org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not load user rulebook; preserving source",failure);
                // Never silently overwrite an unreadable user document.
                try {Files.copy(file,file.resolveSibling("staff-rules-invalid-"+System.currentTimeMillis()+".json"));}
                catch(IOException ignored) {}
            }
        }
    }
    public List<Rule> all() {return rules;}
    public List<Rule> search(String query) {
        String q=query==null?"":query.strip().toLowerCase(Locale.ROOT);
        return rules.stream().filter(r->(r.title+"\n"+r.explanation+"\n"+r.examples).toLowerCase(Locale.ROOT).contains(q)).toList();
    }
    public static Rule validate(Rule rule) {
        if(rule==null)throw new IllegalArgumentException("rule");
        String title=clean(rule.title,160), explanation=clean(rule.explanation,8000), examples=clean(rule.examples,4000);
        if(title.isBlank())throw new IllegalArgumentException("title");
        return new Rule(title,explanation,examples);
    }
    private static String clean(String value,int max) {
        if(value==null||value.length()>max||value.indexOf('\0')>=0)throw new IllegalArgumentException("length");
        return value.replace("\r\n","\n").replace('\r','\n').strip();
    }
    public static List<Rule> importFile(Path path) throws IOException {
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>MAX_BYTES)throw new IOException("file");
        try(var input=Files.newInputStream(path)) {
            byte[] data=input.readNBytes(MAX_BYTES+1);
            if(data.length>MAX_BYTES)throw new IOException("size");
            return parse(new String(data,StandardCharsets.UTF_8));
        }
    }
    public static List<Rule> parse(String input) {
        if(input==null||input.length()>MAX_BYTES||input.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw new IllegalArgumentException("size");
        String text=input.replace("\uFEFF", "").strip();
        if(text.isEmpty())return List.of();
        if(text.startsWith("{")) {
            try {
                Document document=JSON.fromJson(text,Document.class);
                if(document==null||document.format!=1||document.rules==null)throw new IllegalArgumentException("format");
                return checked(document.rules);
            }catch(JsonParseException e) {throw new IllegalArgumentException("json",e);}
        }
        // Each blank line or numbered/Markdown heading starts a new item; unnumbered
        // continuation lines are retained as explanation instead of losing formatting.
        List<Rule> result=new ArrayList<>();String title="";StringBuilder body=new StringBuilder();
        for(String raw:text.replace("\r\n","\n").replace('\r','\n').split("\n",-1)) {
            String line=raw.strip();
            boolean heading=line.matches("^(?:#{1,6}\\s+|(?:[0-9]+(?:\\.[0-9]+)*[.)]?|[-•])\\s+).+");
            if(line.isEmpty()||heading) {
                if(!title.isEmpty()){result.add(validate(new Rule(title,body.toString(),"")));title="";body.setLength(0);}
                if(line.isEmpty())continue;
            }
            if(title.isEmpty()) {
                String headingText=line.replaceFirst("^#{1,6}\\s+","");
                if(headingText.length()<=160)title=headingText;
                else {
                    int end=157;if(Character.isHighSurrogate(headingText.charAt(end-1)))end--;
                    title=headingText.substring(0,end)+"…";body.append(headingText);
                }
            }
            else {if(!body.isEmpty())body.append('\n');body.append(raw);}
        }
        if(!title.isEmpty())result.add(validate(new Rule(title,body.toString(),"")));
        return checked(result);
    }
    private static List<Rule> checked(List<Rule> values) {
        if(values.size()>MAX_RULES)throw new IllegalArgumentException("count");
        return values.stream().map(StaffRulebook::validate).toList();
    }
    public static String serialize(List<Rule> rules) {return JSON.toJson(new Document(1,checked(rules)));}
    public void replace(List<Rule> next) throws IOException {
        List<Rule> validated=checked(next);
        if(file==null)throw new IOException("not initialized");
        atomic(file,serialize(validated));rules=validated;
    }
    public Path export() throws IOException {
        if(exportDirectory==null)throw new IOException("not initialized");
        Path exported=exportDirectory.resolve("BloodStaff-rules-"+System.currentTimeMillis()+".json");
        atomic(exported,serialize(rules));return exported;
    }
    private static void atomic(Path target,String text) throws IOException {
        byte[] bytes=text.getBytes(StandardCharsets.UTF_8);if(bytes.length>MAX_BYTES)throw new IOException("size");
        Files.createDirectories(target.getParent());Path pending=Files.createTempFile(target.getParent(),"rules-",".tmp");
        try {
            Files.write(pending,bytes);
            try{Files.move(pending,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(pending,target,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(pending);}
    }
}
