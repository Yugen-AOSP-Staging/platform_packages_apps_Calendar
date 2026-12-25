package com.yugen.calendar.yugen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Weekly timeline with hourly grid, event blocks and current-time indicator. */
public class YugenWeekView extends View {
    public interface Listener {
        void onEventClick(YugenCalendar event);
        void onSlotClick(long dayStartMillis, int hour, int minute);
    }

    private static class HitRect {
        RectF rect;
        YugenCalendar event;
    }

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<YugenCalendar> mEvents = new ArrayList<>();
    private final List<HitRect> mHits = new ArrayList<>();

    private Calendar mWeekStart = Calendar.getInstance();
    private int mWeekStartDay = Calendar.MONDAY;
    private int mHourHeight;
    private int mLabelWidth;
    private int mAllDayHeight;
    private boolean mHasAllDay;
    private Listener mListener;

    public YugenWeekView(Context context) {
        this(context, null);
    }

    public YugenWeekView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBackgroundColor(YugenTheme.BG);
        mPaint.setAntiAlias(true);
        setClickable(true);
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    public void setWeekData(Calendar selectedDate, int weekStartDay, List<YugenCalendar> events) {
        mWeekStartDay = weekStartDay;
        mWeekStart = YugenTheme.startOfDay(selectedDate);
        while (mWeekStart.get(Calendar.DAY_OF_WEEK) != weekStartDay) {
            mWeekStart.add(Calendar.DAY_OF_MONTH, -1);
        }
        mEvents.clear();
        if (events != null) {
            mEvents.addAll(events);
        }
        mHasAllDay = false;
        for (YugenCalendar e : mEvents) {
            if (e.allDay) {
                mHasAllDay = true;
                break;
            }
        }
        requestLayout();
        invalidate();
    }

    public Calendar getWeekStart() {
        return mWeekStart;
    }

