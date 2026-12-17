package app.amirgever.patches.defit.extension;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.util.Log;
import android.widget.*;

import java.util.TimeZone;

public final class SyncSchedule extends BroadcastReceiver {
    private static final String START = "defit.start", STOP = "defit.stop";

    // Filled by ScheduledSyncPatch using DeFit's switch listener.
    public static void resetTimestamp(Context context, long timestamp) {}
    public static void dispatchSync(Context context) {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("defit_schedule", 0);
    }

    private static AlarmManager alarms(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 31 || alarms(c).canScheduleExactAlarms();
    }

    private static void alarm(Context c, String action, long when) {
        PendingIntent pi = PendingIntent.getBroadcast(c, 0,
            new Intent(c, SyncSchedule.class).setAction(action), PendingIntent.FLAG_IMMUTABLE);
        if (when == 0) alarms(c).cancel(pi);
        else if (Build.VERSION.SDK_INT >= 23)
            alarms(c).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        else alarms(c).setExact(AlarmManager.RTC_WAKEUP, when, pi);
    }

    private static String key(Context c) {
        return c.getString(c.getResources().getIdentifier("switch_sync", "string", c.getPackageName()));
    }

    private static boolean syncing(Context c) {
        return c.getSharedPreferences(c.getPackageName(), 0).getBoolean(key(c), false);
    }

    private static void sync(Context c, boolean on) {
        c.getSharedPreferences(c.getPackageName(), 0).edit().putBoolean(key(c), on).apply();
    }

    private static Intent service(Context c) {
        return new Intent().setClassName(c, "com.googlefit.tester.NotificationService");
    }

    static void finish(Context c) {
        end(c, "Completed");
    }

    static void end(Context c, String result) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean("active", false)) return;
        SharedPreferences.Editor e = p.edit().remove("active").remove("until").remove("runKm");
        if ("Completed".equals(result)) e.putLong("last", System.currentTimeMillis());
        e.putString("status", result).apply();
        alarm(c, STOP, 0);
        sync(c, false);
        c.stopService(service(c));
    }

    public static void manual(CompoundButton button, boolean checked) {
        if (!checked) end(button.getContext(), "Stopped");
    }

    static float target(Context c, float fallback) {
        SharedPreferences p = prefs(c);
        return p.getBoolean("active", false) ? p.getFloat("runKm", p.getFloat("km", 0)) : fallback;
    }

    static void checkTime(Context c) {
        long until = prefs(c).getLong("until", 0);
        if (until > 0 && System.currentTimeMillis() >= until) finish(c);
    }

    static int[] times(SharedPreferences p) {
        String[] parts = p.getString("times", "480").split(",");
        int[] result = new int[parts.length];
        for (int i = 0; i < parts.length; i++) result[i] = Integer.parseInt(parts[i]);
        return result;
    }

    // A legacy schedule already has a period and an absolute next alarm.
    static int mode(SharedPreferences p) {
        return p.getInt("mode", p.contains("period") ? Recurrence.CUSTOM : Recurrence.DAILY);
    }

    static boolean enabled(SharedPreferences p) {
        return p.getBoolean("enabled", p.getLong("next", 0) > 0);
    }

    static void schedule(Context c, boolean enable, boolean reset) {
        SharedPreferences p = prefs(c);
        long now = System.currentTimeMillis();
        long next = 0;
        if (enable) {
            if (mode(p) == Recurrence.CUSTOM) {
                next = Recurrence.advance(reset ? 0 : p.getLong("next", 0), p.getLong("period", 0), now);
            } else {
                next = Recurrence.next(now, mode(p) == Recurrence.DAILY ? 127 : p.getInt("days", 0),
                    times(p), TimeZone.getDefault());
            }
        }
        p.edit().putBoolean("enabled", enable).putLong("next", next).apply();
        if (next == 0 || allowed(c)) alarm(c, START, next);
    }

    static void start(Context c) {
        checkTime(c);
        SharedPreferences p = prefs(c);
        if (syncing(c) || p.getBoolean("active", false)) {
            p.edit().putString("status", "Skipped because a sync was already running").apply();
            return;
        }
        long duration = p.getLong("duration", 0);
        long until = duration == 0 ? 0 : System.currentTimeMillis() + duration;
        if (until > 0) alarm(c, STOP, until);
        c.getSharedPreferences("defit_patch_notification", 0).edit()
            .putFloat("session_distance_m", 0).apply();
        p.edit().putBoolean("active", true).putFloat("runKm", p.getFloat("km", 0))
            .putLong("until", until).remove("status").apply();
        try {
            sync(c, true);
            resetTimestamp(c, -1);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(service(c));
            else c.startService(service(c));
            dispatchSync(c);
        } catch (RuntimeException | LinkageError e) {
            end(c, "Could not start. Check sign-in and try manual sync.");
            Log.e("DeFit", "Sync failed", e);
        }
    }

    private static void restore(Context c) {
        SharedPreferences p = prefs(c);
        checkTime(c);
        if (!allowed(c)) {
            end(c, "Stopped because alarm access is off");
            return;
        }
        long until = p.getLong("until", 0);
        if (until > 0) alarm(c, STOP, until);
        if (enabled(p)) schedule(c, true, false);
    }

    @Override public void onReceive(Context c, Intent intent) {
        try {
            String action = intent.getAction();
            if (STOP.equals(action)) {
                checkTime(c);
            } else if (START.equals(action)) {
                SharedPreferences p = prefs(c);
                if (!enabled(p) || !allowed(c)) return;
                boolean due = p.getLong("next", 0) <= System.currentTimeMillis();
                schedule(c, true, false);
                if (due) start(c);
            } else {
                if (Intent.ACTION_BOOT_COMPLETED.equals(action)) end(c, "Interrupted by restart");
                restore(c);
            }
        } catch (RuntimeException | LinkageError e) {
            Log.e("DeFit", "Scheduled sync failed", e);
        }
    }

    public static void setup(Activity a) {
        try {
            restore(a);
            ScheduleUi.attach(a);
        } catch (RuntimeException e) {
            Log.e("DeFit", "Could not load sync settings", e);
        }
    }
}
