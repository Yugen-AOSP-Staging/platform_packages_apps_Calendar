package com.yugen.calendar.yugen;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Chronological agenda list grouped by date with minimal separators. */
public class YugenAgendaView extends ScrollView {
    public interface Listener {
        void onEventClick(YugenCalendar event);
    }

    private final LinearLayout mContainer;
    private Listener mListener;
    private String mEmptyText = "NOTHING SCHEDULED";

    public YugenAgendaView(Context context) {
        super(context);
        setBackgroundColor(YugenTheme.BG);
        setFillViewport(true);
        setVerticalScrollBarEnabled(false);
        mContainer = new LinearLayout(context);
        mContainer.setOrientation(LinearLayout.VERTICAL);
        mContainer.setBackgroundColor(YugenTheme.BG);
        mContainer.setPadding(0, 0, 0, YugenTheme.dp(context, 96f));
        addView(mContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    public void setEmptyText(String text) {
        mEmptyText = text == null ? "" : text;
    }

    public void setEvents(List<YugenCalendar> events) {
        mContainer.removeAllViews();
        if (events == null || events.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText(mEmptyText);
            empty.setGravity(Gravity.CENTER);
            YugenTheme.styleText(empty, 12f, YugenTheme.SECONDARY, YugenTheme.dot(getContext()));
            empty.setLetterSpacing(0.08f);
            int pad = YugenTheme.dp(getContext(), 36f);
            empty.setPadding(pad, pad, pad, pad);
            mContainer.addView(empty, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            return;
        }

        List<YugenCalendar> sorted = new ArrayList<>(events);
        Collections.sort(sorted, new Comparator<YugenCalendar>() {
            @Override
            public int compare(YugenCalendar a, YugenCalendar b) {
                int dayCompare = Integer.compare(a.startDayKey(), b.startDayKey());
                if (dayCompare != 0) return dayCompare;
                if (a.allDay != b.allDay) return a.allDay ? -1 : 1;
                return Long.compare(a.begin, b.begin);
            }
        });

        Map<Integer, List<YugenCalendar>> grouped = new LinkedHashMap<>();
        for (YugenCalendar event : sorted) {
            int key = event.startDayKey();
            List<YugenCalendar> group = grouped.get(key);
            if (group == null) {
                group = new ArrayList<>();
                grouped.put(key, group);
            }
            group.add(event);
        }

        int todayKey = YugenTheme.localDayKey(System.currentTimeMillis());
        Calendar tomorrow = YugenTheme.startOfDay(System.currentTimeMillis());
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        int tomorrowKey = YugenTheme.dayKey(tomorrow);

        int animationIndex = 0;
        for (Map.Entry<Integer, List<YugenCalendar>> entry : grouped.entrySet()) {
            int key = entry.getKey();
            addDayHeader(key, todayKey, tomorrowKey, animationIndex++);
            for (YugenCalendar event : entry.getValue()) {
                addEventRow(event, animationIndex++);
            }
        }
    }

    private void addDayHeader(int key, int todayKey, int tomorrowKey, int animationIndex) {
        Context context = getContext();
        String label;
        if (key == todayKey) {
            label = "TODAY";
        } else if (key == tomorrowKey) {
            label = "TOMORROW";
        } else {
            label = "";
        }
        int year = key / 10000;
        int month = (key / 100) % 100 - 1;
        int day = key % 100;
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month, day);
        String date = new java.text.SimpleDateFormat("EEE, d MMM", Locale.getDefault())
                .format(c.getTime()).toUpperCase(Locale.getDefault());
        String full = label.isEmpty() ? date : label + "  ·  " + date;

        TextView header = new TextView(context);
        header.setText(full);
        YugenTheme.styleText(header, 11f, YugenTheme.SECONDARY, YugenTheme.dot(context));
        header.setLetterSpacing(0.06f);
        YugenTheme.addRedAccentBar(header);
        header.setPadding(YugenTheme.dp(context, 18f), YugenTheme.dp(context, 18f),
                YugenTheme.dp(context, 18f), YugenTheme.dp(context, 8f));
        mContainer.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        YugenTheme.animateIn(header, Math.min(animationIndex, 8) * 28L);
    }

    private void addEventRow(YugenCalendar event, int animationIndex) {
        final Context context = getContext();
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(YugenTheme.dp(context, 18f), YugenTheme.dp(context, 10f),
                YugenTheme.dp(context, 18f), YugenTheme.dp(context, 12f));
        row.setBackground(makeRowBackground(context));
        row.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                YugenTheme.haptic(v);
                if (mListener != null) mListener.onEventClick(event);
            }
        });

