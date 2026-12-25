package com.yugen.calendar.yugen;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Minimal black event details screen with edit and delete actions. */
public class YugenEventDetailActivity extends Activity {
    public static final String EXTRA_EVENT_ID = "yugen_event_id";
    public static final String EXTRA_BEGIN = "yugen_begin";
    public static final String EXTRA_END = "yugen_end";

    private long mEventId;
    private YugenCalendar mEvent;
    private YugenProvider.CalendarInfo mCalendarInfo;
    private int mReminder;
    private LinearLayout mContent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        YugenTheme.applyWindow(this);
        mEventId = getIntent().getLongExtra(EXTRA_EVENT_ID, -1);
        buildShell();
        loadEvent();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mContent != null) loadEvent();
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(YugenTheme.BG);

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

        TextView label = new TextView(this);
        label.setText("EVENT");
        YugenTheme.styleText(label, 15f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        label.setLetterSpacing(0.1f);
        YugenTheme.addRedAccentBar(label);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        labelLp.leftMargin = YugenTheme.dp(this, 4f);
        header.addView(label, labelLp);

        YugenIconView edit = new YugenIconView(this);
        edit.setIcon(YugenIconView.Icon.EDIT);
        edit.setIconColor(YugenTheme.TEXT);
        edit.setPadding(YugenTheme.dp(this, 10f), YugenTheme.dp(this, 10f),
                YugenTheme.dp(this, 10f), YugenTheme.dp(this, 10f));
        edit.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            editEvent();
        });
        YugenTheme.applyPressAnimation(edit);
        header.addView(edit, new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 42f), YugenTheme.dp(this, 42f)));
        root.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        root.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        mContent = new LinearLayout(this);
        mContent.setOrientation(LinearLayout.VERTICAL);
        mContent.setPadding(YugenTheme.dp(this, 20f), YugenTheme.dp(this, 12f),
                YugenTheme.dp(this, 20f), YugenTheme.dp(this, 32f));
        scroll.addView(mContent, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void loadEvent() {
        mContent.removeAllViews();
        mEvent = YugenProvider.queryEvent(this, mEventId);
        if (mEvent == null) {
            TextView missing = new TextView(this);
            missing.setText("EVENT NOT FOUND");
            YugenTheme.styleText(missing, 14f, YugenTheme.SECONDARY, YugenTheme.dot(this));
            mContent.addView(missing);
            return;
        }
        mReminder = YugenProvider.queryReminderMinutes(this, mEventId);
        mCalendarInfo = null;
        List<YugenProvider.CalendarInfo> calendars = YugenProvider.queryCalendars(this);
        for (YugenProvider.CalendarInfo info : calendars) {
            if (info.id == mEvent.calendarId) {
                mCalendarInfo = info;
                break;
            }
        }

        // Category accent + calendar label
        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        View accent = new View(this);
        android.graphics.drawable.GradientDrawable accentBg =
                new android.graphics.drawable.GradientDrawable();
        accentBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        accentBg.setColor(mEvent.accentColor());
        accent.setBackground(accentBg);
        LinearLayout.LayoutParams accentLp = new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 8f), YugenTheme.dp(this, 8f));
        accentLp.rightMargin = YugenTheme.dp(this, 8f);
        meta.addView(accent, accentLp);
        TextView calendar = new TextView(this);
        String calName = mCalendarInfo == null ? (mEvent.calendarName.isEmpty()
                ? "CALENDAR" : mEvent.calendarName) : mCalendarInfo.label();
        calendar.setText(calName.toUpperCase(Locale.getDefault()));
        YugenTheme.styleText(calendar, 10f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        calendar.setLetterSpacing(0.08f);
        meta.addView(calendar);
        mContent.addView(meta);

        TextView title = new TextView(this);
        title.setText(mEvent.displayTitle());
        YugenTheme.styleText(title, 25f, YugenTheme.TEXT, YugenTheme.dot(this));
        title.setLineSpacing(YugenTheme.dp(this, 3f), 1f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = YugenTheme.dp(this, 12f);
        mContent.addView(title, titleLp);
        YugenTheme.animateIn(title, 0L);

        // When
        String whenText;
        if (mEvent.allDay) {
            Calendar s = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            s.setTimeInMillis(mEvent.begin);
            Calendar e = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            e.setTimeInMillis(Math.max(mEvent.begin, mEvent.end) - 86400000L);
            SimpleDateFormat fmt = new SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault());
            if (YugenTheme.dayKey(s) == YugenTheme.dayKey(e)) {
                whenText = fmt.format(s.getTime()) + "\nALL DAY";
            } else {
                whenText = fmt.format(s.getTime()) + " — " + fmt.format(e.getTime()) + "\nALL DAY";
            }
        } else {
            Calendar s = Calendar.getInstance();
            s.setTimeInMillis(mEvent.begin);
            Calendar e = Calendar.getInstance();
            e.setTimeInMillis(mEvent.end);
            SimpleDateFormat d = new SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault());
            SimpleDateFormat t = new SimpleDateFormat(
                    YugenTheme.use24Hour(this) ? "HH:mm" : "h:mm a", Locale.getDefault());
            if (YugenTheme.dayKey(s) == YugenTheme.dayKey(e)) {
                whenText = d.format(s.getTime()) + "\n"
                        + t.format(s.getTime()) + " — " + t.format(e.getTime());
            } else {
                whenText = d.format(s.getTime()) + " " + t.format(s.getTime())
                        + "\n— " + d.format(e.getTime()) + " " + t.format(e.getTime());
            }
        }
        addInfoBlock(YugenIconView.Icon.CLOCK, "WHEN", whenText);

        if (mEvent.location != null && !mEvent.location.trim().isEmpty()) {
            addInfoBlock(YugenIconView.Icon.LOCATION, "WHERE", mEvent.location.trim());
        }
        if (mEvent.description != null && !mEvent.description.trim().isEmpty()) {
            addInfoBlock(null, "NOTES", mEvent.description.trim());
        }
        if (mEvent.rrule != null && !mEvent.rrule.trim().isEmpty()) {
            addInfoBlock(YugenIconView.Icon.AGENDA, "REPEATS",
                    YugenTheme.rruleLabel(mEvent.rrule) + "\n" + mEvent.rrule);
        }
        if (mReminder >= 0) {
            String reminderText = mReminder == 0 ? "AT TIME OF EVENT"
                    : (mReminder % 1440 == 0 ? (mReminder / 1440) + " DAY BEFORE"
                    : (mReminder % 60 == 0 ? (mReminder / 60) + " HOUR BEFORE"
                    : mReminder + " MINUTES BEFORE"));
            addInfoBlock(YugenIconView.Icon.TODAY, "REMINDER", reminderText);
        }
        addInfoBlock(YugenIconView.Icon.CALENDAR, "CALENDAR",
                (mCalendarInfo == null ? calName : mCalendarInfo.label())
                        + (mCalendarInfo != null && mCalendarInfo.accountName != null
                        && !mCalendarInfo.accountName.isEmpty()
                        ? "\n" + mCalendarInfo.accountName : ""));

        // Action buttons
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, YugenTheme.dp(this, 28f), 0, 0);

        TextView edit = new TextView(this);
        edit.setText("EDIT");
        edit.setGravity(Gravity.CENTER);
        YugenTheme.styleText(edit, 12f, YugenTheme.TEXT, YugenTheme.dot(this));
        edit.setLetterSpacing(0.12f);
        edit.setPadding(0, YugenTheme.dp(this, 14f), 0, YugenTheme.dp(this, 14f));
        android.graphics.drawable.GradientDrawable editBg = new android.graphics.drawable.GradientDrawable();
        editBg.setColor(YugenTheme.SURFACE_RAISED);
        editBg.setStroke(YugenTheme.dp(this, 1f), YugenTheme.DIVIDER);
        editBg.setCornerRadius(YugenTheme.dp(this, 6f));
        edit.setBackground(editBg);
        edit.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            editEvent();
        });
        YugenTheme.applyPressAnimation(edit);
        LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        editLp.rightMargin = YugenTheme.dp(this, 6f);
        actions.addView(edit, editLp);

        TextView delete = new TextView(this);
        delete.setText("DELETE");
        delete.setGravity(Gravity.CENTER);
        YugenTheme.styleText(delete, 12f, YugenTheme.RED, YugenTheme.dot(this));
        delete.setLetterSpacing(0.12f);
        delete.setPadding(0, YugenTheme.dp(this, 14f), 0, YugenTheme.dp(this, 14f));
        android.graphics.drawable.GradientDrawable deleteBg = new android.graphics.drawable.GradientDrawable();
        deleteBg.setColor(YugenTheme.SURFACE_RAISED);
        deleteBg.setStroke(YugenTheme.dp(this, 1f), YugenTheme.DIVIDER);
        deleteBg.setCornerRadius(YugenTheme.dp(this, 6f));
        delete.setBackground(deleteBg);
        delete.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            confirmDelete();
        });
        YugenTheme.applyPressAnimation(delete);
        LinearLayout.LayoutParams deleteLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        deleteLp.leftMargin = YugenTheme.dp(this, 6f);
        actions.addView(delete, deleteLp);
        mContent.addView(actions, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        YugenTheme.animateIn(actions, 80L);
    }

    private void addInfoBlock(YugenIconView.Icon icon, String label, String text) {
        View divider = new View(this);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divLp.topMargin = YugenTheme.dp(this, 18f);
        mContent.addView(divider, divLp);

        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.HORIZONTAL);
        block.setPadding(0, YugenTheme.dp(this, 16f), 0, 0);
        if (icon != null) {
            YugenIconView iconView = new YugenIconView(this);
            iconView.setIcon(icon);
            iconView.setIconColor(YugenTheme.SECONDARY);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                    YugenTheme.dp(this, 18f), YugenTheme.dp(this, 18f));
            iconLp.rightMargin = YugenTheme.dp(this, 12f);
            iconLp.topMargin = YugenTheme.dp(this, 2f);
            block.addView(iconView, iconLp);
        }
        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        block.addView(textCol, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView labelView = new TextView(this);
        labelView.setText(label);
        YugenTheme.styleText(labelView, 9.5f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        labelView.setLetterSpacing(0.1f);
        textCol.addView(labelView);
        TextView valueView = new TextView(this);
        valueView.setText(text);
        YugenTheme.styleText(valueView, 14f, YugenTheme.TEXT, YugenTheme.body(this));
        valueView.setLineSpacing(YugenTheme.dp(this, 2f), 1f);
        valueView.setPadding(0, YugenTheme.dp(this, 5f), 0, 0);
        textCol.addView(valueView);
        mContent.addView(block, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        YugenTheme.animateIn(block, 40L);
    }

    private void editEvent() {
        Intent intent = new Intent(this, YugenEventEditorActivity.class);
        intent.putExtra(YugenEventEditorActivity.EXTRA_EVENT_ID, mEventId);
        startActivity(intent);
    }

    private void confirmDelete() {
        YugenDialog.confirm(this, "DELETE EVENT", "Delete this event from your calendar?",
                "DELETE", "CANCEL", () -> {
                    YugenProvider.deleteEvent(this, mEventId);
                    finish();
                }, null, true);
    }
}
