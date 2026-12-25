package com.yugen.calendar.yugen;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Shared visual system, typography, preferences and date helpers for Yugen Calendar. */
public final class YugenTheme {
    public static final int BG = Color.BLACK;
    public static final int SURFACE = 0xFF080808;
    public static final int SURFACE_RAISED = 0xFF101010;
    public static final int TEXT = Color.WHITE;
    public static final int SECONDARY = 0xFF888888;
    public static final int TERTIARY = 0xFF5A5A5A;
    public static final int DIVIDER = 0xFF292929;
    public static final int RED = 0xFFD14B4B;
    public static final int RED_DIM = 0xFF7A2B2B;

    public static final String PREFS = "com.android.calendar_preferences";
    public static final String PREF_DOT_MATRIX = "yugen_dot_matrix";
    public static final String PREF_START_VIEW = "yugen_start_view";
    public static final String PREF_TIME_FORMAT = "yugen_time_format";
    public static final String PREF_DURATION = "yugen_default_duration";
    public static final String PREF_REMINDER = "yugen_reminder_minutes";
    public static final String PREF_NOTIFICATIONS = "yugen_notifications";
    public static final String PREF_CALENDAR_ID = "yugen_calendar_id";
    public static final String PREF_WEEK_START = "preferences_week_start_day";
    public static final String PREF_LEGACY_REMINDER = "preferences_default_reminder";
    public static final String PREF_LEGACY_ALERTS = "preferences_alerts";
    public static final String PREF_LEGACY_DEFAULT_CALENDAR = "preference_defaultCalendar";

    private static Typeface sDot;
    private static Typeface sBody;
    private static Typeface sBodyMedium;

    private YugenTheme() {}

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean useDotMatrix(Context context) {
        return prefs(context).getBoolean(PREF_DOT_MATRIX, true);
    }

    public static Typeface dot(Context context) {
        if (!useDotMatrix(context)) {
            return body(context);
        }
        if (sDot == null) {
            try {
                sDot = Typeface.createFromAsset(context.getAssets(), "fonts/dot_matrix.ttf");
            } catch (Exception e) {
                sDot = body(context);
            }
        }
        return sDot;
    }

    public static Typeface heading(Context context) {
        return dot(context);
    }

    public static Typeface body(Context context) {
        if (sBody == null) {
            sBody = Typeface.create("sans-serif", Typeface.NORMAL);
        }
        return sBody;
    }

    public static Typeface bodyMedium(Context context) {
        if (sBodyMedium == null) {
            sBodyMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        }
        return sBodyMedium;
    }

    public static void styleText(TextView view, float sp, int color, Typeface typeface) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        view.setTypeface(typeface);
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static float density(Context context) {
        return context.getResources().getDisplayMetrics().density;
    }

    public static float scaledDensity(Context context) {
        return context.getResources().getDisplayMetrics().scaledDensity;
    }

