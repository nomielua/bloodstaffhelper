package ru.bloodstaff.client.staff;

import com.google.gson.Gson;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

/** Daily local history. Only the already-confirmed/deduplicated moderation path can add actions. */
public final class StaffHistoryStore {
    public static final class Day {
        public String scope="", mode="", date="";
        public long spectator,bans,mutes,voiceMutes,reports;
        Day copy(){Day d=new Day();d.scope=scope;d.mode=mode;d.date=date;d.spectator=spectator;d.bans=bans;d.mutes=mutes;d.voiceMutes=voiceMutes;d.reports=reports;return d;}
    }
    private static final class Data { List<Day> days=new ArrayList<>();StaffShiftClock.Summary recovery; }
    private final Gson json=new Gson();
    private Data data=new Data();
    private Path file;
    private String lastScope="",lastMode="";
    private long lastTime,nextSave;
    private boolean watching,dirty;
    private final ExecutorService writer=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"BloodStaff staff history");t.setDaemon(true);return t;});
    public void initialize(Path dir){
        file=dir.resolve("bloodstaff/staff-history.json");
        try{if(Files.isRegularFile(file)&&Files.size(file)<2_000_000){
            Data loaded=json.fromJson(Files.readString(file),Data.class);
            if(loaded==null||loaded.days==null||loaded.days.size()>4096)throw new IllegalArgumentException("Invalid history");
            for(Day d:loaded.days)if(d==null||d.scope==null||d.scope.length()>320||d.mode==null||d.mode.length()>64||d.date==null||!d.date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")||d.spectator<0||d.bans<0||d.mutes<0||d.voiceMutes<0||d.reports<0)throw new IllegalArgumentException("Invalid history entry");
            for(Day d:loaded.days)LocalDate.parse(d.date);
            if(loaded.recovery!=null&&!StaffShiftClock.validRecovery(loaded.recovery))loaded.recovery=null;
            data=loaded;
        }}catch(Exception e){org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Cannot read staff history; preserving file",e);}
    }
    private Day day(String scope,String mode,long epoch){
        String date=Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).toLocalDate().toString();
        for(Day day:data.days)if(day.scope.equals(scope)&&day.mode.equals(mode)&&day.date.equals(date))return day;
        Day d=new Day();d.scope=scope;d.mode=mode;d.date=date;data.days.add(d);
        while(data.days.size()>4096)data.days.removeFirst();return d;
    }
    public void action(String scope,String mode,StaffActionParser.Action action,long epoch){
        Day d=day(scope,mode,epoch);
        switch(action.kind()){case BAN->d.bans++;case MUTE->d.mutes++;case VOICE_MUTE->d.voiceMutes++;case REPORT->d.reports++;}
        dirty=true;save();
    }
    public void tick(String scope,String mode,boolean online,boolean spectating,long monotonic,long epoch){
        if(watching&&monotonic>=lastTime){
            long delta=Math.min(5000,monotonic-lastTime);
            long midnight=Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            long today=Math.min(delta,Math.max(0,epoch-midnight));
            if(delta>0)dirty=true;
            if(today>0)day(lastScope,lastMode,epoch).spectator+=today;
            if(delta>today)day(lastScope,lastMode,midnight-1).spectator+=delta-today;
        }
        lastTime=monotonic;lastScope=scope;lastMode=mode;watching=online&&spectating&&!scope.isEmpty();
        if(monotonic>=nextSave){nextSave=monotonic+15_000;save();}
    }
    public List<Day> days(String account,int days,String mode,long epoch){
        LocalDate today=Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).toLocalDate();
        return data.days.stream().filter(d->d.scope.startsWith(account+"@")&&(mode.isEmpty()||d.mode.equals(mode)))
            .filter(d->{LocalDate date=LocalDate.parse(d.date);return !date.isAfter(today)&&(days<=0||!date.isBefore(today.minusDays(days-1)));})
            .sorted(Comparator.comparing((Day d)->d.date).reversed().thenComparing(d->d.mode)).map(Day::copy).toList();
    }
    public StaffShiftClock.Summary recovery(){return data.recovery;}
    public void checkpoint(StaffShiftClock.Summary summary){if(!Objects.equals(data.recovery,summary)){data.recovery=summary;dirty=true;save();}}
    private void save(){
        if(file==null||!dirty)return;dirty=false;String snapshot=json.toJson(data);Path dest=file;
        writer.execute(()->{try{Files.createDirectories(dest.getParent());Path tmp=Files.createTempFile(dest.getParent(),"staff-history-",".tmp");
            try{Files.writeString(tmp,snapshot);try{Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Cannot save staff history",e);}});
    }
    public void flush(){try{writer.submit(()->{}).get(3,TimeUnit.SECONDS);}catch(Exception ignored){}}
}