    public int getWeekStartDay() {
        return mWeekStartDay;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        Context context = getContext();
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (width == 0) width = YugenTheme.dp(context, 360f);
        mLabelWidth = YugenTheme.dp(context, 46f);
        mHourHeight = YugenTheme.dp(context, 62f);
        mAllDayHeight = mHasAllDay ? YugenTheme.dp(context, 32f) : 0;
        int height = mAllDayHeight + 24 * mHourHeight + YugenTheme.dp(context, 16f);
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Context context = getContext();
        int width = getWidth();
        float colWidth = (width - mLabelWidth) / 7f;
        float top = mAllDayHeight;
        float hourPx = mHourHeight;

        mPaint.setTypeface(YugenTheme.dot(context));
        mPaint.setTextAlign(Paint.Align.RIGHT);
        mPaint.setTextSize(YugenTheme.dp(context, 9.5f));
        mPaint.setColor(YugenTheme.SECONDARY);
        mPaint.setStrokeWidth(Math.max(1f, YugenTheme.density(context)));

        for (int hour = 0; hour <= 24; hour++) {
            float y = top + hour * hourPx;
            mPaint.setColor(hour == 0 || hour == 24 ? YugenTheme.DIVIDER : 0xFF1B1B1B);
            mPaint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(mLabelWidth, y, width, y, mPaint);
            if (hour < 24) {
                String label = YugenTheme.use24Hour(context)
                        ? String.format(Locale.US, "%02d", hour)
                        : String.format(Locale.US, "%d%s", hour == 0 ? 12 : (hour > 12 ? hour - 12 : hour),
                                hour < 12 ? "a" : "p");
                mPaint.setStyle(Paint.Style.FILL);
                mPaint.setColor(YugenTheme.SECONDARY);
                float textY = top + hour * hourPx + YugenTheme.dp(context, 12f);
                canvas.drawText(label, mLabelWidth - YugenTheme.dp(context, 8f), textY, mPaint);
            }
        }

        // column separators
        mPaint.setColor(0xFF171717);
        mPaint.setStyle(Paint.Style.STROKE);
        for (int col = 0; col <= 7; col++) {
            float x = mLabelWidth + col * colWidth;
            canvas.drawLine(x, top, x, getHeight(), mPaint);
        }

        // day background for today
        Calendar today = Calendar.getInstance();
        int todayKey = YugenTheme.dayKey(today);
        for (int col = 0; col < 7; col++) {
            Calendar day = (Calendar) mWeekStart.clone();
            day.add(Calendar.DAY_OF_MONTH, col);
            if (YugenTheme.dayKey(day) == todayKey) {
                mPaint.setStyle(Paint.Style.FILL);
                mPaint.setColor(0x08FFFFFF);
                canvas.drawRect(mLabelWidth + col * colWidth, top,
                        mLabelWidth + (col + 1) * colWidth, getHeight(), mPaint);
            }
        }

        mHits.clear();

        // all-day row
        if (mHasAllDay) {
            mPaint.setColor(YugenTheme.DIVIDER);
            mPaint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(mLabelWidth, mAllDayHeight, width, mAllDayHeight, mPaint);
            mPaint.setTypeface(YugenTheme.dot(context));
            mPaint.setTextSize(YugenTheme.dp(context, 8f));
            mPaint.setTextAlign(Paint.Align.RIGHT);
            mPaint.setColor(YugenTheme.SECONDARY);
            mPaint.setStyle(Paint.Style.FILL);
            canvas.drawText("ALL", mLabelWidth - YugenTheme.dp(context, 8f),
                    mAllDayHeight * 0.62f, mPaint);
        }

        Calendar weekEnd = (Calendar) mWeekStart.clone();
        weekEnd.add(Calendar.DAY_OF_MONTH, 7);

        for (YugenCalendar event : mEvents) {
            if (event.allDay) {
                if (mHasAllDay) drawAllDayEvent(canvas, event, colWidth);
                continue;
            }
            if (event.end <= mWeekStart.getTimeInMillis()
                    || event.begin >= weekEnd.getTimeInMillis()) {
                continue;
            }
            drawTimedEvent(canvas, event, colWidth, top, hourPx);
        }

        // current time indicator
        Calendar now = Calendar.getInstance();
        if (now.getTimeInMillis() >= mWeekStart.getTimeInMillis()
                && now.getTimeInMillis() < weekEnd.getTimeInMillis()) {
            int dayDiff = 0;
            Calendar temp = (Calendar) mWeekStart.clone();
            while (YugenTheme.dayKey(temp) != YugenTheme.dayKey(now) && dayDiff < 7) {
                temp.add(Calendar.DAY_OF_MONTH, 1);
                dayDiff++;
            }
            float x1 = mLabelWidth + dayDiff * colWidth + YugenTheme.dp(context, 2f);
            float x2 = mLabelWidth + (dayDiff + 1) * colWidth - YugenTheme.dp(context, 2f);
            float minutes = now.get(Calendar.HOUR_OF_DAY) * 60f + now.get(Calendar.MINUTE);
            float y = top + (minutes / 60f) * hourPx;
            mPaint.setColor(YugenTheme.RED);
            mPaint.setStrokeWidth(YugenTheme.dp(context, 1.5f));
            mPaint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(x1, y, x2, y, mPaint);
            mPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x1, y, YugenTheme.dp(context, 3f), mPaint);
        }
    }

    private void drawAllDayEvent(Canvas canvas, YugenCalendar event, float colWidth) {
        Context context = getContext();
        int startKey = event.startDayKey();
        int endKey = event.endDayKey();
        Calendar day = (Calendar) mWeekStart.clone();
        for (int col = 0; col < 7; col++) {
            int key = YugenTheme.dayKey(day);
            if (key >= startKey && key <= endKey) {
                float left = mLabelWidth + col * colWidth + YugenTheme.dp(context, 2f);
                float right = mLabelWidth + (col + 1) * colWidth - YugenTheme.dp(context, 2f);
                RectF rect = new RectF(left, YugenTheme.dp(context, 4f),
                        right, mAllDayHeight - YugenTheme.dp(context, 4f));
                mPaint.setStyle(Paint.Style.FILL);
                mPaint.setColor(YugenTheme.SURFACE_RAISED);
                canvas.drawRoundRect(rect, YugenTheme.dp(context, 5f),
                        YugenTheme.dp(context, 5f), mPaint);
                mPaint.setColor(event.accentColor());
                canvas.drawRect(left, rect.top + YugenTheme.dp(context, 3f),
                        left + YugenTheme.dp(context, 2f), rect.bottom - YugenTheme.dp(context, 3f), mPaint);
                mPaint.setColor(YugenTheme.TEXT);
                mPaint.setTypeface(YugenTheme.dot(context));
                mPaint.setTextAlign(Paint.Align.LEFT);
                mPaint.setTextSize(YugenTheme.dp(context, 8.5f));
                String title = event.displayTitle().toUpperCase(Locale.getDefault());
                float maxWidth = rect.width() - YugenTheme.dp(context, 8f);
                while (mPaint.measureText(title) > maxWidth && title.length() > 1) {
                    title = title.substring(0, title.length() - 1);
                }
                canvas.drawText(title, left + YugenTheme.dp(context, 5f),
                        rect.centerY() - (mPaint.ascent() + mPaint.descent()) / 2f, mPaint);
                HitRect hit = new HitRect();
                hit.rect = rect;
                hit.event = event;
                mHits.add(hit);
                break;
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    private void drawTimedEvent(Canvas canvas, YugenCalendar event, float colWidth, float top,
            float hourPx) {
        Context context = getContext();
        Calendar start = YugenTheme.startOfDay(event.begin);
        Calendar day = (Calendar) mWeekStart.clone();
        int col = -1;
        for (int i = 0; i < 7; i++) {
            if (YugenTheme.dayKey(day) == YugenTheme.dayKey(start)) {
                col = i;
                break;
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        if (col < 0) return;

        Calendar startCal = Calendar.getInstance();
        startCal.setTimeInMillis(event.begin);
        Calendar endCal = Calendar.getInstance();
        endCal.setTimeInMillis(event.end);
        float startMin = startCal.get(Calendar.HOUR_OF_DAY) * 60f + startCal.get(Calendar.MINUTE);
        float endMin;
        if (YugenTheme.dayKey(endCal) != YugenTheme.dayKey(startCal)) {
            endMin = 24 * 60f;
        } else {
            endMin = endCal.get(Calendar.HOUR_OF_DAY) * 60f + endCal.get(Calendar.MINUTE);
        }
        if (endMin <= startMin) endMin = startMin + 30f;

        float left = mLabelWidth + col * colWidth + YugenTheme.dp(context, 3f);
        float right = mLabelWidth + (col + 1) * colWidth - YugenTheme.dp(context, 3f);
        float y1 = top + (startMin / 60f) * hourPx;
        float y2 = top + (endMin / 60f) * hourPx;
        if (y2 - y1 < YugenTheme.dp(context, 22f)) y2 = y1 + YugenTheme.dp(context, 22f);
        RectF rect = new RectF(left, y1, right, y2);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(YugenTheme.SURFACE_RAISED);
        canvas.drawRoundRect(rect, YugenTheme.dp(context, 6f), YugenTheme.dp(context, 6f), mPaint);
        mPaint.setColor(event.accentColor());
        canvas.drawRoundRect(new RectF(left, y1, left + YugenTheme.dp(context, 2.5f), y2),
                YugenTheme.dp(context, 1f), YugenTheme.dp(context, 1f), mPaint);

        mPaint.setColor(YugenTheme.TEXT);
        mPaint.setTypeface(YugenTheme.dot(context));
        mPaint.setTextAlign(Paint.Align.LEFT);
        mPaint.setTextSize(YugenTheme.dp(context, 9.5f));
        float x = left + YugenTheme.dp(context, 6f);
        String title = event.displayTitle().toUpperCase(Locale.getDefault());
        if (rect.height() > YugenTheme.dp(context, 36f)) {
            String time = YugenTheme.formatTime(context, event.begin, false);
            canvas.drawText(time, x, y1 + YugenTheme.dp(context, 11f), mPaint);
            canvas.drawText(truncate(title, mPaint, rect.width() - YugenTheme.dp(context, 10f)),
                    x, y1 + YugenTheme.dp(context, 23f), mPaint);
        } else {
            canvas.drawText(truncate(title, mPaint, rect.width() - YugenTheme.dp(context, 10f)),
                    x, rect.centerY() - (mPaint.ascent() + mPaint.descent()) / 2f, mPaint);
        }

        HitRect hit = new HitRect();
        hit.rect = rect;
        hit.event = event;
        mHits.add(hit);
    }

    private String truncate(String text, Paint paint, float maxWidth) {
        if (paint.measureText(text) <= maxWidth) return text;
        while (text.length() > 1 && paint.measureText(text + "…") > maxWidth) {
            text = text.substring(0, text.length() - 1);
        }
        return text + "…";
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = event.getX();
            float y = event.getY();
            for (HitRect hit : mHits) {
                if (hit.rect.contains(x, y)) {
                    YugenTheme.haptic(this);
                    if (mListener != null) mListener.onEventClick(hit.event);
                    return true;
                }
            }
            if (y >= mAllDayHeight && x >= mLabelWidth && mListener != null) {
                float colWidth = (getWidth() - mLabelWidth) / 7f;
                int col = (int) ((x - mLabelWidth) / colWidth);
                int hour = (int) ((y - mAllDayHeight) / mHourHeight);
                if (col >= 0 && col < 7 && hour >= 0 && hour < 24) {
                    int minute = (int) (((y - mAllDayHeight) % mHourHeight) / mHourHeight * 2) * 30;
                    Calendar day = (Calendar) mWeekStart.clone();
                    day.add(Calendar.DAY_OF_MONTH, col);
                    YugenTheme.haptic(this);
                    mListener.onSlotClick(day.getTimeInMillis(), hour, minute);
                    return true;
                }
            }
        }
        return true;
    }
}
