package app.amirgever.patches.defit.extension;

import java.time.*;
import java.util.*;
import static app.amirgever.patches.defit.extension.Recurrence.*;

public class RecurrenceTest {
    private static long at(String date) {
        return LocalDateTime.parse(date).atZone(ZoneId.of("America/New_York")).toInstant().toEpochMilli();
    }
    public static void main(String[] args) {
        TimeZone zone = TimeZone.getTimeZone("America/New_York");
        int[] twice = spread(480,2);
        assert Arrays.equals(twice,new int[]{480,1200});
        assert next(at("2026-12-17T07:59"),127,twice,zone)==at("2026-12-17T08:00");
        assert next(at("2026-12-17T08:00"),127,twice,zone)==at("2026-12-17T20:00");
        assert next(at("2026-12-17T20:00"),127,twice,zone)==at("2026-12-18T08:00");
        assert next(at("2026-12-20T09:00"),64,new int[]{540},zone)==at("2026-12-27T09:00");
        assert next(at("2026-03-07T20:00"),127,twice,zone)==at("2026-03-08T08:00");
        assert next(at("2026-10-31T20:00"),127,twice,zone)==at("2026-11-01T08:00");
        assert next(at("2026-12-17T07:59"),127,twice,TimeZone.getTimeZone("UTC"))==at("2026-12-17T15:00");
        long period=360*MINUTE;
        assert advance(0,period,100)==100+period;
        assert advance(100,period,100+period*2)==100+period*3;
        assert advance(100,period,50)==100;
        assert next(at("2026-12-17T00:10"),127,spread(1200,12),zone)==at("2026-12-17T02:00");
        System.out.println("Calendar, DST, timezone and interval tests passed");
    }
}
