package ru.bloodstaff.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightSpeedSettingsTest {
    @Test void oldConfigDefaultsToThreeMinutesAndNormalFlight() {
        var c=new Gson().fromJson("{}",ClientConfig.class);c.sanitize();
        assertEquals(180,c.spectatorTimer.exitGraceSeconds);assertFalse(c.flightSpeed.enabled);
        assertEquals(1,c.flightSpeed.creative);assertEquals(1,c.flightSpeed.spectator);
    }
    @Test void independentSpeedsNeverEnableFlightOrAffectSurvivalWalking() {
        var s=new FlightSpeedSettings();s.creative=2;s.spectator=3;
        assertEquals(1,s.multiplier(true,false,true));s.enabled=true;
        assertEquals(2,s.multiplier(true,false,true));assertEquals(3,s.multiplier(false,true,true));
        assertEquals(1,s.multiplier(false,false,true));assertEquals(1,s.multiplier(true,false,false));
    }
    @Test void settingsPersistAndRejectInvalidRanges() {
        var c=new ClientConfig();c.flightSpeed.enabled=true;c.flightSpeed.creative=.5;c.flightSpeed.spectator=4;c.spectatorTimer.exitGraceSeconds=90;
        var restored=new Gson().fromJson(new Gson().toJson(c),ClientConfig.class);restored.sanitize();
        assertEquals(.5,restored.flightSpeed.creative);assertEquals(4,restored.flightSpeed.spectator);assertEquals(90,restored.spectatorTimer.exitGraceSeconds);
        restored.flightSpeed.creative=Double.NaN;restored.flightSpeed.spectator=100;restored.spectatorTimer.exitGraceSeconds=-5;restored.sanitize();
        assertEquals(1,restored.flightSpeed.creative);assertEquals(5,restored.flightSpeed.spectator);assertEquals(1,restored.spectatorTimer.exitGraceSeconds);
    }
}
