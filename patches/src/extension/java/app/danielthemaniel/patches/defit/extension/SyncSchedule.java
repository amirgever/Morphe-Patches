package app.danielthemaniel.patches.defit.extension;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.widget.*;

import java.util.Date;

public final class SyncSchedule extends BroadcastReceiver {
    private static final long HOUR = 3600000L;
    private static final String START = "defit.start", STOP = "defit.stop";

    // Filled by ScheduledSyncPatch using DeFit's switch listener.
    public static void resetTimestamp(Context context, long timestamp) {}
    public static void dispatchSync(Context context) {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("defit_schedule", 0);
    }

    private static AlarmManager alarms(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    private static boolean allowed(Context c) {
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
        if (!prefs(c).getBoolean("active", false)) return;
        prefs(c).edit().remove("active").remove("until").apply();
        alarm(c, STOP, 0);
        sync(c, false);
        c.stopService(service(c));
    }

    public static void manual(CompoundButton button, boolean checked) {
        if (!checked) finish(button.getContext());
    }

    static float target(Context c, float fallback) {
        SharedPreferences p = prefs(c);
        return p.getBoolean("active", false) ? p.getFloat("km", 0) : fallback;
    }

    static void checkTime(Context c) {
        long until = prefs(c).getLong("until", 0);
        if (until > 0 && System.currentTimeMillis() >= until) finish(c);
    }

    @Override public void onReceive(Context c, Intent intent) {
        try {
            SharedPreferences p = prefs(c);
            long now = System.currentTimeMillis();
            if (STOP.equals(intent.getAction())) {
                checkTime(c);
                return;
            }
            long next = p.getLong("next", 0);
            if (next == 0) return;
            if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) finish(c);
            if (!allowed(c)) return;
            if (next > now) {
                alarm(c, START, next);
                return;
            }
            long period = p.getLong("period", 0);
            next += ((now - next) / period + 1) * period;
            alarm(c, START, next);
            p.edit().putLong("next", next).apply();
            checkTime(c);
            if (syncing(c)) return;

            long duration = p.getLong("duration", 0);
            long until = duration == 0 ? 0 : now + duration;
            if (until > 0) alarm(c, STOP, until);
            c.getSharedPreferences("defit_patch_notification", 0).edit()
                .putFloat("session_distance_m", 0).apply();
            p.edit().putBoolean("active", true).putLong("until", until).apply();
            try {
                sync(c, true);
                resetTimestamp(c, -1);
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(service(c));
                else c.startService(service(c));
                dispatchSync(c);
            } catch (RuntimeException | LinkageError e) {
                finish(c);
                throw e;
            }
        } catch (RuntimeException | LinkageError e) {
            Log.e("DeFit", "Scheduled sync failed", e);
        }
    }

    public static void setup(Activity a) {
        TextView label = a.findViewById(a.getResources().getIdentifier(
            "defit_autostop_label", "id", a.getPackageName()));
        if (label == null) return;
        label.setText("Schedule…   |   Stop (km)");
        float offset = -10 * a.getResources().getDisplayMetrics().density;
        label.setTranslationY(offset);
        android.view.View field = a.findViewById(a.getResources().getIdentifier(
            "defit_autostop_km", "id", a.getPackageName()));
        if (field != null) field.setTranslationY(offset);
        label.setOnClickListener(v -> dialog(a));
        SharedPreferences p = prefs(a);
        long next = p.getLong("next", 0);
        if (next == 0) return;
        checkTime(a);
        if (!allowed(a)) {
            finish(a);
            label.setText("Paused…   |   Stop (km)");
        } else {
            alarm(a, START, next);
            long until = p.getLong("until", 0);
            if (until > 0) alarm(a, STOP, until);
        }
    }

    private static EditText number(LinearLayout box, String hint, String value) {
        EditText field = new EditText(box.getContext());
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        field.setText(value);
        box.addView(field);
        return field;
    }

    private static Spinner units(LinearLayout box, String first, String second, int selection) {
        Spinner spinner = new Spinner(box.getContext());
        spinner.setAdapter(new ArrayAdapter<>(box.getContext(),
            android.R.layout.simple_spinner_dropdown_item, new String[]{first, second}));
        spinner.setSelection(selection);
        box.addView(spinner);
        return spinner;
    }

    private static double value(EditText field) {
        try {
            return Double.parseDouble(field.getText().toString().replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void dialog(Activity a) {
        SharedPreferences p = prefs(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * a.getResources().getDisplayMetrics().density);
        box.setPadding(pad, 0, pad, 0);
        TextView status = new TextView(a);
        long next = p.getLong("next", 0);
        status.setText((next == 0 ? "Off" : "Next: " + new Date(next)) +
            "\nFirst start is one interval after saving. Active syncs are skipped.");
        box.addView(status);
        EditText interval = number(box, "Repeat every", p.getString("interval", "1"));
        Spinner every = units(box, "Hours between starts", "Days between starts", p.getInt("every", 1));
        EditText limit = number(box, "Session limit", p.getString("limit", "1"));
        Spinner stop = units(box, "Stop after hours", "Stop after km", p.getInt("stop", 0));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        AlertDialog d = new AlertDialog.Builder(a).setTitle("Scheduled sync").setView(scroll)
            .setPositiveButton("Save", null).setNegativeButton("Cancel", null)
            .setNeutralButton("Disable", (dialog, which) -> {
                finish(a);
                prefs(a).edit().remove("next").apply();
                alarm(a, START, 0);
                setup(a);
            }).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            long period = Math.round(value(interval) * HOUR * (every.getSelectedItemPosition() == 0 ? 1 : 24));
            boolean distance = stop.getSelectedItemPosition() == 1;
            double amount = value(limit);
            long duration = distance ? 0 : Math.round(amount * HOUR);
            if (period < HOUR / 4 || period > 365 * 24 * HOUR) {
                interval.setError("Choose 15 minutes to 365 days");
                return;
            }
            if (distance ? !(amount >= 0.001 && amount <= 99999) : duration < 60000 || duration >= period) {
                limit.setError(distance ? "Enter 0.001–99999 km" : "Choose at least 1 minute, shorter than the interval");
                return;
            }
            if (!allowed(a)) {
                status.setText("Allow alarms & reminders, then return and tap Save again.");
                Intent settings = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + a.getPackageName()));
                try { a.startActivity(settings); } catch (ActivityNotFoundException ignored) {}
                return;
            }
            long first = System.currentTimeMillis() + period;
            finish(a);
            alarm(a, START, first);
            p.edit().putLong("next", first).putLong("period", period)
                .putLong("duration", duration).putFloat("km", distance ? (float) amount : 0)
                .putString("interval", interval.getText().toString()).putInt("every", every.getSelectedItemPosition())
                .putString("limit", limit.getText().toString()).putInt("stop", stop.getSelectedItemPosition()).apply();
            Toast.makeText(a, "Next sync: " + new Date(first), Toast.LENGTH_LONG).show();
            d.dismiss();
            setup(a);
        });
    }
}
