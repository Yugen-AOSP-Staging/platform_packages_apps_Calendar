package com.yugen.calendar.yugen;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import android.provider.CalendarContract.Instances;
import android.provider.CalendarContract.Reminders;

import java.util.ArrayList;
import java.util.List;

/** CalendarContract access layer used by the Yugen calendar UI. */
public final class YugenProvider {
    private YugenProvider() {}

    public static class CalendarInfo {
        public long id;
        public String displayName = "";
        public String accountName = "";
        public String ownerAccount = "";
        public String accountType = "";
        public int color;
        public boolean visible;
        public boolean primary;

        public String label() {
            if (displayName == null || displayName.isEmpty()) {
                return accountName == null ? "Calendar" : accountName;
            }
            if (accountName != null && !accountName.isEmpty()
                    && !displayName.equals(accountName)) {
                return displayName + " — " + accountName;
            }
            return displayName;
        }
    }

    public static List<YugenCalendar> queryInstances(Context context, long startMillis, long endMillis,
            String search) {
        List<YugenCalendar> result = new ArrayList<>();
        if (endMillis <= startMillis) return result;
        ContentResolver cr = context.getContentResolver();
        Uri uri = Instances.CONTENT_URI.buildUpon()
                .appendPath(String.valueOf(startMillis))
                .appendPath(String.valueOf(endMillis))
                .build();
        String[] projection = new String[] {
                Instances.EVENT_ID,
                Instances.CALENDAR_ID,
                Instances.TITLE,
                Instances.DESCRIPTION,
                Instances.EVENT_LOCATION,
                Instances.CALENDAR_DISPLAY_NAME,
                Instances.CALENDAR_COLOR,
                Instances.BEGIN,
                Instances.END,
                Instances.ALL_DAY
        };
        String selection = null;
        String[] args = null;
        if (search != null && !search.trim().isEmpty()) {
            String pattern = "%" + search.trim() + "%";
            selection = "(" + Instances.TITLE + " LIKE ? OR "
                    + Instances.DESCRIPTION + " LIKE ? OR "
                    + Instances.EVENT_LOCATION + " LIKE ?)";
            args = new String[] { pattern, pattern, pattern };
        }
        Cursor cursor = null;
        try {
            cursor = cr.query(uri, projection, selection, args,
                    Instances.BEGIN + " ASC");
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    YugenCalendar event = new YugenCalendar();
                    event.eventId = cursor.getLong(0);
                    event.calendarId = cursor.getLong(1);
                    event.title = safe(cursor, 2);
                    event.description = safe(cursor, 3);
                    event.location = safe(cursor, 4);
                    event.calendarName = safe(cursor, 5);
                    event.calendarColor = cursor.isNull(6) ? YugenTheme.RED : cursor.getInt(6);
                    event.color = YugenTheme.RED;
                    event.begin = cursor.getLong(7);
                    event.end = cursor.getLong(8);
                    event.allDay = cursor.getInt(9) != 0;
                    result.add(event);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return result;
    }

    private static String safe(Cursor cursor, int index) {
        if (cursor.isNull(index)) return "";
        String value = cursor.getString(index);
        return value == null ? "" : value;
    }

    public static List<CalendarInfo> queryCalendars(Context context) {
        List<CalendarInfo> result = new ArrayList<>();
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    Calendars.CONTENT_URI,
                    new String[] {
                            Calendars._ID,
                            Calendars.CALENDAR_DISPLAY_NAME,
                            Calendars.ACCOUNT_NAME,
                            Calendars.OWNER_ACCOUNT,
                            Calendars.ACCOUNT_TYPE,
                            Calendars.CALENDAR_COLOR,
                            Calendars.VISIBLE,
                            Calendars.IS_PRIMARY
                    },
                    null, null,
                    Calendars.ACCOUNT_NAME + " ASC, " + Calendars.CALENDAR_DISPLAY_NAME + " ASC");
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    CalendarInfo info = new CalendarInfo();
                    info.id = cursor.getLong(0);
                    info.displayName = safe(cursor, 1);
                    info.accountName = safe(cursor, 2);
                    info.ownerAccount = safe(cursor, 3);
                    info.accountType = safe(cursor, 4);
                    info.color = cursor.isNull(5) ? YugenTheme.RED : cursor.getInt(5);
                    info.visible = cursor.getInt(6) != 0;
                    info.primary = !cursor.isNull(7) && cursor.getInt(7) != 0;
                    result.add(info);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return result;
    }

