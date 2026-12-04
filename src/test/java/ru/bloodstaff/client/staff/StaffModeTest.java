package ru.bloodstaff.client.staff;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class StaffModeTest {
 @Test void recognizesLegacyColorSeparatedSidebarMode(){
  assertEquals("FFA SMP",StaffMode.detect("§aFFA §fSMP","fallback"));
  assertEquals("FFA KB",StaffMode.detect("FFA - §x§f§f§f§f§f§fKB","fallback"));
  assertEquals("Hub",StaffMode.detect("Режим: Хаб","fallback"));
  assertEquals("UltraTest",StaffMode.detect("§cУльтратест","fallback"));
 }
 @Test void unknownModesRetainTheRealServerScope(){assertEquals("example.org:25565",StaffMode.detect("Bloodstone", "example.org:25565"));}
}
