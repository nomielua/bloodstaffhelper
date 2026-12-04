package ru.bloodstaff.client.config;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class StandaloneConfigTest {
    @Test void nullSectionsAndInvalidHudCoordinatesRecoverWithoutNetworkPolicy(){
        var c=new Gson().fromJson("{\"staffChecks\":null,\"staffChat\":null,\"staffRulebook\":null,\"staffWorkspace\":null,\"sanctions\":null,\"spectatorTimer\":null,\"staffStats\":null,\"chatViolations\":null}",ClientConfig.class);
        c.sanitize();assertNotNull(c.staffChecks);assertNotNull(c.staffChat);assertNotNull(c.sanctions);
        assertFalse(c.sanctions.enabled);assertTrue(c.sanctions.commands.isEmpty());
        c.staffStats.position.x=Double.NaN;c.staffStats.position.scale=Double.POSITIVE_INFINITY;c.staffStats.alignment=null;
        c.staffWorkspace.statusPosition=null;c.sanitize();
        assertEquals(.02,c.staffStats.position.x);assertEquals(ClientConfig.DEFAULT_HUD_SCALE,c.staffStats.position.scale);
        assertEquals("LEFT",c.staffStats.alignment);assertNotNull(c.staffWorkspace.statusPosition);
    }
    @Test void enabledModulesAndTemplatesPersistWithoutStaffLease(){
        var c=new ClientConfig();c.sanctions.enabled=true;c.nicknameCopy=true;c.staffStats.enabled=true;c.staffChat.enabled=true;
        c.sanctions.commands.put("MUTE","/mute %nick% %duration% %reason%");
        var restored=new Gson().fromJson(new Gson().toJson(c),ClientConfig.class);restored.sanitize();
        assertTrue(restored.sanctions.enabled);assertTrue(restored.nicknameCopy);assertTrue(restored.staffStats.enabled);assertTrue(restored.staffChat.enabled);
        assertEquals(c.sanctions.commands,restored.sanctions.commands);
    }
}