        // Accent vertical line
        View accent = new View(context);
        GradientDrawable accentBg = new GradientDrawable();
        accentBg.setColor(event.accentColor());
        accentBg.setCornerRadius(YugenTheme.dp(context, 1.5f));
        accent.setBackground(accentBg);
        LinearLayout.LayoutParams accentLp = new LinearLayout.LayoutParams(
                YugenTheme.dp(context, 2.5f), LinearLayout.LayoutParams.MATCH_PARENT);
        accentLp.topMargin = YugenTheme.dp(context, 2f);
        accentLp.bottomMargin = YugenTheme.dp(context, 2f);
        accentLp.rightMargin = YugenTheme.dp(context, 12f);
        row.addView(accent, accentLp);

        // Time column
        LinearLayout timeCol = new LinearLayout(context);
        timeCol.setOrientation(LinearLayout.VERTICAL);
        timeCol.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams timeLp = new LinearLayout.LayoutParams(
                YugenTheme.dp(context, 68f), LinearLayout.LayoutParams.WRAP_CONTENT);
        row.addView(timeCol, timeLp);

        TextView timeView = new TextView(context);
        Typeface dot = YugenTheme.dot(context);
        if (event.allDay) {
            timeView.setText("ALL DAY");
            YugenTheme.styleText(timeView, 10.5f, YugenTheme.TEXT, dot);
        } else {
            timeView.setText(YugenTheme.formatTime(context, event.begin, false));
            YugenTheme.styleText(timeView, 11f, YugenTheme.TEXT, dot);
            TextView endView = new TextView(context);
            endView.setText(YugenTheme.formatTime(context, event.end, false));
            YugenTheme.styleText(endView, 9.5f, YugenTheme.SECONDARY, dot);
            endView.setPadding(0, YugenTheme.dp(context, 2f), 0, 0);
            timeCol.addView(endView);
        }
        timeCol.addView(timeView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        // ensure start appears first
        if (!event.allDay && timeCol.getChildCount() == 2) {
            View endChild = timeCol.getChildAt(0);
            timeCol.removeViewAt(0);
            timeCol.addView(endChild);
        }

        // Details column
        LinearLayout details = new LinearLayout(context);
        details.setOrientation(LinearLayout.VERTICAL);
        row.addView(details, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(context);
        title.setText(event.displayTitle());
        YugenTheme.styleText(title, 14.5f, YugenTheme.TEXT, dot);
        title.setMaxLines(2);
        details.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (event.location != null && !event.location.trim().isEmpty()) {
            TextView location = new TextView(context);
            location.setText(event.location);
            YugenTheme.styleText(location, 12f, YugenTheme.SECONDARY, YugenTheme.body(context));
            location.setPadding(0, YugenTheme.dp(context, 3f), 0, 0);
            location.setMaxLines(2);
            details.addView(location, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        } else if (event.description != null && !event.description.trim().isEmpty()) {
            TextView desc = new TextView(context);
            desc.setText(event.description);
            YugenTheme.styleText(desc, 12f, YugenTheme.SECONDARY, YugenTheme.body(context));
            desc.setPadding(0, YugenTheme.dp(context, 3f), 0, 0);
            desc.setMaxLines(2);
            details.addView(desc, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        mContainer.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        YugenTheme.animateIn(row, Math.min(animationIndex, 8) * 28L);
        YugenTheme.applyPressAnimation(row);
        addDivider();
    }

    public void addDivider() {
        Context context = getContext();
        View divider = new View(context);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = YugenTheme.dp(context, 18f);
        lp.rightMargin = YugenTheme.dp(context, 18f);
        mContainer.addView(divider, lp);
    }

    private GradientDrawable makeRowBackground(Context context) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(android.graphics.Color.TRANSPARENT);
        return bg;
    }
}
