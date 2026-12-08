package com.example.lori.data.reminder;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

public class ReminderManagerTest {

    private static long at(int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(2026, Calendar.DECEMBER, 7, hour, minute, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    @Test
    public void beforeTheReminderHour_waitsUntilTodayAtThatHour() {
        assertEquals(TimeUnit.HOURS.toMillis(2), ReminderManager.millisUntilNext(20, at(18, 0)));
    }

    @Test
    public void afterTheReminderHour_waitsUntilTomorrow() {
        assertEquals(TimeUnit.HOURS.toMillis(22), ReminderManager.millisUntilNext(20, at(22, 0)));
    }

    @Test
    public void exactlyAtTheReminderHour_waitsAFullDay() {
        assertEquals(TimeUnit.HOURS.toMillis(24), ReminderManager.millisUntilNext(20, at(20, 0)));
    }
}
