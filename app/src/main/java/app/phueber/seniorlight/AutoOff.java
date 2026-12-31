package app.phueber.seniorlight;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * Switches a forgotten light off after an hour; before that it blinks and vibrates ({@link OffPlan}).
 * Runs from the moment {@link Torch} switches the light on until it goes off by any
 * route. Main thread only.
 */
final class AutoOff {
    private AutoOff() {}

    /** Slow enough to be no strobe: one blink a second, dark for half of it. */
    private static final long BLINK_MS = 500;
    private static final int BLINKS = 3;
    /** Long enough to feel in a pocket, and shorter than half a blink. */
    private static final long VIBRATE_MS = 400;
    /** Later than the timer; Android wants at least 10 minutes of room for such an alarm. */
    private static final long ALARM_WINDOW_MS = 10 * 60_000;

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Runnable step = AutoOff::step;
    private static final Runnable blink = AutoOff::blink;

    /** Set while a light of ours is on. */
    private static Context app;
    private static long onSince;
    /** The moment {@link #step} waits for, in ms since the light went on. */
    private static long due;
    private static PowerManager.WakeLock awake;

    /** Half blinks still to come; 0 while not blinking. */
    private static int halves;
    private static boolean dark;

    /** The light was switched on, or on again: the hour starts now. */
    static void start(Context ctx) {
        cancel();
        app = ctx.getApplicationContext();
        onSince = SystemClock.elapsedRealtime();
        // With the screen off the phone would sleep, and the timer with it.
        PowerManager pm = app.getSystemService(PowerManager.class);
        if (pm != null) {
            awake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SeniorLight:autoOff");
            awake.setReferenceCounted(false);
            awake.acquire(OffPlan.OFF + 60_000);
        }
        // For a light without LightService (see LightService.start), whose process
        // Android may freeze, and the timer with it.
        AlarmManager am = app.getSystemService(AlarmManager.class);
        if (am != null) {
            am.setWindow(AlarmManager.ELAPSED_REALTIME_WAKEUP, onSince + OffPlan.OFF, ALARM_WINDOW_MS,
                    ToggleReceiver.autoOffIntent(app));
        }
        waitForNext();
    }

    /** The light is off. */
    static void cancel() {
        if (app == null) return;
        main.removeCallbacks(step);
        stopBlinking();
        if (awake != null && awake.isHeld()) awake.release();
        awake = null;
        PendingIntent alarm = ToggleReceiver.autoOffIntent(app);
        AlarmManager am = app.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(alarm);
        app = null;
    }

    /** The alarm: off now if the timer could not do it. Ignored if the light is none of ours. */
    static void alarm() {
        if (app == null) return;
        main.removeCallbacks(step);
        step();
    }

    private static void waitForNext() {
        long on = SystemClock.elapsedRealtime() - onSince;
        due = OffPlan.next(on);
        main.postDelayed(step, Math.max(0, due - on));
    }

    private static void step() {
        if (Torch.busy()) { // a tap is just being handled; it may end this
            main.postDelayed(step, 100);
            return;
        }
        switch (OffPlan.at(due, SystemClock.elapsedRealtime() - onSince)) {
            case OFF:
                Torch.switchTo(app, false, () -> { });
                return;
            case BLINK:
                halves = 2 * BLINKS;
                dark = false;
                blink();
                break;
            case VIBRATE:
                vibrate();
                break;
            default:
                break;
        }
        if (app != null) waitForNext();
    }

    private static void blink() {
        if (halves == 0) return; // the last one was lit for its time
        dark = !dark;
        halves--;
        if (!Torch.flash(app, !dark)) { // the camera was taken; its callback ends the rest
            halves = 0;
            dark = false;
            return;
        }
        if (dark) vibrate();
        main.postDelayed(blink, BLINK_MS);
    }

    /** As an alarm: Android drops other vibrations of an app that is not on the screen. */
    private static void vibrate() {
        Vibrator v = app.getSystemService(Vibrator.class);
        if (v == null || !v.hasVibrator()) return;
        try {
            v.vibrate(VibrationEffect.createOneShot(VIBRATE_MS, VibrationEffect.DEFAULT_AMPLITUDE),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        } catch (RuntimeException e) {
            // the light still blinks
        }
    }

    /** Ends the blinking, wherever it is. True if the light was dark only because of it. */
    static boolean stopBlinking() {
        main.removeCallbacks(blink);
        boolean was = dark;
        halves = 0;
        dark = false;
        return was;
    }

    /** Whether the light is dark right now only for a blink, so still counts as on. */
    static boolean dark() {
        return dark;
    }
}
