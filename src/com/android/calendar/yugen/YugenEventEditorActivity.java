package com.yugen.calendar.yugen;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.view.ContextThemeWrapper;
import android.app.TimePickerDialog;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Events;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Minimal black Yugen event editor supporting create, edit, delete, recurrence and reminders. */
public class YugenEventEditorActivity extends Activity {
    public static final String EXTRA_EVENT_ID = "yugen_event_id";
    public static final String EXTRA_START = "yugen_event_start";

    private long mEventId = -1;
    private long mCalendarId = -1;
    private boolean mAllDay;
    private final Calendar mStart = Calendar.getInstance();
    private final Calendar mEnd = Calendar.getInstance();
    private String mRrule = "";
    private int mReminder = 10;
    private int mColor = YugenTheme.RED;

    private EditText mTitle;
    private EditText mLocation;
    private EditText mDescription;
    private TextView mStartDate;
    private TextView mStartTime;
    private TextView mEndDate;
    private TextView mEndTime;
    private TextView mAllDayView;
    private TextView mCalendarView;
    private TextView mRecurrenceView;
    private TextView mReminderView;
    private TextView mCategoryView;
    private TextView mHeaderTitle;

    private List<YugenProvider.CalendarInfo> mCalendars;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        YugenTheme.applyWindow(this);
        mEventId = getIntent().getLongExtra(EXTRA_EVENT_ID, -1);
        mReminder = YugenTheme.defaultReminderMinutes(this);
        if (!YugenTheme.notificationsEnabled(this) && mReminder >= 0) {
            mReminder = -1;
        }
        mCalendars = YugenProvider.queryCalendars(this);
        YugenProvider.CalendarInfo defaultCal = YugenProvider.defaultCalendar(this);
        if (defaultCal != null) mCalendarId = defaultCal.id;

        if (mEventId >= 0) {
            loadEvent();
        } else {
            long extraStart = getIntent().getLongExtra(EXTRA_START, System.currentTimeMillis());
            mStart.setTimeInMillis(extraStart);
            mStart.set(Calendar.SECOND, 0);
            mStart.set(Calendar.MILLISECOND, 0);
            mEnd.setTimeInMillis(mStart.getTimeInMillis()
                    + YugenTheme.defaultDurationMinutes(this) * 60000L);
            mAllDay = false;
            mRrule = "";
            mReminder = YugenTheme.defaultReminderMinutes(this);
            if (!YugenTheme.notificationsEnabled(this)) mReminder = -1;
        }