    public static CalendarInfo defaultCalendar(Context context) {
        List<CalendarInfo> calendars = queryCalendars(context);
        long preferredId = YugenTheme.defaultCalendarId(context);
        if (preferredId >= 0) {
            for (CalendarInfo info : calendars) {
                if (info.id == preferredId) return info;
            }
        }
        for (CalendarInfo info : calendars) {
            if (info.visible && info.primary) return info;
        }
        for (CalendarInfo info : calendars) {
            if (info.visible && info.ownerAccount != null
                    && info.ownerAccount.equals(info.accountName)) {
                return info;
            }
        }
        for (CalendarInfo info : calendars) {
            if (info.visible) return info;
        }
        return calendars.isEmpty() ? null : calendars.get(0);
    }

    public static long insertEvent(Context context, ContentValues values, int reminderMinutes) {
        Uri uri = context.getContentResolver().insert(Events.CONTENT_URI, values);
        if (uri == null) return -1;
        long id = ContentUris.parseId(uri);
        replaceReminder(context, id, reminderMinutes);
        return id;
    }

    public static boolean updateEvent(Context context, long eventId, ContentValues values,
            int reminderMinutes) {
        Uri uri = ContentUris.withAppendedId(Events.CONTENT_URI, eventId);
        int count = context.getContentResolver().update(uri, values, null, null);
        replaceReminder(context, eventId, reminderMinutes);
        return count > 0;
    }

    public static void replaceReminder(Context context, long eventId, int minutes) {
        ContentResolver cr = context.getContentResolver();
        try {
            cr.delete(Reminders.CONTENT_URI,
                    Reminders.EVENT_ID + " = ?", new String[] { String.valueOf(eventId) });
            if (minutes >= 0) {
                ContentValues reminder = new ContentValues();
                reminder.put(Reminders.EVENT_ID, eventId);
                reminder.put(Reminders.MINUTES, minutes);
                reminder.put(Reminders.METHOD, Reminders.METHOD_ALERT);
                cr.insert(Reminders.CONTENT_URI, reminder);
            }
        } catch (Exception ignored) {
        }
    }

    public static int queryReminderMinutes(Context context, long eventId) {
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(Reminders.CONTENT_URI,
                    new String[] { Reminders.MINUTES },
                    Reminders.EVENT_ID + " = ?", new String[] { String.valueOf(eventId) },
                    Reminders.MINUTES + " ASC");
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return -1;
    }

    public static YugenCalendar queryEvent(Context context, long eventId) {
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    ContentUris.withAppendedId(Events.CONTENT_URI, eventId),
                    new String[] {
                            Events._ID,
                            Events.CALENDAR_ID,
                            Events.TITLE,
                            Events.DESCRIPTION,
                            Events.EVENT_LOCATION,
                            Events.DTSTART,
                            Events.DTEND,
                            Events.DURATION,
                            Events.ALL_DAY,
                            Events.RRULE,
                            Events.ORGANIZER,
                            Events.EVENT_COLOR,
                            Events.EVENT_TIMEZONE
                    },
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                YugenCalendar event = new YugenCalendar();
                event.eventId = cursor.getLong(0);
                event.calendarId = cursor.getLong(1);
                event.title = safe(cursor, 2);
                event.description = safe(cursor, 3);
                event.location = safe(cursor, 4);
                event.begin = cursor.isNull(5) ? 0 : cursor.getLong(5);
                event.end = cursor.isNull(6) ? 0 : cursor.getLong(6);
                event.allDay = cursor.getInt(8) != 0;
                event.rrule = safe(cursor, 9);
                event.organizer = safe(cursor, 10);
                event.color = cursor.isNull(11) ? YugenTheme.RED : cursor.getInt(11);
                if (event.end <= event.begin && event.begin > 0) {
                    long duration = parseDuration(cursor.isNull(7) ? null : cursor.getString(7));
                    event.end = event.begin + (duration > 0 ? duration : 3600000L);
                }
                return event;
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return null;
    }

    private static long parseDuration(String duration) {
        if (duration == null || duration.length() < 2) return 0;
        try {
            char unit = duration.charAt(duration.length() - 1);
            String number = duration.substring(1, duration.length() - 1);
            long value = Long.parseLong(number);
            if (unit == 'D' || unit == 'W') return value * 86400000L;
            if (unit == 'H') return value * 3600000L;
            if (unit == 'M') return value * 60000L;
            if (unit == 'S') return value * 1000L;
        } catch (Exception ignored) {
        }
        return 0;
    }

    public static void deleteEvent(Context context, long eventId) {
        try {
            context.getContentResolver().delete(
                    ContentUris.withAppendedId(Events.CONTENT_URI, eventId), null, null);
        } catch (Exception ignored) {
        }
    }
}
