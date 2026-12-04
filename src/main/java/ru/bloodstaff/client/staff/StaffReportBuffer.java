package ru.bloodstaff.client.staff;

import java.util.*;

/** Contains only messages already received by the local player. Matches are search hints. */
public final class StaffReportBuffer {
    public record Entry(long time,String text,boolean report,List<String> matched) {}
    private final ArrayDeque<Entry> entries=new ArrayDeque<>();
    private long revision;
    public static List<String> phrases(String input) {
        if(input==null)return List.of();
        return Arrays.stream(input.toLowerCase(Locale.ROOT).split("[\\n;,]"))
                .map(String::strip).filter(s->!s.isEmpty()&&s.length()<=120).distinct().limit(64).toList();
    }
    public Optional<Entry> accept(String text,String reportWords,String keywords,int limit,long now) {
        if(text==null||text.length()>8192)return Optional.empty();
        String lowered=text.toLowerCase(Locale.ROOT);
        List<String> reports=phrases(reportWords).stream().filter(lowered::contains).toList();
        List<String> words=phrases(keywords).stream().filter(lowered::contains).toList();
        if(reports.isEmpty()&&words.isEmpty())return Optional.empty();
        var combined=new LinkedHashSet<>(reports);combined.addAll(words);
        var entry=new Entry(now,text,!reports.isEmpty(),List.copyOf(combined));entries.addFirst(entry);
        while(entries.size()>Math.clamp(limit,25,500))entries.removeLast();
        revision++;
        return Optional.of(entry);
    }
    public List<Entry> search(String query,boolean reportsOnly) {
        String q=query==null?"":query.strip().toLowerCase(Locale.ROOT);
        return entries.stream().filter(e->!reportsOnly||e.report).filter(e->q.isEmpty()||e.text.toLowerCase(Locale.ROOT).contains(q)).toList();
    }
    public long revision(){return revision;}
    public void clear(){if(!entries.isEmpty()){entries.clear();revision++;}}
}
