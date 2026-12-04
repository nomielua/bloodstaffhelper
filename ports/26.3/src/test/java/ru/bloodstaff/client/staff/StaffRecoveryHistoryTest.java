package ru.bloodstaff.client.staff;
import java.nio.file.Path;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class StaffRecoveryHistoryTest {
 @TempDir Path dir;
 @Test void recoveryPreservesOnlySavedWorkAndRequiresAConnectedTick(){
  var old=new StaffShiftClock();assertTrue(old.start("uuid@server",0,1000));old.tick("uuid@server",true,true,0);old.tick("uuid@server",true,true,2000);
  var saved=old.snapshot();var recovered=new StaffShiftClock();assertTrue(recovered.restore(saved,999999));
  recovered.tick("uuid@server",true,true,1000999);assertEquals(2000,recovered.snapshot().workMillis());
  recovered.tick("uuid@server",true,true,1001999);assertEquals(3000,recovered.snapshot().workMillis());
  assertFalse(recovered.restore(saved,1));
 }
 @Test void spectatorHistorySplitsMidnightAndNeverChargesDisconnectedHours(){
  var store=new StaffHistoryStore();store.initialize(dir);
  long midnight=LocalDate.of(2026,10,26).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
  store.tick("u@server","FFA SMP",true,true,0,midnight-1000);
  store.tick("u@server","FFA SMP",true,true,2000,midnight+1000);
  store.tick("u@server","FFA SMP",false,false,2000,midnight+1000);
  store.tick("u@hub","Hub",true,false,99_000_000,midnight+99_000_000);
  var days=store.days("u",0,"",midnight+2000);assertEquals(2,days.size());assertEquals(2000,days.stream().mapToLong(d->d.spectator).sum());
  assertTrue(store.days("other",0,"",midnight+2000).isEmpty());assertTrue(store.days("u",0,"Hub",midnight+2000).isEmpty());store.flush();
 }
 @Test void unfinishedShiftIsSavedAndCanBeExplicitlyDiscarded(){
  var store=new StaffHistoryStore();store.initialize(dir);var clock=new StaffShiftClock();clock.start("u@s",0,123);store.checkpoint(clock.snapshot());store.flush();
  var reload=new StaffHistoryStore();reload.initialize(dir);assertEquals(clock.snapshot(),reload.recovery());reload.checkpoint(null);reload.flush();
  var clean=new StaffHistoryStore();clean.initialize(dir);assertNull(clean.recovery());
 }
}
