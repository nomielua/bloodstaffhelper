package ru.bloodstaff.client.staff;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpectatorDecisionTest {
    private final SpectatorClock clock=new SpectatorClock();
    private final Object world=new Object();
    private void update(boolean spectator,long now){clock.update("me@local",world,spectator,true,now,10_000);}
    private void leave(){update(true,0);update(true,1000);update(false,2000);}
    @Test void tenSecondGraceThenTwentySecondQuestion(){
        leave();assertTrue(clock.running());assertTrue(clock.exitGrace());assertFalse(clock.prompting());
        update(false,11999);assertFalse(clock.prompting());assertEquals(11999,clock.millis());
        update(false,12000);assertTrue(clock.prompting());assertEquals(20,clock.remainingSeconds(12000));assertEquals(32000,clock.responseDeadline());
        update(false,31999);assertTrue(clock.prompting());assertEquals(1,clock.remainingSeconds(31999));
        update(false,32000);assertFalse(clock.prompting());assertFalse(clock.running());assertEquals(32000,clock.millis());
    }
    @Test void yesKeepsSameTotalAndDoesNotAskEveryTick(){
        leave();update(false,12000);assertTrue(clock.choose(true,12500));assertTrue(clock.retained());
        update(false,50000);assertEquals(50000,clock.millis());assertTrue(clock.running());assertFalse(clock.prompting());assertFalse(clock.exitGrace());
        assertFalse(clock.choose(false,50001));
        update(true,51000);assertFalse(clock.retained());update(false,52000);update(false,62000);assertTrue(clock.prompting());
    }
    @Test void noEndsTimerAndNextSpectatorSessionStartsFresh(){
        leave();update(false,12000);assertTrue(clock.choose(false,12500));assertFalse(clock.running());assertEquals(12500,clock.millis());
        update(false,20000);assertEquals(12500,clock.millis());update(true,25000);assertEquals(0,clock.millis());update(true,26000);assertEquals(1000,clock.millis());
    }
    @Test void lateYesIsRejectedAndLongPauseStopsAtExactDeadline(){
        leave();update(false,12000);assertFalse(clock.choose(true,100000));assertFalse(clock.running());assertEquals(32000,clock.millis());
    }
    @Test void skippedPromptTicksStillApplyAutomaticNo(){leave();update(false,100000);assertFalse(clock.running());assertFalse(clock.prompting());assertEquals(32000,clock.millis());}
    @Test void spectatorReentryCancelsGraceAndQuestionWithoutReset(){
        leave();update(true,11000);assertFalse(clock.exitGrace());assertEquals(11000,clock.millis());
        update(false,12000);update(false,22000);assertTrue(clock.prompting());update(true,23000);assertFalse(clock.prompting());assertTrue(clock.running());assertEquals(23000,clock.millis());
    }
    @Test void disconnectResetAndScopeChangeDiscardPendingQuestion(){
        leave();update(false,12000);clock.disconnect(13000);assertFalse(clock.prompting());assertFalse(clock.running());
        clock.update("me@other",new Object(),true,true,50000);assertEquals(0,clock.millis());clock.reset();assertFalse(clock.running());assertFalse(clock.retained());assertFalse(clock.prompting());
    }
    @Test void onlyActualSpectatorExitCreatesQuestion(){update(false,0);update(false,100000);assertFalse(clock.prompting());assertFalse(clock.running());assertFalse(clock.exitGrace());}
}