        buildUi();
        refreshValues();
    }

    private void loadEvent() {
        YugenCalendar event = YugenProvider.queryEvent(this, mEventId);
        if (event == null) {
            Toast.makeText(this, "Event not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        mCalendarId = event.calendarId;
        mAllDay = event.allDay;
        mRrule = event.rrule == null ? "" : event.rrule;
        mColor = event.color == 0 ? YugenTheme.RED : event.color;
        mReminder = YugenProvider.queryReminderMinutes(this, mEventId);

        if (mAllDay) {
            Calendar utcStart = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utcStart.setTimeInMillis(event.begin);
            setCalendarDate(mStart, utcStart.get(Calendar.YEAR),
                    utcStart.get(Calendar.MONTH), utcStart.get(Calendar.DAY_OF_MONTH));
            Calendar utcEnd = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utcEnd.setTimeInMillis(Math.max(event.begin, event.end) - 86400000L);
            setCalendarDate(mEnd, utcEnd.get(Calendar.YEAR),
                    utcEnd.get(Calendar.MONTH), utcEnd.get(Calendar.DAY_OF_MONTH));
        } else {
            mStart.setTimeInMillis(event.begin);
            mEnd.setTimeInMillis(event.end > event.begin ? event.end : event.begin + 3600000L);
        }
    }

    private void setCalendarDate(Calendar target, int year, int month, int day) {
        target.clear();
        target.set(year, month, day, 0, 0, 0);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(YugenTheme.BG);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(YugenTheme.dp(this, 14f), YugenTheme.dp(this, 10f),
                YugenTheme.dp(this, 16f), YugenTheme.dp(this, 10f));
        YugenIconView back = new YugenIconView(this);
        back.setIcon(YugenIconView.Icon.BACK);
        back.setIconColor(YugenTheme.TEXT);
        back.setPadding(YugenTheme.dp(this, 10f), YugenTheme.dp(this, 10f),
                YugenTheme.dp(this, 10f), YugenTheme.dp(this, 10f));
        back.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            finish();
        });
        header.addView(back, new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 42f), YugenTheme.dp(this, 42f)));

        mHeaderTitle = new TextView(this);
        mHeaderTitle.setText(mEventId >= 0 ? "EDIT EVENT" : "NEW EVENT");
        YugenTheme.styleText(mHeaderTitle, 17f, YugenTheme.TEXT, YugenTheme.dot(this));
        mHeaderTitle.setLetterSpacing(0.08f);
        YugenTheme.addRedAccentBar(mHeaderTitle);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = YugenTheme.dp(this, 4f);
        header.addView(mHeaderTitle, titleLp);

        TextView save = new TextView(this);
        save.setText("SAVE");
        YugenTheme.styleText(save, 12f, YugenTheme.TEXT, YugenTheme.dot(this));
        save.setLetterSpacing(0.1f);
        save.setPadding(YugenTheme.dp(this, 12f), YugenTheme.dp(this, 10f),
                YugenTheme.dp(this, 8f), YugenTheme.dp(this, 10f));
        save.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            saveEvent();
        });
        header.addView(save);
        root.addView(header);

        View headerDivider = new View(this);
        headerDivider.setBackgroundColor(YugenTheme.DIVIDER);
        root.addView(headerDivider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(YugenTheme.dp(this, 20f), YugenTheme.dp(this, 10f),
                YugenTheme.dp(this, 20f), YugenTheme.dp(this, 32f));
        scroll.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        mTitle = createInput("Event title", true);
        addField(content, "TITLE", mTitle);

        mLocation = createInput("Location", false);
        addField(content, "LOCATION", mLocation);

        mDescription = createInput("Description", false);
        mDescription.setSingleLine(false);
        mDescription.setMinLines(2);
        mDescription.setGravity(Gravity.TOP);
        addField(content, "DESCRIPTION", mDescription);

        mAllDayView = createValue("OFF");
        addRow(content, "ALL DAY", mAllDayView, v -> {
            mAllDay = !mAllDay;
            refreshValues();
        });

        mStartDate = createValue("");
        addRow(content, "STARTS", mStartDate, v -> pickDate(mStart, true));
        mStartTime = createValue("");
        addRow(content, "START TIME", mStartTime, v -> pickTime(mStart, true));
        mEndDate = createValue("");
        addRow(content, "ENDS", mEndDate, v -> pickDate(mEnd, false));
        mEndTime = createValue("");
        addRow(content, "END TIME", mEndTime, v -> pickTime(mEnd, false));

        mCalendarView = createValue("");
        addRow(content, "CALENDAR", mCalendarView, v -> pickCalendar());

        mRecurrenceView = createValue("");
        addRow(content, "REPEATS", mRecurrenceView, v -> pickRecurrence());

        mReminderView = createValue("");
        addRow(content, "REMINDER", mReminderView, v -> pickReminder());

        mCategoryView = createValue("");
        addRow(content, "CATEGORY", mCategoryView, v -> pickCategory());

        if (mEventId >= 0) {
            TextView delete = new TextView(this);
            delete.setText("DELETE EVENT");
            YugenTheme.styleText(delete, 11.5f, YugenTheme.RED, YugenTheme.dot(this));
            delete.setLetterSpacing(0.08f);
            delete.setGravity(Gravity.CENTER);
            delete.setPadding(0, YugenTheme.dp(this, 24f), 0, YugenTheme.dp(this, 12f));
            delete.setOnClickListener(v -> {
                YugenTheme.haptic(v);
                confirmDelete();
            });
            content.addView(delete, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        YugenTheme.animateIn(content, 30L);
    }

    private EditText createInput(String hint, boolean dot) {
        EditText input = new EditText(this);
        input.setBackground(null);
        input.setHint(hint);
        input.setHintTextColor(YugenTheme.TERTIARY);
        input.setTextColor(YugenTheme.TEXT);
        input.setTypeface(dot ? YugenTheme.dot(this) : YugenTheme.body(this));
        input.setTextSize(dot ? 17f : 14f);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | (dot ? InputType.TYPE_TEXT_FLAG_CAP_SENTENCES : InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        input.setPadding(0, YugenTheme.dp(this, 8f), 0, YugenTheme.dp(this, 8f));
        return input;
    }

    private void addField(LinearLayout parent, String label, EditText input) {
        addLabel(parent, label);
        parent.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        addDivider(parent);
    }

    private TextView createValue(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        YugenTheme.styleText(view, 12f, YugenTheme.TEXT, YugenTheme.dot(this));
        view.setGravity(Gravity.END);
        return view;
    }

    private void addRow(LinearLayout parent, String label, TextView value,
            View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, YugenTheme.dp(this, 15f), 0, YugenTheme.dp(this, 15f));
        row.setClickable(true);
        row.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            click.onClick(v);
        });
        YugenTheme.applyPressAnimation(row);
        TextView labelView = new TextView(this);
        labelView.setText(label);
        YugenTheme.styleText(labelView, 10f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        labelView.setLetterSpacing(0.1f);
        row.addView(labelView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(value);
        parent.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        addDivider(parent);
    }

    private void addLabel(LinearLayout parent, String text) {
        TextView label = new TextView(this);
        label.setText(text);
        YugenTheme.styleText(label, 10f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        label.setLetterSpacing(0.1f);
        YugenTheme.addRedAccentBar(label);
        label.setPadding(0, YugenTheme.dp(this, 16f), 0, YugenTheme.dp(this, 2f));
        parent.addView(label);
    }

    private void addDivider(LinearLayout parent) {
        View divider = new View(this);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        parent.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
    }

    private void refreshValues() {
        SimpleDateFormat dateFmt = new SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault());
        mAllDayView.setText(mAllDay ? "ON" : "OFF");
        mStartDate.setText(dateFmt.format(mStart.getTime()));
        mEndDate.setText(dateFmt.format(mEnd.getTime()));
        mStartTime.setText(YugenTheme.formatTime(this, mStart.getTimeInMillis(), false));
        mEndTime.setText(YugenTheme.formatTime(this, mEnd.getTimeInMillis(), false));
        mStartTime.setVisibility(mAllDay ? View.GONE : View.VISIBLE);
        mEndTime.setVisibility(mAllDay ? View.GONE : View.VISIBLE);
        mStartTime.setAlpha(mAllDay ? 0f : 1f);
        mEndTime.setAlpha(mAllDay ? 0f : 1f);

        YugenProvider.CalendarInfo selected = null;
        if (mCalendars != null) {
            for (YugenProvider.CalendarInfo info : mCalendars) {
                if (info.id == mCalendarId) {
                    selected = info;
                    break;
                }
            }
        }
        if (selected == null && mCalendars != null && !mCalendars.isEmpty()) {
            selected = mCalendars.get(0);
            mCalendarId = selected.id;
        }
        mCalendarView.setText(selected == null ? "DEFAULT" : selected.label());
        mRecurrenceView.setText(YugenTheme.rruleLabel(mRrule));
        mReminderView.setText(reminderLabel(mReminder));
        mCategoryView.setText(categoryLabel(mColor));
    }

    private String reminderLabel(int value) {
        if (value < 0) return "NONE";
        if (value == 0) return "AT TIME";
        if (value % 1440 == 0) return (value / 1440) + " DAY BEFORE";
        if (value % 60 == 0) return (value / 60) + " HOUR BEFORE";
        return value + " MIN BEFORE";
    }

    private String categoryLabel(int color) {
        if (color == YugenTheme.TEXT) return "WHITE";
        if (color == YugenTheme.SECONDARY) return "GRAY";
        return "RED";
    }

    private void pickDate(Calendar target, boolean start) {
        Context themed = new ContextThemeWrapper(this, com.yugen.calendar.R.style.YugenCalendarDialogTheme);
        new DatePickerDialog(themed, (view, year, month, dayOfMonth) -> {
            int hour = target.get(Calendar.HOUR_OF_DAY);
            int minute = target.get(Calendar.MINUTE);
            target.clear();
            target.set(year, month, dayOfMonth, hour, minute, 0);
            if (start && mEnd.getTimeInMillis() <= target.getTimeInMillis()) {
                mEnd.setTimeInMillis(target.getTimeInMillis() + 3600000L);
            }
            refreshValues();
        }, target.get(Calendar.YEAR), target.get(Calendar.MONTH),
                target.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void pickTime(Calendar target, boolean start) {
        boolean use24 = YugenTheme.use24Hour(this);
        Context themed = new ContextThemeWrapper(this, com.yugen.calendar.R.style.YugenCalendarDialogTheme);
        new TimePickerDialog(themed, (view, hourOfDay, minute) -> {
            target.set(Calendar.HOUR_OF_DAY, hourOfDay);
            target.set(Calendar.MINUTE, minute);
            target.set(Calendar.SECOND, 0);
            if (start && mEnd.getTimeInMillis() <= target.getTimeInMillis()) {
                mEnd.setTimeInMillis(target.getTimeInMillis() + 3600000L);
            }
            refreshValues();
        }, target.get(Calendar.HOUR_OF_DAY), target.get(Calendar.MINUTE), use24).show();
    }

    private void pickCalendar() {
        if (mCalendars == null || mCalendars.isEmpty()) {
            Toast.makeText(this, "No calendars available", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[mCalendars.size()];
        int checked = 0;
        for (int i = 0; i < mCalendars.size(); i++) {
            labels[i] = mCalendars.get(i).label();
            if (mCalendars.get(i).id == mCalendarId) checked = i;
        }
        YugenDialog.choice(this, "CALENDAR", labels, checked, which -> {
            mCalendarId = mCalendars.get(which).id;
            YugenProvider.CalendarInfo info = mCalendars.get(which);
            YugenTheme.prefs(this).edit()
                    .putLong(YugenTheme.PREF_CALENDAR_ID, info.id)
                    .putString(YugenTheme.PREF_LEGACY_DEFAULT_CALENDAR,
                            info.ownerAccount != null && !info.ownerAccount.isEmpty()
                                    ? info.ownerAccount : info.accountName)
                    .apply();
            refreshValues();
        });
    }

    private void pickRecurrence() {
        final String[] labels = new String[] { "NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY",
                "CUSTOM RULE…" };
        int checked = 0;
        String upper = mRrule == null ? "" : mRrule.toUpperCase(Locale.US);
        if (upper.contains("FREQ=DAILY")) checked = 1;
        else if (upper.contains("FREQ=WEEKLY")) checked = 2;
        else if (upper.contains("FREQ=MONTHLY")) checked = 3;
        else if (upper.contains("FREQ=YEARLY")) checked = 4;
        else if (!mRrule.isEmpty()) checked = 5;
        YugenDialog.choice(this, "REPEATS", labels, checked, which -> {
            switch (which) {
                case 0: mRrule = ""; refreshValues(); break;
                case 1: mRrule = "FREQ=DAILY"; refreshValues(); break;
                case 2: mRrule = "FREQ=WEEKLY"; refreshValues(); break;
                case 3: mRrule = "FREQ=MONTHLY"; refreshValues(); break;
                case 4: mRrule = "FREQ=YEARLY"; refreshValues(); break;
                default: showCustomRrule(); break;
            }
        });
    }

    private void showCustomRrule() {
        YugenDialog.input(this, "CUSTOM RECURRENCE RULE",
                "FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE", mRrule, value -> {
                    mRrule = value;
                    refreshValues();
                });
    }

    private void pickReminder() {
        final String[] labels = new String[] { "NONE", "AT TIME OF EVENT", "10 MINUTES BEFORE",
                "30 MINUTES BEFORE", "1 HOUR BEFORE", "1 DAY BEFORE" };
        final int[] values = new int[] { -1, 0, 10, 30, 60, 1440 };
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == mReminder) checked = i;
        }
        YugenDialog.choice(this, "REMINDER", labels, checked, which -> {
            mReminder = values[which];
            refreshValues();
        });
    }

    private void pickCategory() {
        final String[] labels = new String[] { "RED", "WHITE", "GRAY" };
        final int[] colors = new int[] { YugenTheme.RED, YugenTheme.TEXT, YugenTheme.SECONDARY };
        int checked = mColor == YugenTheme.TEXT ? 1 : (mColor == YugenTheme.SECONDARY ? 2 : 0);
        YugenDialog.choice(this, "CATEGORY COLOR", labels, checked, which -> {
            mColor = colors[which];
            refreshValues();
        });
    }

    private void confirmDelete() {
        YugenDialog.confirm(this, "DELETE EVENT", "Delete this event from your calendar?",
                "DELETE", "CANCEL", () -> {
                    YugenProvider.deleteEvent(this, mEventId);
                    setResult(RESULT_OK);
                    finish();
                }, null, true);
    }

    private void saveEvent() {
        String title = mTitle.getText().toString().trim();
        if (title.isEmpty()) title = "(No title)";
        String location = mLocation.getText().toString().trim();
        String description = mDescription.getText().toString().trim();

        if (mCalendarId < 0) {
            YugenProvider.CalendarInfo def = YugenProvider.defaultCalendar(this);
            if (def != null) mCalendarId = def.id;
        }
        if (mCalendarId < 0) {
            Toast.makeText(this, "Choose a calendar first", Toast.LENGTH_SHORT).show();
            return;
        }

        long begin;
        long end;
        if (mAllDay) {
            begin = YugenTheme.utcMidnightMillis(mStart.get(Calendar.YEAR),
                    mStart.get(Calendar.MONTH), mStart.get(Calendar.DAY_OF_MONTH));
            long endDay = YugenTheme.utcMidnightMillis(mEnd.get(Calendar.YEAR),
                    mEnd.get(Calendar.MONTH), mEnd.get(Calendar.DAY_OF_MONTH));
            if (endDay < begin) {
                Toast.makeText(this, "End date is before start date", Toast.LENGTH_SHORT).show();
                return;
            }
            end = endDay + 86400000L;
        } else {
            begin = mStart.getTimeInMillis();
            end = mEnd.getTimeInMillis();
            if (end <= begin) {
                Toast.makeText(this, "End time must be after start time", Toast.LENGTH_SHORT)
                        .show();
                return;
            }
        }

        ContentValues values = new ContentValues();
        values.put(Events.CALENDAR_ID, mCalendarId);
        values.put(Events.TITLE, title);
        values.put(Events.DESCRIPTION, description);
        values.put(Events.EVENT_LOCATION, location);
        values.put(Events.DTSTART, begin);
        values.put(Events.ALL_DAY, mAllDay ? 1 : 0);
        values.put(Events.EVENT_TIMEZONE,
                mAllDay ? TimeZone.getTimeZone("UTC").getID() : TimeZone.getDefault().getID());
        values.put(Events.EVENT_COLOR, mColor);
        values.put(Events.HAS_ALARM, mReminder >= 0 ? 1 : 0);

        boolean recurring = mRrule != null && !mRrule.trim().isEmpty();
        if (recurring) {
            values.put(Events.RRULE, mRrule.trim());
            values.putNull(Events.DTEND);
            if (mAllDay) {
                long days = Math.max(1, (end - begin) / 86400000L);
                values.put(Events.DURATION, "P" + days + "D");
            } else {
                long seconds = Math.max(1, (end - begin) / 1000L);
                values.put(Events.DURATION, "P" + seconds + "S");
            }
        } else {
            values.put(Events.DTEND, end);
            values.putNull(Events.RRULE);
            values.putNull(Events.DURATION);
        }

        boolean ok;
        if (mEventId >= 0) {
            ok = YugenProvider.updateEvent(this, mEventId, values, mReminder);
        } else {
            ok = YugenProvider.insertEvent(this, values, mReminder) >= 0;
        }
        if (!ok) {
            Toast.makeText(this, "Could not save event", Toast.LENGTH_SHORT).show();
            return;
        }
        YugenTheme.haptic(getWindow().getDecorView());
        setResult(RESULT_OK);
        finish();
    }
}