    public static void applyWindow(Activity activity) {
        Window window = activity.getWindow();
        window.setStatusBarColor(Color.BLACK);
        window.setNavigationBarColor(Color.BLACK);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            window.getDecorView().setSystemUiVisibility(0);
        }
    }

    public static String startView(Context context) {
        return prefs(context).getString(PREF_START_VIEW, "month");
    }

    public static void setStartView(Context context, String value) {
        prefs(context).edit().putString(PREF_START_VIEW, value).apply();
    }

    public static int weekStart(Context context) {
        String value = prefs(context).getString(PREF_WEEK_START, "-1");
        if ("1".equals(value)) return Calendar.SUNDAY;
        if ("7".equals(value)) return Calendar.SATURDAY;
        if ("2".equals(value)) return Calendar.MONDAY;
        return Calendar.getInstance().getFirstDayOfWeek();
    }

    public static void setWeekStart(Context context, int day) {
        String value;
        if (day == Calendar.SUNDAY) value = "1";
        else if (day == Calendar.SATURDAY) value = "7";
        else value = "2";
        prefs(context).edit().putString(PREF_WEEK_START, value).apply();
    }

    public static boolean use24Hour(Context context) {
        String pref = prefs(context).getString(PREF_TIME_FORMAT, "system");
        if ("24".equals(pref)) return true;
        if ("12".equals(pref)) return false;
        return DateFormat.is24HourFormat(context);
    }

    public static int defaultDurationMinutes(Context context) {
        return prefs(context).getInt(PREF_DURATION, 60);
    }

    public static int defaultReminderMinutes(Context context) {
        return prefs(context).getInt(PREF_REMINDER, 10);
    }

    public static boolean notificationsEnabled(Context context) {
        return prefs(context).getBoolean(PREF_NOTIFICATIONS,
                prefs(context).getBoolean(PREF_LEGACY_ALERTS, true));
    }

    public static long defaultCalendarId(Context context) {
        return prefs(context).getLong(PREF_CALENDAR_ID, -1L);
    }

    public static String formatTime(Context context, long millis, boolean allDay) {
        if (allDay) return "ALL DAY";
        boolean use24 = use24Hour(context);
        SimpleDateFormat fmt = new SimpleDateFormat(use24 ? "HH:mm" : "h:mm a", Locale.getDefault());
        return fmt.format(new Date(millis));
    }

    public static String formatDateLong(Context context, long millis, boolean allDay) {
        Calendar c = Calendar.getInstance(allDay ? TimeZone.getTimeZone("UTC") : TimeZone.getDefault());
        c.setTimeInMillis(millis);
        SimpleDateFormat fmt = new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault());
        return fmt.format(c.getTime());
    }

    public static String formatMonthYear(int year, int month) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.YEAR, year);
        c.set(Calendar.MONTH, month);
        c.set(Calendar.DAY_OF_MONTH, 1);
        return new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(c.getTime());
    }

    public static String formatDateShort(Context context, long millis) {
        return new SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(new Date(millis));
    }

    public static Calendar startOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    public static Calendar startOfDay(Calendar source) {
        return startOfDay(source.getTimeInMillis());
    }

    public static long startOfDayMillis(long millis) {
        return startOfDay(millis).getTimeInMillis();
    }

    public static int dayKey(Calendar cal) {
        return cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100
                + cal.get(Calendar.DAY_OF_MONTH);
    }

    public static int utcDayKey(long utcMillis) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(utcMillis);
        return dayKey(c);
    }

    public static int localDayKey(long millis) {
        return dayKey(startOfDay(millis));
    }

    public static long utcMidnightMillis(int year, int month, int day) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(year, month, day, 0, 0, 0);
        return c.getTimeInMillis();
    }

    public static long localMillis(int year, int month, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month, day, hour, minute, 0);
        return c.getTimeInMillis();
    }

    public static void haptic(android.view.View view) {
        view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
    }

    public static String rruleLabel(String rrule) {
        if (rrule == null || rrule.isEmpty()) return "NONE";
        String upper = rrule.toUpperCase(Locale.US);
        if (upper.contains("FREQ=DAILY")) return "DAILY";
        if (upper.contains("FREQ=WEEKLY")) return "WEEKLY";
        if (upper.contains("FREQ=MONTHLY")) return "MONTHLY";
        if (upper.contains("FREQ=YEARLY")) return "YEARLY";
        return rrule;
    }

    public static void addRedAccentBar(TextView view) {
        if (view == null) return;
        Context context = view.getContext();
        android.graphics.drawable.GradientDrawable bar = new android.graphics.drawable.GradientDrawable();
        bar.setColor(RED);
        bar.setCornerRadius(dp(context, 1f));
        bar.setSize(dp(context, 3f), dp(context, 12f));
        view.setCompoundDrawablesWithIntrinsicBounds(bar, null, null, null);
        view.setCompoundDrawablePadding(dp(context, 8f));
    }

    public static void setRedDot(TextView view, boolean visible) {
        if (view == null) return;
        Context context = view.getContext();
        if (!visible) {
            view.setCompoundDrawables(null, null, null, null);
            return;
        }
        android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
        dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dot.setColor(RED);
        dot.setSize(dp(context, 5f), dp(context, 5f));
        view.setCompoundDrawablesWithIntrinsicBounds(dot, null, null, null);
        view.setCompoundDrawablePadding(dp(context, 6f));
    }

    public static void animateIn(View view, long delayMs) {
        if (view == null) return;
        Context context = view.getContext();
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(dp(context, 12f));
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delayMs)
                .setDuration(260L)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
    }

    public static void applyPressAnimation(View view) {
        if (view == null) return;
        final float scale = 0.97f;
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent event) {
                int action = event.getActionMasked();
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    v.animate().cancel();
                    v.animate().scaleX(scale).scaleY(scale).setDuration(90L).start();
                } else if (action == android.view.MotionEvent.ACTION_UP
                        || action == android.view.MotionEvent.ACTION_CANCEL) {
                    v.animate().cancel();
                    v.animate().scaleX(1f).scaleY(1f).setDuration(130L)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                            .start();
                }
                return false;
            }
        });
    }
}
