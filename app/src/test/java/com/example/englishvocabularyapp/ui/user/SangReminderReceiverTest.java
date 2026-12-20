package com.example.englishvocabularyapp.ui.user;

import java.util.Calendar;
import java.util.TimeZone;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SangReminderReceiverTest {
    private static final TimeZone VIETNAM = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    @Test public void usesTodayBeforeTheChosenTime() {
        long now = date(VIETNAM, Calendar.DECEMBER, 20, 18, 55);
        assertEquals(date(VIETNAM, Calendar.DECEMBER, 20, 19, 0),
                SangReminderReceiver.nextReminderAt(now, VIETNAM, 19, 0));
    }

    @Test public void movesToTomorrowAfterTheTimeAndAcrossMonths() {
        long now = date(VIETNAM, Calendar.DECEMBER, 31, 19, 0);
        Calendar next = Calendar.getInstance(VIETNAM);
        next.setTimeInMillis(now);
        next.add(Calendar.DATE, 1);
        assertEquals(next.getTimeInMillis(), SangReminderReceiver.nextReminderAt(now, VIETNAM, 19, 0));
    }

    @Test public void keepsTheChosenLocalTimeAfterDaylightSavingStarts() {
        TimeZone zone = TimeZone.getTimeZone("America/New_York");
        long now = date(zone, Calendar.MARCH, 8, 18, 0);
        assertEquals(date(zone, Calendar.MARCH, 9, 2, 30),
                SangReminderReceiver.nextReminderAt(now, zone, 2, 30));
    }

    private static long date(TimeZone timeZone, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance(timeZone);
        calendar.clear();
        calendar.set(2026, month, day, hour, minute);
        return calendar.getTimeInMillis();
    }
}
