package app.amirgever.patches.defit.extension;

import java.util.Calendar;
import java.util.TimeZone;

/** Monday is bit zero. Times are minutes after local midnight. */
final class Recurrence {
    static final long MINUTE = 60000L;
    static final int DAILY = 0, WEEKLY = 1, CUSTOM = 2;
    static final long[] UNITS = {MINUTE, 60 * MINUTE, 1440 * MINUTE, 10080 * MINUTE};

    static int[] spread(int first, int count) {
        int[] times = new int[count];
        for (int i = 0; i < count; i++) times[i] = (first + i * 1440 / count) % 1440;
        return times;
    }

    static long advance(long next, long period, long now) {
        if (period <= 0) throw new IllegalArgumentException("Missing interval");
        if (next == 0) return now + period;
        return next > now ? next : next + (1 + (now - next) / period) * period;
    }

    static long next(long now, int days, int[] times, TimeZone zone) {
        Calendar date = Calendar.getInstance(zone);
        date.setTimeInMillis(now);
        date.set(Calendar.HOUR_OF_DAY, 12);
        for (int offset = 0; offset <= 7; offset++, date.add(Calendar.DATE, 1)) {
            int day = (date.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            if ((days & (1 << day)) == 0) continue;
            long best = Long.MAX_VALUE;
            for (int minute : times) {
                Calendar slot = (Calendar) date.clone();
                slot.set(Calendar.HOUR_OF_DAY, minute / 60);
                slot.set(Calendar.MINUTE, minute % 60);
                slot.set(Calendar.SECOND, 0);
                slot.set(Calendar.MILLISECOND, 0);
                long at = slot.getTimeInMillis();
                if (at > now) best = Math.min(at, best);
            }
            if (best != Long.MAX_VALUE) return best;
        }
        throw new IllegalArgumentException("Select a day and time");
    }
}
