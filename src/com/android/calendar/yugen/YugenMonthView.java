package com.yugen.calendar.yugen;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Custom dot-matrix month grid with event markers and smooth month transitions. */
public class YugenMonthView extends View {
    public interface Listener {
        void onDateSelected(Calendar date);
        void onMonthChanged(int year, int month);
    }

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GestureDetector mGestureDetector;
    private final Map<Integer, Integer> mEventCounts = new HashMap<>();
    private final Calendar mSelected = Calendar.getInstance();
    private final Calendar mToday = Calendar.getInstance();

    private int mYear;
    private int mMonth;
    private int mWeekStart = Calendar.MONDAY;
    private Listener mListener;
    private float mAnimFraction = 1f;
    private int mAnimDirection;
    private ValueAnimator mAnimator;
    private float mSelectionPulse = 1f;
    private ValueAnimator mPulseAnimator;

    private int mHeaderHeight;
    private int mCellWidth;
    private int mCellHeight;

    public YugenMonthView(Context context) {
        this(context, null);
    }

    public YugenMonthView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBackgroundColor(YugenTheme.BG);
        mPaint.setTextAlign(Paint.Align.CENTER);
        mYear = mToday.get(Calendar.YEAR);
        mMonth = mToday.get(Calendar.MONTH);
        mSelected.setTimeInMillis(mToday.getTimeInMillis());
        mGestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                handleTap(e.getX(), e.getY());
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                return false;
            }
        });
        setClickable(true);
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    public void setWeekStart(int weekStart) {
        mWeekStart = weekStart;
        invalidate();
    }

    public void setSelectedDate(Calendar date) {
        mSelected.setTimeInMillis(date.getTimeInMillis());
        if (mSelected.get(Calendar.YEAR) != mYear || mSelected.get(Calendar.MONTH) != mMonth) {
            mYear = mSelected.get(Calendar.YEAR);
            mMonth = mSelected.get(Calendar.MONTH);
        }
        invalidate();
    }

    public void setMonth(int year, int month, boolean animate) {
        if (year == mYear && month == mMonth) return;
        mYear = year;
        mMonth = month;
        if (animate) {
            startTransition(0f, 1f);
        } else {
            mAnimFraction = 1f;
            invalidate();
        }
    }

    public int getYear() {
        return mYear;
    }

    public int getMonth() {
        return mMonth;
    }

    public void shiftMonth(int delta) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(mYear, mMonth, 1);
        c.add(Calendar.MONTH, delta);
        mYear = c.get(Calendar.YEAR);
        mMonth = c.get(Calendar.MONTH);
        mAnimDirection = delta;
        startTransition(0f, 1f);
        if (mListener != null) mListener.onMonthChanged(mYear, mMonth);
    }

    private void startTransition(float from, float to) {
        if (mAnimator != null) mAnimator.cancel();
        mAnimator = ValueAnimator.ofFloat(from, to);
        mAnimator.setDuration(220);
        mAnimator.setInterpolator(new DecelerateInterpolator());
        mAnimator.addUpdateListener(a -> {
            mAnimFraction = (float) a.getAnimatedValue();
            invalidate();
        });
        mAnimator.start();
    }

    private void startSelectionPulse() {
        if (mPulseAnimator != null) mPulseAnimator.cancel();
        mPulseAnimator = ValueAnimator.ofFloat(0f, 1f);
        mPulseAnimator.setDuration(300);
        mPulseAnimator.setInterpolator(new DecelerateInterpolator());
        mPulseAnimator.addUpdateListener(a -> {
            mSelectionPulse = (float) a.getAnimatedValue();
            invalidate();
        });
        mPulseAnimator.start();
    }

    public void setEvents(List<YugenCalendar> events) {
        mEventCounts.clear();
        if (events != null) {
            for (YugenCalendar event : events) {
                int startKey = event.startDayKey();
                int endKey = event.endDayKey();
                if (event.allDay) {
                    Calendar c = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
                    c.setTimeInMillis(event.begin);
                    Calendar end = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
                    end.setTimeInMillis(Math.max(event.begin, event.end - 1));
                    int guard = 0;
                    while (c.getTimeInMillis() <= end.getTimeInMillis() && guard++ < 400) {
                        addCount(YugenTheme.dayKey(c));
                        c.add(Calendar.DAY_OF_MONTH, 1);
                    }
                } else {
                    Calendar c = YugenTheme.startOfDay(event.begin);
                    Calendar end = YugenTheme.startOfDay(Math.max(event.begin, event.end - 1));
                    int guard = 0;
                    while (c.getTimeInMillis() <= end.getTimeInMillis() && guard++ < 400) {
                        addCount(YugenTheme.dayKey(c));
                        c.add(Calendar.DAY_OF_MONTH, 1);
                    }
                }
                if (startKey == 0 && endKey == 0) {
                    // no-op, keeps key variables used for clarity
                }
            }
        }
        invalidate();
    }

    private void addCount(int key) {
        Integer count = mEventCounts.get(key);
        mEventCounts.put(key, count == null ? 1 : count + 1);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (width == 0) width = YugenTheme.dp(getContext(), 360f);
        mHeaderHeight = YugenTheme.dp(getContext(), 30f);
        mCellWidth = width / 7;
        mCellHeight = YugenTheme.dp(getContext(), 46f);
        if (mCellWidth > 0 && mCellWidth * 10 / 14 < mCellHeight) {
            mCellHeight = Math.max(YugenTheme.dp(getContext(), 42f), mCellWidth * 10 / 14);
        }
        int height = mHeaderHeight + mCellHeight * 6 + YugenTheme.dp(getContext(), 4f);
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mCellWidth = w / 7;
        if (mHeaderHeight > 0) {
            int available = Math.max(YugenTheme.dp(getContext(), 42f), (h - mHeaderHeight) / 6);
            mCellHeight = available;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Context context = getContext();
        Typeface dot = YugenTheme.dot(context);
        Typeface body = YugenTheme.bodyMedium(context);

        int alpha = (int) (255 * Math.max(0.15f, mAnimFraction));
        canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), alpha);
        float shift = (1f - mAnimFraction) * YugenTheme.dp(context, 14f) * (mAnimDirection >= 0 ? 1 : -1);
        canvas.translate(shift, 0f);

        String[] weekdays = new String[] { "S", "M", "T", "W", "T", "F", "S" };
        mPaint.setTypeface(YugenTheme.dot(context));
        mPaint.setTextSize(YugenTheme.dp(context, 11f));
        mPaint.setColor(YugenTheme.SECONDARY);
        for (int col = 0; col < 7; col++) {
            int dayOfWeek = (mWeekStart - 1 + col + 7) % 7;
            float cx = col * mCellWidth + mCellWidth / 2f;
            float cy = mHeaderHeight / 2f - (mPaint.ascent() + mPaint.descent()) / 2f;
            canvas.drawText(weekdays[dayOfWeek], cx, cy, mPaint);
        }

        Calendar first = Calendar.getInstance();
        first.clear();
        first.set(mYear, mMonth, 1);
        int firstWeekday = first.get(Calendar.DAY_OF_WEEK);
        int offset = (firstWeekday - mWeekStart + 7) % 7;
        first.add(Calendar.DAY_OF_MONTH, -offset);

        mPaint.setTypeface(YugenTheme.dot(context));
        float numberSize = Math.max(YugenTheme.dp(context, 13f),
                Math.min(YugenTheme.dp(context, 17f), mCellWidth * 0.36f));
        mPaint.setTextSize(numberSize);

        for (int index = 0; index < 42; index++) {
            int row = index / 7;
            int col = index % 7;
            int year = first.get(Calendar.YEAR);
            int month = first.get(Calendar.MONTH);
            int day = first.get(Calendar.DAY_OF_MONTH);
            int key = year * 10000 + (month + 1) * 100 + day;
            boolean inMonth = month == mMonth && year == mYear;
            boolean isToday = year == mToday.get(Calendar.YEAR)
                    && month == mToday.get(Calendar.MONTH)
                    && day == mToday.get(Calendar.DAY_OF_MONTH);
            boolean isSelected = year == mSelected.get(Calendar.YEAR)
                    && month == mSelected.get(Calendar.MONTH)
                    && day == mSelected.get(Calendar.DAY_OF_MONTH);

            float cx = col * mCellWidth + mCellWidth / 2f;
            float cy = mHeaderHeight + row * mCellHeight + mCellHeight * 0.43f;
            float radius = Math.min(mCellWidth, mCellHeight) * 0.31f;

            if (isToday) {
                mPaint.setStyle(Paint.Style.FILL);
                mPaint.setColor(YugenTheme.TEXT);
                canvas.drawCircle(cx, cy - numberSize * 0.08f, radius, mPaint);
            } else if (isSelected) {
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth(YugenTheme.dp(context, 1.5f));
                mPaint.setColor(YugenTheme.TEXT);
                float pulseRadius = radius + (1f - mSelectionPulse) * YugenTheme.dp(context, 5f);
                mPaint.setAlpha((int) (255 * mSelectionPulse));
                canvas.drawCircle(cx, cy - numberSize * 0.08f, pulseRadius, mPaint);
                mPaint.setAlpha(255);
            }

            mPaint.setStyle(Paint.Style.FILL);
            if (isToday) {
                mPaint.setColor(Color.BLACK);
            } else if (!inMonth) {
                mPaint.setColor(0xFF555555);
            } else if (isSelected) {
                mPaint.setColor(YugenTheme.TEXT);
            } else {
                mPaint.setColor(YugenTheme.TEXT);
            }
            float textY = cy - (mPaint.ascent() + mPaint.descent()) / 2f;
            canvas.drawText(String.valueOf(day), cx, textY, mPaint);

            Integer count = mEventCounts.get(key);
            if (count != null && count > 0) {
                int dots = Math.min(3, count);
                float dotRadius = YugenTheme.dp(context, 1.5f);
                float gap = YugenTheme.dp(context, 4.5f);
                float startX = cx - (dots - 1) * gap / 2f;
                float dotY = mHeaderHeight + row * mCellHeight + mCellHeight * 0.82f;
                mPaint.setColor(inMonth ? YugenTheme.RED : YugenTheme.RED_DIM);
                for (int d = 0; d < dots; d++) {
                    canvas.drawCircle(startX + d * gap, dotY, dotRadius, mPaint);
                }
            }
            first.add(Calendar.DAY_OF_MONTH, 1);
        }
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        mGestureDetector.onTouchEvent(event);
        return super.onTouchEvent(event);
    }

    private void handleTap(float x, float y) {
        if (y < mHeaderHeight || mCellWidth <= 0 || mCellHeight <= 0) return;
        int col = (int) (x / mCellWidth);
        int row = (int) ((y - mHeaderHeight) / mCellHeight);
        if (col < 0 || col > 6 || row < 0 || row > 5) return;

        Calendar first = Calendar.getInstance();
        first.clear();
        first.set(mYear, mMonth, 1);
        int firstWeekday = first.get(Calendar.DAY_OF_WEEK);
        int offset = (firstWeekday - mWeekStart + 7) % 7;
        first.add(Calendar.DAY_OF_MONTH, -offset);
        first.add(Calendar.DAY_OF_MONTH, row * 7 + col);
        mSelected.setTimeInMillis(first.getTimeInMillis());
        if (mSelected.get(Calendar.MONTH) != mMonth || mSelected.get(Calendar.YEAR) != mYear) {
            mYear = mSelected.get(Calendar.YEAR);
            mMonth = mSelected.get(Calendar.MONTH);
            mAnimDirection = 0;
            startTransition(0.2f, 1f);
        }
        YugenTheme.haptic(this);
        startSelectionPulse();
        invalidate();
        if (mListener != null) mListener.onDateSelected(mSelected);
    }
}
