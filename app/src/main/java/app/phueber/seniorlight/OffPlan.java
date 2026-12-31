package app.phueber.seniorlight;

/**
 * When a light that was left on blinks and when it goes off: off after one hour,
 * blinking (and vibrating) 5, 2 and 1 minutes before, then vibrating through the
 * last seconds: 30, 20, 10, 5, 3, 2, 1. All times are milliseconds since it was
 * switched on. Pure, so it is unit tested; {@link AutoOff} does it.
 */
final class OffPlan {
    private OffPlan() {}

    private static final long MINUTE = 60_000;
    static final long OFF = 60 * MINUTE;
    private static final long[] BLINKS = {OFF - 5 * MINUTE, OFF - 2 * MINUTE, OFF - MINUTE};
    private static final long[] COUNTDOWN = {OFF - 30_000, OFF - 20_000, OFF - 10_000, OFF - 5_000,
            OFF - 3_000, OFF - 2_000, OFF - 1_000};
    /** A warning later than this (the phone slept) would say the wrong time: left out. */
    static final long LATE = 20_000;
    /** The same for the countdown, whose last seconds follow each other closely. */
    static final long COUNTDOWN_LATE = 500;

    enum Step { NOTHING, BLINK, VIBRATE, OFF }

    /** What to do now, {@code on} ms after the light went on, woken for the moment {@code due}. */
    static Step at(long due, long on) {
        if (on >= OFF) return Step.OFF;
        if (on < due || on - due > LATE) return Step.NOTHING;
        for (long w : BLINKS) if (w == due) return Step.BLINK;
        if (on - due > COUNTDOWN_LATE) return Step.NOTHING;
        for (long w : COUNTDOWN) if (w == due) return Step.VIBRATE;
        return Step.NOTHING;
    }

    /** The next moment after {@code on} at which something is due. */
    static long next(long on) {
        for (long w : BLINKS) if (w > on) return w;
        for (long w : COUNTDOWN) if (w > on) return w;
        return OFF;
    }
}
