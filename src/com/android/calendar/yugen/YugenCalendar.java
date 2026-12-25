package com.yugen.calendar.yugen;

/** Lightweight calendar event model backed by CalendarContract.Instances. */
public class YugenCalendar {
    public long eventId;
    public long calendarId;
    public String title = "";
    public String description = "";
    public String location = "";
    public String calendarName = "";
    public String rrule = "";
    public String organizer = "";
    public long begin;
    public long end;
    public boolean allDay;
    public int color;
    public int calendarColor;

    public String displayTitle() {
        return (title == null || title.trim().isEmpty()) ? "(No title)" : title;
    }

    public int accentColor() {
        if (color != 0) return color;
        return YugenTheme.RED;
    }

    public int startDayKey() {
        return allDay ? YugenTheme.utcDayKey(begin) : YugenTheme.localDayKey(begin);
    }

    public int endDayKey() {
        long endValue = end > begin ? end - 1 : begin;
        return allDay ? YugenTheme.utcDayKey(endValue) : YugenTheme.localDayKey(endValue);
    }
}
