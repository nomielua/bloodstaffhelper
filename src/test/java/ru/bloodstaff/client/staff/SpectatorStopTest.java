package ru.bloodstaff.client.staff;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpectatorStopTest {
    private final SpectatorClock clock=new SpectatorClock();
    private final Object world=new Object();
    private void update(boolean spectator,long now) { clock.update("staff@server",world,spectator,true,now); }
    private void leave() { update(true,0);update(false,2000); }
    @Test void defaultThresholdIsThreeMinutesThenExistingAnswerWindow() {
        leave();update(false,181999);assertFalse(clock.prompting());assertTrue(clock.exitGrace());
        update(false,182000);assertTrue(clock.prompting());assertEquals(202000,clock.responseDeadline());
        update(false,202000);assertFalse(clock.running());assertEquals(202000,clock.millis());
    }
    @Test void customThresholdAndLongPauseStopAtDeadline() {
        clock.update("staff@server",world,true,true,0,60000);
        clock.update("staff@server",world,false,true,1000,60000);
        clock.update("staff@server",world,false,true,61000,60000);assertTrue(clock.prompting());
        clock.update("staff@server",world,false,true,900000,60000);assertFalse(clock.running());assertEquals(81000,clock.millis());
    }
    @Test void manualStopDuringGracePreservesTimeAndRejectsStaleAnswers() {
        leave();clock.stop(3000);assertEquals(3000,clock.millis());
        update(false,900000);assertEquals(3000,clock.millis());assertFalse(clock.running());assertFalse(clock.prompting());
        assertFalse(clock.choose(true,900001));update(true,900002);assertEquals(0,clock.millis());assertTrue(clock.running());
    }
    @Test void manualStopWorksWhilePromptingAndDuringRetainedTracking() {
        leave();update(false,182000);clock.stop(183000);assertFalse(clock.prompting());assertFalse(clock.running());
        clock.reset();leave();update(false,182000);assertTrue(clock.choose(true,183000));clock.stop(200000);
        update(false,300000);assertEquals(200000,clock.millis());assertFalse(clock.running());assertFalse(clock.retained());
    }
    @Test void repeatedStopsInSpectatorStayStoppedAndPreserveTotal() {
        update(true,0);clock.stop(1000);clock.stop(1001);update(true,2000);
        clock.stop(2001);update(true,3000);
        assertEquals(1000,clock.millis());assertFalse(clock.running());
        update(false,4000);update(true,5000);assertTrue(clock.running());assertEquals(0,clock.millis());
    }
    @Test void stoppingInSpectatorDoesNotRestartOnNextTick() {
        update(true,0);clock.stop(1000);update(true,2000);update(true,3000);
        assertEquals(1000,clock.millis());assertFalse(clock.running());
        update(false,4000);update(true,5000);assertTrue(clock.running());assertEquals(0,clock.millis());
    }
}
