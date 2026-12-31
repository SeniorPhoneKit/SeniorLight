package app.phueber.seniorlight;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class OffPlanTest {
    private static final long MIN = 60_000;

    @Test public void warnsFiveTwoAndOneMinuteBeforeTheHour() {
        assertEquals(55 * MIN, OffPlan.next(0));
        assertEquals(58 * MIN, OffPlan.next(55 * MIN));
        assertEquals(59 * MIN, OffPlan.next(58 * MIN + 5));
    }

    @Test public void vibratesThroughTheLastSeconds() {
        long at = 59 * MIN;
        for (int s : new int[] {30, 20, 10, 5, 3, 2, 1}) {
            long due = 60 * MIN - s * 1000;
            assertEquals(due, OffPlan.next(at));
            assertEquals(OffPlan.Step.VIBRATE, OffPlan.at(due, due + 5));
            assertEquals(OffPlan.Step.NOTHING, OffPlan.at(due, due + 501));
            at = due;
        }
        assertEquals(60 * MIN, OffPlan.next(at));
    }

    @Test public void blinksWhenDueAndGoesOffAtTheHour() {
        for (long m : new long[] {55, 58, 59}) {
            assertEquals(OffPlan.Step.BLINK, OffPlan.at(m * MIN, m * MIN + 3));
        }
        assertEquals(OffPlan.Step.OFF, OffPlan.at(60 * MIN, 60 * MIN));
    }

    @Test public void aLateWarningIsLeftOutButOffNever() {
        assertEquals(OffPlan.Step.NOTHING, OffPlan.at(55 * MIN, 56 * MIN));
        assertEquals(OffPlan.Step.OFF, OffPlan.at(55 * MIN, 70 * MIN));
        assertEquals(58 * MIN, OffPlan.next(56 * MIN));
    }

    @Test public void tooEarlyDoesNothing() {
        assertEquals(OffPlan.Step.NOTHING, OffPlan.at(55 * MIN, 54 * MIN));
        assertEquals(OffPlan.Step.NOTHING, OffPlan.at(60 * MIN, 59 * MIN + 30_000));
    }
}
