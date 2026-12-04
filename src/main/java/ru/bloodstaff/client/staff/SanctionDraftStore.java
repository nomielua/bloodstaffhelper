package ru.bloodstaff.client.staff;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;

/** Local, account/server-scoped prepared drafts. They are never automatically submitted. */
public final class SanctionDraftStore {
    private record Stored(String scope,SanctionCommand.Draft draft) {}
    private static final class Data { List<Stored> drafts=new ArrayList<>(); }
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private Data data=new Data();private Path file;
    private final java.util.concurrent.ExecutorService writer=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"BloodStaff sanction drafts");t.setDaemon(true);return t;});
    public void initialize(Path directory) {
        file=directory.resolve("bloodstaff/staff-sanction-drafts.json");
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))return;
        try {
            if(Files.size(file)>1024*1024)throw new IOException("Draft file too large");
            Data loaded=JSON.fromJson(Files.readString(file),Data.class);
            if(loaded==null||loaded.drafts==null||loaded.drafts.size()>128)throw new IOException("Invalid drafts");
            loaded.drafts.removeIf(e->!valid(e));data=loaded;
        }catch(Exception failure){
            org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not read sanction drafts; preserving original",failure);
            try{Files.copy(file,file.resolveSibling("staff-sanction-drafts-invalid-"+System.currentTimeMillis()+".json"));}catch(IOException ignored){}
        }
    }
    private static boolean valid(Stored e) {
        if(e==null||e.scope==null||e.scope.isBlank()||e.scope.length()>320||e.draft==null)return false;
        var d=e.draft;
        if(d.key()==null||!d.key().matches("[A-Za-z0-9_-]{1,64}")||d.kind()==null||d.kind()==StaffActionParser.Kind.REPORT)return false;
        try {SanctionCommand.safe(d.nickname(),16);SanctionCommand.safe(d.duration(),64);SanctionCommand.safe(d.reason(),180);return true;}
        catch(IllegalArgumentException invalid){return false;}
    }
    public List<SanctionCommand.Draft> list(String scope){return data.drafts.stream().filter(e->e.scope.equals(scope)).map(Stored::draft).toList();}
    public boolean put(String scope,SanctionCommand.Draft draft) {
        var entry=new Stored(scope,draft);if(!valid(entry))return false;
        for(int i=0;i<data.drafts.size();i++)if(data.drafts.get(i).scope.equals(scope)&&data.drafts.get(i).draft.key().equals(draft.key())) {
            if(data.drafts.get(i).equals(entry))return true;data.drafts.set(i,entry);save();return true;
        }
        if(list(scope).size()>=32||data.drafts.size()>=128)return false;
        data.drafts.add(entry);save();return true;
    }
    public void delete(String scope,String key){if(data.drafts.removeIf(e->e.scope.equals(scope)&&e.draft.key().equals(key)))save();}
    private void save(){
        if(file==null)return;String snapshot=JSON.toJson(data);Path destination=file;
        writer.execute(()->{
            try {
                Files.createDirectories(destination.getParent());Path temp=Files.createTempFile(destination.getParent(),".sanction-drafts-",".tmp");
                try{Files.writeString(temp,snapshot);try{Files.move(temp,destination,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ignored){Files.move(temp,destination,StandardCopyOption.REPLACE_EXISTING);}}
                finally{Files.deleteIfExists(temp);}
            }catch(IOException failure){org.slf4j.LoggerFactory.getLogger("BloodStaff").warn("Could not save sanction drafts",failure);}
        });
    }
    public void flush(){try{writer.submit(()->{}).get();}catch(InterruptedException ex){Thread.currentThread().interrupt();}catch(java.util.concurrent.ExecutionException ex){throw new IllegalStateException(ex);}}
}
