package app.amirgever.patches.defit.extension;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;

public class Probe extends Activity {
    private void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
        Log.i("DFTest", message + " passed");
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences p = SyncSchedule.prefs(this);
        SharedPreferences app = getSharedPreferences(getPackageName(), 0);
        app.edit().clear().apply();
        Handler h = new Handler(getMainLooper());
        SyncSchedule receiver = new SyncSchedule();
        Runnable start = () -> receiver.onReceive(this, new Intent("defit.start"));
        long first = System.currentTimeMillis() + 7000;
        p.edit().clear().putLong("next", first).putLong("period", 3600000)
            .putLong("duration", 5500).apply();
        receiver.onReceive(this, new Intent(Intent.ACTION_BOOT_COMPLETED));
        require(SyncSchedule.mode(p) == Recurrence.CUSTOM && p.getLong("next", 0) == first,
            "Restore legacy interval after boot");
        h.postDelayed(() -> {
            require(app.getBoolean("sync", false) && p.getLong("next", 0) == first + 3600000,
                "Alarm start and next start");
        }, 9000);
        h.postDelayed(() -> {
            require(!app.getBoolean("sync", false) && p.contains("last"), "Timer stop");
            app.edit().putBoolean("sync", true).apply();
            p.edit().putLong("next", 1).putLong("duration", 0).putFloat("km", 10).apply();
            start.run();
            require(!p.getBoolean("active", false) && p.getString("status", "").contains("Skipped"),
                "Manual sync overlap");
            app.edit().putBoolean("sync", false).apply();
            long next = p.getLong("next", 0);
            SyncSchedule.start(this);
            require(next == p.getLong("next", 0), "Extra sync preserves next alarm");
        }, 15500);
        h.postDelayed(() -> {
            SharedPreferences m = getSharedPreferences("defit_patch_notification", 0);
            m.edit().putFloat("session_distance_m", 9999).putFloat("autostop_km", 1).apply();
            DefitAutoStop.enforce(this);
            require(app.getBoolean("sync", false), "Independent manual target");
            m.edit().putFloat("session_distance_m", 10000).apply();
            DefitAutoStop.enforce(this);
            require(!app.getBoolean("sync", false) && !p.getBoolean("active", false), "10 km stop");
            SyncSchedule.schedule(this, false, true);
            receiver.onReceive(this, new Intent(Intent.ACTION_BOOT_COMPLETED));
            require(!SyncSchedule.enabled(p) && p.getFloat("km", 0) == 10, "Pause through boot");
            SyncSchedule.schedule(this, true, true);
            require(p.getLong("next", 0) > System.currentTimeMillis(), "Resume");
            SyncSchedule.schedule(this, false, true);
        }, 17500);
    }
}
