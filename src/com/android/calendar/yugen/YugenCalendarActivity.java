package com.yugen.calendar.yugen;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Events;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Yugen Calendar home: month/week calendar, agenda, search, settings and event add. */
public class YugenCalendarActivity extends Activity {
    private static final int TAB_CALENDAR = 0;
    private static final int TAB_AGENDA = 1;
    private static final int TAB_SETTINGS = 2;
    private static final int MODE_MONTH = 0;
    private static final int MODE_WEEK = 1;
    private static final int REQ_PERMISSIONS = 301;

    private final AtomicInteger mLoadToken = new AtomicInteger(0);
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final Handler mSearchHandler = new Handler(Looper.getMainLooper());

    private int mTab = TAB_CALENDAR;
    private int mCalendarMode = MODE_MONTH;
    private int mDisplayYear;
    private int mDisplayMonth;
    private final Calendar mSelectedDate = Calendar.getInstance();
    private final Calendar mToday = Calendar.getInstance();
    private String mSearchQuery = "";

    private FrameLayout mMainContainer;
    private YugenSwipeLayout mSwipeLayout;
    private LinearLayout mBottomNav;
    private int mPendingEnterDirection = 0;
    private boolean mPageAnimating = false;
    private String mLastBigDate = "";
    private String mLastMonthYear = "";
    private String mLastDayLabel = "";
    private View mFab;
    private final List<View> mNavItems = new ArrayList<>();

    // Calendar page views
    private TextView mDayLabel;
    private TextView mBigDate;
    private TextView mMonthYear;
    private TextView mModeMonth;
    private TextView mModeWeek;
    private TextView mSelectedDayHeader;
    private YugenMonthView mMonthView;
    private YugenWeekView mWeekView;
    private ScrollView mWeekScroll;
    private final List<TextView> mWeekHeaderDayLabels = new ArrayList<>();
    private final List<TextView> mWeekHeaderDateLabels = new ArrayList<>();
    private YugenAgendaView mSelectedAgenda;

    // Other page views
    private YugenAgendaView mAgendaView;
    private EditText mSearchInput;
    private View mSearchClear;

    private List<YugenCalendar> mMonthEvents = new ArrayList<>();
    private List<YugenCalendar> mWeekEvents = new ArrayList<>();
    private List<YugenCalendar> mAgendaEvents = new ArrayList<>();

    private ContentObserver mObserver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        YugenTheme.applyWindow(this);
        YugenTheme.prefs(this).edit()
                .putBoolean(YugenTheme.PREF_NOTIFICATIONS, YugenTheme.notificationsEnabled(this))
                .apply();
        mDisplayYear = mToday.get(Calendar.YEAR);
        mDisplayMonth = mToday.get(Calendar.MONTH);
        mSelectedDate.setTimeInMillis(mToday.getTimeInMillis());
        mCalendarMode = "week".equals(YugenTheme.startView(this)) ? MODE_WEEK : MODE_MONTH;
        if ("agenda".equals(YugenTheme.startView(this))) {
            mTab = TAB_AGENDA;
        }

        buildShell();
        mObserver = new ContentObserver(mMainHandler) {
            @Override
            public void onChange(boolean selfChange) {
                onChange(selfChange, null);
            }

            @Override
            public void onChange(boolean selfChange, Uri uri) {
                loadCurrentData();
            }
        };
        try {
            getContentResolver().registerContentObserver(Events.CONTENT_URI, true, mObserver);
            getContentResolver().registerContentObserver(CalendarContract.Calendars.CONTENT_URI,
                    true, mObserver);
        } catch (Exception ignored) {
        }

        if (!hasCalendarPermission()) {
            requestPermissions(new String[] {
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR
            }, REQ_PERMISSIONS);
        }
        renderCurrentTab();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mBottomNav != null) {
            renderCurrentTab();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            if (mObserver != null) getContentResolver().unregisterContentObserver(mObserver);
        } catch (Exception ignored) {
        }
        mSearchHandler.removeCallbacksAndMessages(null);
        mExecutor.shutdownNow();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
            int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSIONS) {
            renderCurrentTab();
        }
    }

    private boolean hasCalendarPermission() {
        return checkSelfPermission(Manifest.permission.READ_CALENDAR)
                == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.WRITE_CALENDAR)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void buildShell() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(YugenTheme.BG);

        mSwipeLayout = new YugenSwipeLayout(this);
        mSwipeLayout.setBackgroundColor(YugenTheme.BG);
        mSwipeLayout.setListener(this::onPageSwipe);
        mMainContainer = mSwipeLayout;
        FrameLayout.LayoutParams mainLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView(mMainContainer, mainLp);

        FrameLayout navWrapper = new FrameLayout(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                if (getChildCount() >= 2) {
                    View nav = getChildAt(1);
                    nav.measure(widthMeasureSpec, heightMeasureSpec);
                    int w = nav.getMeasuredWidth();
                    int h = nav.getMeasuredHeight();
                    setMeasuredDimension(w, h);
                    View blur = getChildAt(0);
                    blur.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
                } else {
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                }
            }
        };
        navWrapper.setClipToPadding(false);
        YugenBlurView blurView = new YugenBlurView(this, mMainContainer);
        navWrapper.addView(blurView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        mBottomNav = new LinearLayout(this);
        mBottomNav.setOrientation(LinearLayout.HORIZONTAL);
        mBottomNav.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable navBg = new GradientDrawable();
        navBg.setColor(0x330A0A0A);
        navBg.setCornerRadius(YugenTheme.dp(this, 32f));
        navBg.setStroke(YugenTheme.dp(this, 1f), 0xFF3A3A3A);
        mBottomNav.setBackground(navBg);
        mBottomNav.setPadding(YugenTheme.dp(this, 6f), YugenTheme.dp(this, 6f),
                YugenTheme.dp(this, 6f), YugenTheme.dp(this, 6f));
        navWrapper.addView(mBottomNav, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        navLp.bottomMargin = YugenTheme.dp(this, 18f);
        root.addView(navWrapper, navLp);

        // FAB
        FrameLayout fabWrap = new FrameLayout(this);
        GradientDrawable fabBg = new GradientDrawable();
        fabBg.setShape(GradientDrawable.OVAL);
        fabBg.setColor(YugenTheme.TEXT);
        fabWrap.setBackground(fabBg);
        YugenIconView plus = new YugenIconView(this);
        plus.setIcon(YugenIconView.Icon.PLUS);
        plus.setIconColor(Color.BLACK);
        FrameLayout.LayoutParams plusLp = new FrameLayout.LayoutParams(
                YugenTheme.dp(this, 24f), YugenTheme.dp(this, 24f), Gravity.CENTER);
        fabWrap.addView(plus, plusLp);
        FrameLayout.LayoutParams fabOuterLp = new FrameLayout.LayoutParams(
                YugenTheme.dp(this, 56f), YugenTheme.dp(this, 56f),
                Gravity.BOTTOM | Gravity.END);
        fabOuterLp.rightMargin = YugenTheme.dp(this, 20f);
        fabOuterLp.bottomMargin = YugenTheme.dp(this, 100f);
        root.addView(fabWrap, fabOuterLp);
        mFab = fabWrap;
        mFab.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            createEventForSelected();
        });
        mFab.setElevation(YugenTheme.dp(this, 8f));
        YugenTheme.applyPressAnimation(mFab);

        setContentView(root);
        buildBottomNav();
    }

    private void buildBottomNav() {
        mBottomNav.removeAllViews();
        mNavItems.clear();
        String[] labels = new String[] { "CALENDAR", "AGENDA", "SETTINGS" };
        YugenIconView.Icon[] icons = new YugenIconView.Icon[] {
                YugenIconView.Icon.CALENDAR,
                YugenIconView.Icon.AGENDA,
                YugenIconView.Icon.SETTINGS
        };
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            final boolean selected = i == mTab;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setFocusable(true);
            if (selected) {
                GradientDrawable pill = new GradientDrawable();
                pill.setColor(YugenTheme.TEXT);
                pill.setCornerRadius(YugenTheme.dp(this, 30f));
                item.setBackground(pill);
                item.setPadding(YugenTheme.dp(this, 14f), YugenTheme.dp(this, 11f),
                        YugenTheme.dp(this, 16f), YugenTheme.dp(this, 11f));
            } else {
                item.setBackgroundColor(Color.TRANSPARENT);
                item.setPadding(YugenTheme.dp(this, 12f), YugenTheme.dp(this, 11f),
                        YugenTheme.dp(this, 12f), YugenTheme.dp(this, 11f));
            }
            int color = selected ? Color.BLACK : YugenTheme.SECONDARY;
            YugenIconView icon = new YugenIconView(this);
            icon.setIcon(icons[i]);
            icon.setIconColor(color);
            item.addView(icon, new LinearLayout.LayoutParams(
                    YugenTheme.dp(this, 21f), YugenTheme.dp(this, 21f)));
            if (selected) {
                View dot = new View(this);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(YugenTheme.RED);
                dot.setBackground(dotBg);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                        YugenTheme.dp(this, 4.5f), YugenTheme.dp(this, 4.5f));
                dotLp.leftMargin = YugenTheme.dp(this, 7f);
                item.addView(dot, dotLp);
                TextView label = new TextView(this);
                label.setText(labels[i]);
                YugenTheme.styleText(label, 9.5f, Color.BLACK, YugenTheme.dot(this));
                label.setLetterSpacing(0.08f);
                LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                labelLp.leftMargin = YugenTheme.dp(this, 7f);
                item.addView(label, labelLp);
            }
            item.setOnClickListener(v -> {
                YugenTheme.haptic(v);
                if (mTab != index) {
                    animateToTab(index, index > mTab ? 1 : -1);
                }
            });
            YugenTheme.applyPressAnimation(item);
            if (selected) {
                item.setScaleX(0.86f);
                item.setScaleY(0.86f);
                item.setAlpha(0f);
                item.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(280L)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.1f))
                        .start();
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = YugenTheme.dp(this, 2f);
            mBottomNav.addView(item, lp);
            mNavItems.add(item);
        }
    }

    private void renderCurrentTab() {
        if (mMainContainer == null) return;
        resetViewRefs();
        mMainContainer.removeAllViews();
        setFabVisible(true);
        if (!hasCalendarPermission() && mTab != TAB_SETTINGS) {
            buildPermissionView();
            animateCurrentPageIn();
            return;
        }
        switch (mTab) {
            case TAB_CALENDAR:
                buildCalendarPage();
                break;
            case TAB_AGENDA:
                buildAgendaPage();
                break;
            case TAB_SETTINGS:
                buildSettingsPage();
                break;
            default:
                break;
        }
        loadCurrentData();
        animateCurrentPageIn();
    }

    private void animateCurrentPageIn() {
        View page = mMainContainer.getChildAt(0);
        if (page == null) return;
        page.animate().cancel();
        float width = Math.max(mMainContainer.getWidth(), getResources().getDisplayMetrics().widthPixels);
        if (mPendingEnterDirection != 0) {
            page.setTranslationX(mPendingEnterDirection * width);
            page.setAlpha(1f);
            page.animate().translationX(0f).setDuration(270L)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
                    .start();
            mPendingEnterDirection = 0;
        } else {
            page.setAlpha(0f);
            page.setTranslationY(YugenTheme.dp(this, 10f));
            page.setScaleX(0.985f);
            page.setScaleY(0.985f);
            page.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setDuration(280L)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
    }

    private boolean onPageSwipe(int direction) {
        int target = mTab + direction;
        if (target < 0 || target > TAB_SETTINGS || mPageAnimating) return false;
        animateToTab(target, direction);
        return true;
    }

    private void animateToTab(int target, int direction) {
        if (target == mTab || mPageAnimating) return;
        mPageAnimating = true;
        View current = mMainContainer.getChildAt(0);
        float width = Math.max(mMainContainer.getWidth(), getResources().getDisplayMetrics().widthPixels);
        if (current == null) {
            mTab = target;
            buildBottomNav();
            renderCurrentTab();
            mPageAnimating = false;
            return;
        }
        current.animate().cancel();
        current.animate()
                .translationX(-direction * width)
                .alpha(0f)
                .setDuration(220L)
                .setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f))
                .withEndAction(() -> {
                    mTab = target;
                    buildBottomNav();
                    mPendingEnterDirection = direction;
                    renderCurrentTab();
                    mPageAnimating = false;
                })
                .start();
    }

    private void setFabVisible(boolean visible) {
        if (mFab == null) return;
        if (visible) {
            if (mFab.getVisibility() != View.VISIBLE || mFab.getAlpha() < 1f) {
                mFab.animate().cancel();
                mFab.setVisibility(View.VISIBLE);
                mFab.setAlpha(0f);
                mFab.setScaleX(0.55f);
                mFab.setScaleY(0.55f);
                mFab.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(280L)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.15f))
                        .start();
            }
        } else {
            mFab.animate().cancel();
            mFab.animate().alpha(0f).scaleX(0.55f).scaleY(0.55f).setDuration(180L)
                    .withEndAction(() -> mFab.setVisibility(View.GONE))
                    .start();
        }
    }

    private void resetViewRefs() {
        mDayLabel = null;
        mBigDate = null;
        mMonthYear = null;
        mModeMonth = null;
        mModeWeek = null;
        mSelectedDayHeader = null;
        mMonthView = null;
        mWeekView = null;
        mWeekScroll = null;
        mWeekHeaderDayLabels.clear();
        mWeekHeaderDateLabels.clear();
        mSelectedAgenda = null;
        mAgendaView = null;
        mSearchInput = null;
        mSearchClear = null;
        mLastBigDate = "";
        mLastMonthYear = "";
        mLastDayLabel = "";
    }

    private void buildPermissionView() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER);
        wrap.setPadding(YugenTheme.dp(this, 32f), YugenTheme.dp(this, 32f),
                YugenTheme.dp(this, 32f), YugenTheme.dp(this, 32f));
        TextView title = new TextView(this);
        title.setText("YUGEN CALENDAR");
        YugenTheme.styleText(title, 24f, YugenTheme.TEXT, YugenTheme.dot(this));
        title.setLetterSpacing(0.08f);
        wrap.addView(title);

        TextView body = new TextView(this);
        body.setText("CALENDAR PERMISSION REQUIRED\n\nTap to allow access to your calendars and events.");
        body.setGravity(Gravity.CENTER);
        YugenTheme.styleText(body, 12f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        body.setLineSpacing(YugenTheme.dp(this, 4f), 1f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = YugenTheme.dp(this, 16f);
        wrap.addView(body, bodyLp);

        wrap.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            requestPermissions(new String[] {
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR
            }, REQ_PERMISSIONS);
        });
        mMainContainer.addView(wrap, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setFabVisible(false);
    }

    // ------------------------------------------------------------------
    // Calendar page
    // ------------------------------------------------------------------

    private void buildCalendarPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(YugenTheme.BG);

        page.addView(buildCalendarHeader());

        if (mCalendarMode == MODE_MONTH) {
            mMonthView = new YugenMonthView(this);
            mMonthView.setWeekStart(YugenTheme.weekStart(this));
            mMonthView.setMonth(mDisplayYear, mDisplayMonth, false);
            mMonthView.setSelectedDate(mSelectedDate);
            mMonthView.setListener(new YugenMonthView.Listener() {
                @Override
                public void onDateSelected(Calendar date) {
                    mSelectedDate.setTimeInMillis(date.getTimeInMillis());
                    mDisplayYear = mMonthView.getYear();
                    mDisplayMonth = mMonthView.getMonth();
                    updateCalendarHeader();
                    updateSelectedDayAgenda();
                }

                @Override
                public void onMonthChanged(int year, int month) {
                    mDisplayYear = year;
                    mDisplayMonth = month;
                    if (mSelectedDate.get(Calendar.YEAR) != year
                            || mSelectedDate.get(Calendar.MONTH) != month) {
                        Calendar first = Calendar.getInstance();
                        first.clear();
                        first.set(year, month, 1);
                        mSelectedDate.setTimeInMillis(first.getTimeInMillis());
                        if (mMonthView != null) {
                            mMonthView.setSelectedDate(mSelectedDate);
                        }
                    }
                    updateCalendarHeader();
                    loadCurrentData();
                }
            });
            page.addView(mMonthView, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            mSelectedDayHeader = new TextView(this);
            mSelectedDayHeader.setPadding(YugenTheme.dp(this, 18f), YugenTheme.dp(this, 6f),
                    YugenTheme.dp(this, 18f), YugenTheme.dp(this, 8f));
            YugenTheme.styleText(mSelectedDayHeader, 10.5f, YugenTheme.SECONDARY,
                    YugenTheme.dot(this));
            mSelectedDayHeader.setLetterSpacing(0.08f);
            YugenTheme.addRedAccentBar(mSelectedDayHeader);
            mSelectedDayHeader.setPadding(YugenTheme.dp(this, 18f), YugenTheme.dp(this, 6f),
                    YugenTheme.dp(this, 18f), YugenTheme.dp(this, 8f));
            page.addView(mSelectedDayHeader);

            mSelectedAgenda = new YugenAgendaView(this);
            mSelectedAgenda.setListener(this::openEvent);
            page.addView(mSelectedAgenda, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            // Week header
            LinearLayout weekHeader = new LinearLayout(this);
            weekHeader.setOrientation(LinearLayout.HORIZONTAL);
            weekHeader.setPadding(YugenTheme.dp(this, 8f), YugenTheme.dp(this, 6f),
                    YugenTheme.dp(this, 8f), YugenTheme.dp(this, 6f));
            int colStart = YugenTheme.dp(this, 46f);
            View spacer = new View(this);
            weekHeader.addView(spacer, new LinearLayout.LayoutParams(colStart,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            for (int i = 0; i < 7; i++) {
                final int dayOffset = i;
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER);
                TextView dayName = new TextView(this);
                YugenTheme.styleText(dayName, 9.5f, YugenTheme.SECONDARY, YugenTheme.dot(this));
                dayName.setGravity(Gravity.CENTER);
                TextView dateNum = new TextView(this);
                YugenTheme.styleText(dateNum, 13f, YugenTheme.TEXT, YugenTheme.dot(this));
                dateNum.setGravity(Gravity.CENTER);
                dateNum.setPadding(0, YugenTheme.dp(this, 3f), 0, YugenTheme.dp(this, 3f));
                col.addView(dayName);
                col.addView(dateNum);
                col.setOnClickListener(v -> {
                    YugenTheme.haptic(v);
                    Calendar weekStart = weekStartFor(mSelectedDate);
                    weekStart.add(Calendar.DAY_OF_MONTH, dayOffset);
                    mSelectedDate.setTimeInMillis(weekStart.getTimeInMillis());
                    updateCalendarHeader();
                    updateWeekHeader();
                    if (mWeekView != null) {
                        mWeekView.setWeekData(mSelectedDate, YugenTheme.weekStart(this), mWeekEvents);
                    }
                });
                weekHeader.addView(col, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                mWeekHeaderDayLabels.add(dayName);
                mWeekHeaderDateLabels.add(dateNum);
            }
            page.addView(weekHeader);

            mWeekScroll = new ScrollView(this);
            mWeekScroll.setBackgroundColor(YugenTheme.BG);
            mWeekScroll.setVerticalScrollBarEnabled(false);
            mWeekView = new YugenWeekView(this);
            mWeekView.setWeekData(mSelectedDate, YugenTheme.weekStart(this), mWeekEvents);
            mWeekView.setListener(new YugenWeekView.Listener() {
                @Override
                public void onEventClick(YugenCalendar event) {
                    openEvent(event);
                }

                @Override
                public void onSlotClick(long dayStartMillis, int hour, int minute) {
                    openEventEditor(-1, dayStartMillis, hour, minute, true);
                }
            });
            mWeekScroll.addView(mWeekView, new ScrollView.LayoutParams(
                    ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
            page.addView(mWeekScroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            mWeekScroll.post(() -> mWeekScroll.scrollTo(0, YugenTheme.dp(this, 8 * 62 - 20)));
        }

        mMainContainer.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        updateCalendarHeader();
    }

    private View buildCalendarHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(YugenTheme.dp(this, 20f), YugenTheme.dp(this, 14f),
                YugenTheme.dp(this, 20f), YugenTheme.dp(this, 8f));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout dateBlock = new LinearLayout(this);
        dateBlock.setOrientation(LinearLayout.VERTICAL);
        top.addView(dateBlock, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        mDayLabel = new TextView(this);
        YugenTheme.styleText(mDayLabel, 10.5f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        mDayLabel.setLetterSpacing(0.12f);
        YugenTheme.addRedAccentBar(mDayLabel);
        dateBlock.addView(mDayLabel);

        LinearLayout mainRow = new LinearLayout(this);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        mainRow.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams mainRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mainRowLp.topMargin = YugenTheme.dp(this, 2f);
        dateBlock.addView(mainRow, mainRowLp);

        mBigDate = new TextView(this);
        YugenTheme.styleText(mBigDate, 46f, YugenTheme.TEXT, YugenTheme.dot(this));
        mBigDate.setIncludeFontPadding(false);
        mainRow.addView(mBigDate);

        mMonthYear = new TextView(this);
        YugenTheme.styleText(mMonthYear, 17f, YugenTheme.TEXT, YugenTheme.dot(this));
        mMonthYear.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams monthLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        monthLp.leftMargin = YugenTheme.dp(this, 14f);
        monthLp.bottomMargin = YugenTheme.dp(this, 7f);
        mainRow.addView(mMonthYear, monthLp);

        // Navigation controls
        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView todayBtn = new TextView(this);
        todayBtn.setText("TODAY");
        YugenTheme.styleText(todayBtn, 9.5f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        todayBtn.setPadding(YugenTheme.dp(this, 8f), YugenTheme.dp(this, 12f),
                YugenTheme.dp(this, 8f), YugenTheme.dp(this, 12f));
        todayBtn.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            mSelectedDate.setTimeInMillis(System.currentTimeMillis());
            mDisplayYear = mToday.get(Calendar.YEAR);
            mDisplayMonth = mToday.get(Calendar.MONTH);
            if (mMonthView != null) {
                mMonthView.setMonth(mDisplayYear, mDisplayMonth, true);
                mMonthView.setSelectedDate(mSelectedDate);
            }
            updateCalendarHeader();
            updateWeekHeader();
            if (mWeekView != null) {
                mWeekView.setWeekData(mSelectedDate, YugenTheme.weekStart(this), mWeekEvents);
            }
            loadCurrentData();
        });
        YugenTheme.applyPressAnimation(todayBtn);
        navRow.addView(todayBtn);

        YugenIconView prev = new YugenIconView(this);
        prev.setIcon(YugenIconView.Icon.CHEVRON_LEFT);
        prev.setIconColor(YugenTheme.TEXT);
        prev.setPadding(YugenTheme.dp(this, 10f), YugenTheme.dp(this, 10f),
                YugenTheme.dp(this, 10f), YugenTheme.dp(this, 10f));
        prev.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            navigatePeriod(-1);
        });
        YugenTheme.applyPressAnimation(prev);
        navRow.addView(prev, new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 42f), YugenTheme.dp(this, 42f)));

        YugenIconView next = new YugenIconView(this);
        next.setIcon(YugenIconView.Icon.CHEVRON_RIGHT);
        next.setIconColor(YugenTheme.TEXT);
        next.setPadding(YugenTheme.dp(this, 10f), YugenTheme.dp(this, 10f),
                YugenTheme.dp(this, 10f), YugenTheme.dp(this, 10f));
        next.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            navigatePeriod(1);
        });
        YugenTheme.applyPressAnimation(next);
        navRow.addView(next, new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 42f), YugenTheme.dp(this, 42f)));

        top.addView(navRow);
        header.addView(top);

        // Mode toggle row
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams modeRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        modeRowLp.topMargin = YugenTheme.dp(this, 10f);

        mModeMonth = new TextView(this);
        mModeMonth.setText("MONTH");
        mModeMonth.setPadding(YugenTheme.dp(this, 2f), YugenTheme.dp(this, 6f),
                YugenTheme.dp(this, 16f), YugenTheme.dp(this, 6f));
        mModeMonth.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            if (mCalendarMode != MODE_MONTH) {
                mCalendarMode = MODE_MONTH;
                mPendingEnterDirection = -1;
                renderCurrentTab();
            }
        });
        YugenTheme.applyPressAnimation(mModeMonth);
        modeRow.addView(mModeMonth);

        mModeWeek = new TextView(this);
        mModeWeek.setText("WEEK");
        mModeWeek.setPadding(YugenTheme.dp(this, 2f), YugenTheme.dp(this, 6f),
                YugenTheme.dp(this, 16f), YugenTheme.dp(this, 6f));
        mModeWeek.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            if (mCalendarMode != MODE_WEEK) {
                mCalendarMode = MODE_WEEK;
                mPendingEnterDirection = 1;
                renderCurrentTab();
            }
        });
        YugenTheme.applyPressAnimation(mModeWeek);
        modeRow.addView(mModeWeek);
        header.addView(modeRow, modeRowLp);
        return header;
    }

    private void navigatePeriod(int delta) {
        if (mCalendarMode == MODE_MONTH) {
            if (mMonthView != null) {
                mMonthView.shiftMonth(delta);
            }
        } else {
            mSelectedDate.add(Calendar.DAY_OF_MONTH, delta * 7);
            updateCalendarHeader();
            updateWeekHeader();
            loadCurrentData();
        }
    }

    private void updateCalendarHeader() {
        if (mBigDate == null) return;
        boolean isToday = YugenTheme.dayKey(mSelectedDate) == YugenTheme.dayKey(mToday);
        String dayName = new SimpleDateFormat("EEEE", Locale.getDefault())
                .format(mSelectedDate.getTime()).toUpperCase(Locale.getDefault());
        String newDayLabel = isToday ? "TODAY  ·  " + dayName : dayName;
        if (!newDayLabel.equals(mLastDayLabel)) {
            mLastDayLabel = newDayLabel;
            mDayLabel.setText(newDayLabel);
            mDayLabel.setAlpha(0.4f);
            mDayLabel.animate().alpha(1f).setDuration(220L).start();
        }
        String newBigDate = String.valueOf(mSelectedDate.get(Calendar.DAY_OF_MONTH));
        if (!newBigDate.equals(mLastBigDate)) {
            mLastBigDate = newBigDate;
            mBigDate.setText(newBigDate);
            mBigDate.setScaleX(0.82f);
            mBigDate.setScaleY(0.82f);
            mBigDate.setAlpha(0.3f);
            mBigDate.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260L)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                    .start();
        }
        String newMonthYear = YugenTheme.formatMonthYear(mDisplayYear, mDisplayMonth);
        if (!newMonthYear.equals(mLastMonthYear)) {
            mLastMonthYear = newMonthYear;
            mMonthYear.setText(newMonthYear);
            mMonthYear.setTranslationY(YugenTheme.dp(this, 6f));
            mMonthYear.setAlpha(0.3f);
            mMonthYear.animate().translationY(0f).alpha(1f).setDuration(240L)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
        if (mModeMonth != null) {
            boolean month = mCalendarMode == MODE_MONTH;
            YugenTheme.styleText(mModeMonth, 10.5f,
                    month ? YugenTheme.TEXT : YugenTheme.SECONDARY, YugenTheme.dot(this));
            YugenTheme.styleText(mModeWeek, 10.5f,
                    month ? YugenTheme.SECONDARY : YugenTheme.TEXT, YugenTheme.dot(this));
            mModeMonth.setLetterSpacing(0.08f);
            mModeWeek.setLetterSpacing(0.08f);
            YugenTheme.setRedDot(mModeMonth, month);
            YugenTheme.setRedDot(mModeWeek, !month);
        }
    }

    private void updateWeekHeader() {
        if (mWeekHeaderDayLabels.isEmpty()) return;
        Calendar weekStart = weekStartFor(mSelectedDate);
        int todayKey = YugenTheme.dayKey(mToday);
        int selectedKey = YugenTheme.dayKey(mSelectedDate);
        for (int i = 0; i < 7; i++) {
            Calendar day = (Calendar) weekStart.clone();
            day.add(Calendar.DAY_OF_MONTH, i);
            int key = YugenTheme.dayKey(day);
            String dayName = new SimpleDateFormat("EEE", Locale.getDefault())
                    .format(day.getTime()).toUpperCase(Locale.getDefault());
            mWeekHeaderDayLabels.get(i).setText(dayName);
            TextView dateView = mWeekHeaderDateLabels.get(i);
            dateView.setText(String.valueOf(day.get(Calendar.DAY_OF_MONTH)));
            int color = key == todayKey ? Color.BLACK : (key == selectedKey
                    ? YugenTheme.TEXT : YugenTheme.SECONDARY);
            dateView.setTextColor(color);
            if (key == todayKey) {
                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(YugenTheme.TEXT);
                dateView.setBackground(circle);
            } else if (key == selectedKey) {
                GradientDrawable ring = new GradientDrawable();
                ring.setShape(GradientDrawable.OVAL);
                ring.setColor(Color.TRANSPARENT);
                ring.setStroke(YugenTheme.dp(this, 1f), YugenTheme.TEXT);
                dateView.setBackground(ring);
            } else {
                dateView.setBackground(null);
            }
        }
    }

    private Calendar weekStartFor(Calendar date) {
        Calendar c = YugenTheme.startOfDay(date);
        int startDay = YugenTheme.weekStart(this);
        while (c.get(Calendar.DAY_OF_WEEK) != startDay) {
            c.add(Calendar.DAY_OF_MONTH, -1);
        }
        return c;
    }

    private void updateSelectedDayAgenda() {
        if (mSelectedAgenda == null) return;
        int key = YugenTheme.dayKey(mSelectedDate);
        List<YugenCalendar> dayEvents = new ArrayList<>();
        for (YugenCalendar event : mMonthEvents) {
            if (key >= event.startDayKey() && key <= event.endDayKey()) {
                dayEvents.add(event);
            }
        }
        if (mSelectedDayHeader != null) {
            String date = new SimpleDateFormat("EEE, d MMM", Locale.getDefault())
                    .format(mSelectedDate.getTime()).toUpperCase(Locale.getDefault());
            String count = dayEvents.size() == 1 ? "1 EVENT" : dayEvents.size() + " EVENTS";
            mSelectedDayHeader.setText(date + "   ·   " + count);
        }
        mSelectedAgenda.setEmptyText("NO EVENTS ON THIS DAY");
        mSelectedAgenda.setEvents(dayEvents);
    }

    // ------------------------------------------------------------------
    // Agenda page
    // ------------------------------------------------------------------

    private void buildAgendaPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(YugenTheme.BG);
        page.addView(buildSimpleHeader("AGENDA", "UPCOMING EVENTS  ·  SEARCH"));

        LinearLayout searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setPadding(YugenTheme.dp(this, 18f), YugenTheme.dp(this, 4f),
                YugenTheme.dp(this, 18f), YugenTheme.dp(this, 10f));
        YugenIconView searchIcon = new YugenIconView(this);
        searchIcon.setIcon(YugenIconView.Icon.SEARCH);
        searchIcon.setIconColor(YugenTheme.RED);
        searchBox.addView(searchIcon, new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 19f), YugenTheme.dp(this, 19f)));
        mSearchInput = new EditText(this);
        mSearchInput.setBackground(null);
        mSearchInput.setHint("SEARCH EVENTS");
        mSearchInput.setHintTextColor(YugenTheme.TERTIARY);
        mSearchInput.setTextColor(YugenTheme.TEXT);
        mSearchInput.setTypeface(YugenTheme.dot(this));
        mSearchInput.setTextSize(14f);
        mSearchInput.setSingleLine(true);
        mSearchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        mSearchInput.setInputType(InputType.TYPE_CLASS_TEXT);
        mSearchInput.setText(mSearchQuery);
        mSearchInput.setPadding(YugenTheme.dp(this, 10f), YugenTheme.dp(this, 8f),
                0, YugenTheme.dp(this, 8f));
        searchBox.addView(mSearchInput, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        mSearchClear = new YugenIconView(this);
        ((YugenIconView) mSearchClear).setIcon(YugenIconView.Icon.CLOSE);
        ((YugenIconView) mSearchClear).setIconColor(YugenTheme.SECONDARY);
        mSearchClear.setPadding(YugenTheme.dp(this, 8f), YugenTheme.dp(this, 8f),
                YugenTheme.dp(this, 8f), YugenTheme.dp(this, 8f));
        mSearchClear.setVisibility(mSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
        mSearchClear.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            mSearchInput.setText("");
        });
        YugenTheme.applyPressAnimation(mSearchClear);
        searchBox.addView(mSearchClear, new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 34f), YugenTheme.dp(this, 34f)));
        page.addView(searchBox);

        View divider = new View(this);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divLp.leftMargin = YugenTheme.dp(this, 18f);
        divLp.rightMargin = YugenTheme.dp(this, 18f);
        page.addView(divider, divLp);

        mAgendaView = new YugenAgendaView(this);
        mAgendaView.setEmptyText(mSearchQuery.trim().isEmpty()
                ? "NO UPCOMING EVENTS" : "NO MATCHING EVENTS");
        mAgendaView.setListener(this::openEvent);
        page.addView(mAgendaView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        mSearchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                mSearchQuery = s == null ? "" : s.toString();
                boolean empty = mSearchQuery.trim().isEmpty();
                if (mSearchClear != null) {
                    mSearchClear.setVisibility(mSearchQuery.isEmpty()
                            ? View.GONE : View.VISIBLE);
                }
                mSearchHandler.removeCallbacksAndMessages(null);
                if (mAgendaView != null) {
                    mAgendaView.setEmptyText(empty
                            ? "NO UPCOMING EVENTS" : "SEARCHING…");
                    mAgendaView.setEvents(new ArrayList<>());
                }
                mSearchHandler.postDelayed(() -> loadCurrentData(), 240);
            }
        });
        mMainContainer.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private View buildSimpleHeader(String titleText, String subtitleText) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(YugenTheme.dp(this, 20f), YugenTheme.dp(this, 18f),
                YugenTheme.dp(this, 20f), YugenTheme.dp(this, 12f));
        TextView title = new TextView(this);
        title.setText(titleText);
        YugenTheme.styleText(title, 28f, YugenTheme.TEXT, YugenTheme.dot(this));
        title.setLetterSpacing(0.08f);
        YugenTheme.addRedAccentBar(title);
        header.addView(title);
        TextView sub = new TextView(this);
        sub.setText(subtitleText);
        YugenTheme.styleText(sub, 9.5f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        sub.setLetterSpacing(0.1f);
        sub.setPadding(0, YugenTheme.dp(this, 5f), 0, 0);
        header.addView(sub);
        return header;
    }

    // ------------------------------------------------------------------
    // Settings page
    // ------------------------------------------------------------------

    private void buildSettingsPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(YugenTheme.BG);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(0, 0, 0, YugenTheme.dp(this, 96f));
        scroll.addView(container, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        LinearLayout header = (LinearLayout) buildSimpleHeader("SETTINGS", "YUGEN CALENDAR");
        container.addView(header);

        addSettingsSection(container, "APPEARANCE");
        String startView = YugenTheme.startView(this);
        String startLabel = "month".equals(startView) ? "MONTH"
                : ("week".equals(startView) ? "WEEK" : "AGENDA");
        addSettingsRow(container, "DEFAULT VIEW", "Where calendar opens", startLabel,
                v -> showChoice("DEFAULT VIEW", new String[] { "MONTH", "WEEK", "AGENDA" },
                        "month".equals(startView) ? 0 : ("week".equals(startView) ? 1 : 2),
                        (which) -> {
                            String value = which == 0 ? "month" : (which == 1 ? "week" : "agenda");
                            YugenTheme.setStartView(this, value);
                            mCalendarMode = "week".equals(value) ? MODE_WEEK : MODE_MONTH;
                            renderCurrentTab();
                        }));

        addSettingsRow(container, "DOT-MATRIX TYPOGRAPHY",
                "Use dot-matrix font for dates, titles and labels",
                YugenTheme.useDotMatrix(this) ? "ON" : "OFF",
                v -> {
                    YugenTheme.prefs(this).edit().putBoolean(YugenTheme.PREF_DOT_MATRIX,
                            !YugenTheme.useDotMatrix(this)).apply();
                    renderCurrentTab();
                });
        addSettingsRow(container, "THEME", "AMOLED black monochrome", "BLACK", null);

        addSettingsSection(container, "CALENDAR");
        int weekStart = YugenTheme.weekStart(this);
        String firstDay = weekStart == Calendar.SUNDAY ? "SUNDAY"
                : (weekStart == Calendar.SATURDAY ? "SATURDAY" : "MONDAY");
        addSettingsRow(container, "FIRST DAY OF WEEK", "Start of week in calendar views", firstDay,
                v -> showChoice("FIRST DAY OF WEEK",
                        new String[] { "SUNDAY", "MONDAY", "SATURDAY" },
                        weekStart == Calendar.SUNDAY ? 0 : (weekStart == Calendar.MONDAY ? 1 : 2),
                        (which) -> {
                            YugenTheme.setWeekStart(this, which == 0 ? Calendar.SUNDAY
                                    : (which == 1 ? Calendar.MONDAY : Calendar.SATURDAY));
                            renderCurrentTab();
                        }));

        String timePref = YugenTheme.prefs(this).getString(YugenTheme.PREF_TIME_FORMAT, "system");
        String timeLabel = "24".equals(timePref) ? "24-HOUR"
                : ("12".equals(timePref) ? "12-HOUR" : "SYSTEM DEFAULT");
        addSettingsRow(container, "TIME FORMAT", "Clock format for event times", timeLabel,
                v -> showChoice("TIME FORMAT",
                        new String[] { "SYSTEM DEFAULT", "12-HOUR", "24-HOUR" },
                        "12".equals(timePref) ? 1 : ("24".equals(timePref) ? 2 : 0),
                        (which) -> {
                            YugenTheme.prefs(this).edit().putString(YugenTheme.PREF_TIME_FORMAT,
                                    which == 0 ? "system" : (which == 1 ? "12" : "24")).apply();
                            renderCurrentTab();
                        }));

        List<YugenProvider.CalendarInfo> calendars = hasCalendarPermission()
                ? YugenProvider.queryCalendars(this) : new ArrayList<>();
        YugenProvider.CalendarInfo defaultCal = YugenProvider.defaultCalendar(this);
        addSettingsRow(container, "DEFAULT CALENDAR",
                calendars.size() + " calendars available",
                defaultCal == null ? "NONE" : defaultCal.label(),
                v -> {
                    if (calendars.isEmpty()) {
                        Toast.makeText(this, "No calendars found", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String[] labels = new String[calendars.size()];
                    int checked = 0;
                    for (int i = 0; i < calendars.size(); i++) {
                        labels[i] = calendars.get(i).label();
                        if (defaultCal != null && calendars.get(i).id == defaultCal.id) checked = i;
                    }
                    YugenDialog.choice(this, "DEFAULT CALENDAR", labels, checked, which -> {
                        YugenProvider.CalendarInfo chosen = calendars.get(which);
                        YugenTheme.prefs(this).edit()
                                .putLong(YugenTheme.PREF_CALENDAR_ID, chosen.id)
                                .putString(YugenTheme.PREF_LEGACY_DEFAULT_CALENDAR,
                                        chosen.ownerAccount != null
                                                && !chosen.ownerAccount.isEmpty()
                                                ? chosen.ownerAccount : chosen.accountName)
                                .apply();
                        renderCurrentTab();
                    });
                });

        int duration = YugenTheme.defaultDurationMinutes(this);
        addSettingsRow(container, "DEFAULT EVENT DURATION", "Used for new events", duration + " MIN",
                v -> showChoice("DEFAULT EVENT DURATION",
                        new String[] { "30 MINUTES", "45 MINUTES", "1 HOUR", "90 MINUTES", "2 HOURS" },
                        duration == 30 ? 0 : (duration == 45 ? 1 : (duration == 60 ? 2
                                : (duration == 90 ? 3 : 4))),
                        (which) -> {
                            int[] values = new int[] { 30, 45, 60, 90, 120 };
                            YugenTheme.prefs(this).edit().putInt(
                                    YugenTheme.PREF_DURATION, values[which]).apply();
                            renderCurrentTab();
                        }));

        addSettingsSection(container, "NOTIFICATIONS");
        int reminder = YugenTheme.defaultReminderMinutes(this);
        addSettingsRow(container, "DEFAULT REMINDER", "Reminder for new events",
                reminderLabel(reminder),
                v -> showChoice("DEFAULT REMINDER",
                        new String[] { "NONE", "AT TIME OF EVENT", "10 MINUTES BEFORE",
                                "30 MINUTES BEFORE", "1 HOUR BEFORE", "1 DAY BEFORE" },
                        reminder < 0 ? 0 : (reminder == 0 ? 1 : (reminder == 10 ? 2
                                : (reminder == 30 ? 3 : (reminder == 60 ? 4 : 5)))),
                        (which) -> {
                            int[] values = new int[] { -1, 0, 10, 30, 60, 1440 };
                            YugenTheme.prefs(this).edit()
                                    .putInt(YugenTheme.PREF_REMINDER, values[which])
                                    .putString(YugenTheme.PREF_LEGACY_REMINDER,
                                            String.valueOf(values[which]))
                                    .apply();
                            renderCurrentTab();
                        }));
        addSettingsRow(container, "EVENT NOTIFICATIONS", "Show reminder notifications",
                YugenTheme.notificationsEnabled(this) ? "ON" : "OFF",
                v -> {
                    boolean next = !YugenTheme.notificationsEnabled(this);
                    YugenTheme.prefs(this).edit()
                            .putBoolean(YugenTheme.PREF_NOTIFICATIONS, next)
                            .putBoolean(YugenTheme.PREF_LEGACY_ALERTS, next)
                            .apply();
                    renderCurrentTab();
                });

        addSettingsSection(container, "GENERAL");
        String syncSummary;
        if (hasCalendarPermission()) {
            int accounts = 0;
            List<String> seen = new ArrayList<>();
            for (YugenProvider.CalendarInfo info : calendars) {
                if (info.accountName != null && !info.accountName.isEmpty()
                        && !seen.contains(info.accountName)) {
                    seen.add(info.accountName);
                    accounts++;
                }
            }
            syncSummary = calendars.size() + " calendars · " + accounts + " accounts";
        } else {
            syncSummary = "Permission required";
        }
        addSettingsRow(container, "CALENDAR SYNC", syncSummary, "",
                v -> {
                    if (hasCalendarPermission()) {
                        startActivity(new Intent(this,
                                com.yugen.calendar.selectcalendars.SelectVisibleCalendarsActivity.class));
                    } else {
                        requestPermissions(new String[] {
                                Manifest.permission.READ_CALENDAR,
                                Manifest.permission.WRITE_CALENDAR
                        }, REQ_PERMISSIONS);
                    }
                });
        String version = "1.0";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        final String finalVersion = version;
        addSettingsRow(container, "ABOUT YUGEN CALENDAR", "App information",
                "V" + version,
                v -> startActivity(new Intent(this, YugenAboutActivity.class)));

        mMainContainer.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setFabVisible(false);
    }

    private String reminderLabel(int reminder) {
        if (reminder < 0) return "NONE";
        if (reminder == 0) return "AT TIME";
        if (reminder % 1440 == 0) return (reminder / 1440) + " DAY";
        if (reminder % 60 == 0) return (reminder / 60) + " HOUR";
        return reminder + " MIN";
    }

    private interface ChoiceCallback {
        void onChosen(int which);
    }

    private void showChoice(String title, String[] options, int checked, ChoiceCallback callback) {
        YugenDialog.choice(this, title, options, checked, which -> {
            callback.onChosen(which);
            renderCurrentTab();
        });
    }

    private void addSettingsSection(LinearLayout container, String title) {
        TextView section = new TextView(this);
        section.setText(title);
        YugenTheme.styleText(section, 10.5f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        section.setLetterSpacing(0.12f);
        YugenTheme.addRedAccentBar(section);
        section.setPadding(YugenTheme.dp(this, 20f), YugenTheme.dp(this, 20f),
                YugenTheme.dp(this, 20f), YugenTheme.dp(this, 6f));
        container.addView(section);
        addSettingsDivider(container);
    }

    private void addSettingsRow(LinearLayout container, String title, String summary,
            String value, View.OnClickListener click) {
        Context context = this;
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(YugenTheme.dp(context, 20f), YugenTheme.dp(context, 13f),
                YugenTheme.dp(context, 20f), YugenTheme.dp(context, 13f));
        if (click != null) {
            row.setClickable(true);
            row.setOnClickListener(v -> {
                YugenTheme.haptic(v);
                click.onClick(v);
            });
            YugenTheme.applyPressAnimation(row);
        }
        LinearLayout left = new LinearLayout(context);
        left.setOrientation(LinearLayout.VERTICAL);
        row.addView(left, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView titleView = new TextView(context);
        titleView.setText(title);
        YugenTheme.styleText(titleView, 12.5f, YugenTheme.TEXT, YugenTheme.dot(context));
        titleView.setLetterSpacing(0.04f);
        left.addView(titleView);
        if (summary != null && !summary.isEmpty()) {
            TextView summaryView = new TextView(context);
            summaryView.setText(summary);
            YugenTheme.styleText(summaryView, 11.5f, YugenTheme.SECONDARY,
                    YugenTheme.body(context));
            summaryView.setPadding(0, YugenTheme.dp(context, 3f), 0, 0);
            left.addView(summaryView);
        }
        if (value != null && !value.isEmpty()) {
            TextView valueView = new TextView(context);
            valueView.setText(value);
            YugenTheme.styleText(valueView, 11f, YugenTheme.TEXT, YugenTheme.dot(context));
            valueView.setPadding(YugenTheme.dp(context, 12f), 0, 0, 0);
            valueView.setGravity(Gravity.END);
            row.addView(valueView);
        }
        container.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        addSettingsDivider(container);
    }

    private void addSettingsDivider(LinearLayout container) {
        View divider = new View(this);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = YugenTheme.dp(this, 20f);
        lp.rightMargin = YugenTheme.dp(this, 20f);
        container.addView(divider, lp);
    }

    // ------------------------------------------------------------------
    // Data loading
    // ------------------------------------------------------------------

    private void loadCurrentData() {
        if (!hasCalendarPermission()) return;
        final int token = mLoadToken.incrementAndGet();
        final int tab = mTab;
        final int mode = mCalendarMode;
        final int displayYear = mDisplayYear;
        final int displayMonth = mDisplayMonth;
        final long selectedMillis = mSelectedDate.getTimeInMillis();
        final String searchQuery = mSearchQuery;
        mExecutor.execute(() -> {
            List<YugenCalendar> result;
            if (tab == TAB_CALENDAR && mode == MODE_MONTH) {
                Calendar first = Calendar.getInstance();
                first.clear();
                first.set(displayYear, displayMonth, 1);
                int weekStart = YugenTheme.weekStart(this);
                while (first.get(Calendar.DAY_OF_WEEK) != weekStart) {
                    first.add(Calendar.DAY_OF_MONTH, -1);
                }
                long start = first.getTimeInMillis();
                first.add(Calendar.DAY_OF_MONTH, 42);
                long end = first.getTimeInMillis();
                result = YugenProvider.queryInstances(this, start, end, null);
            } else if (tab == TAB_CALENDAR && mode == MODE_WEEK) {
                Calendar selected = Calendar.getInstance();
                selected.setTimeInMillis(selectedMillis);
                Calendar start = weekStartFor(selected);
                long startMillis = start.getTimeInMillis();
                start.add(Calendar.DAY_OF_MONTH, 7);
                result = YugenProvider.queryInstances(this, startMillis,
                        start.getTimeInMillis(), null);
            } else if (tab == TAB_AGENDA) {
                if (searchQuery == null || searchQuery.trim().isEmpty()) {
                    long start = YugenTheme.startOfDayMillis(System.currentTimeMillis());
                    Calendar end = YugenTheme.startOfDay(System.currentTimeMillis());
                    end.add(Calendar.DAY_OF_YEAR, 365);
                    result = YugenProvider.queryInstances(this, start,
                            end.getTimeInMillis(), null);
                } else {
                    long start = YugenTheme.utcMidnightMillis(1970, 0, 1);
                    long end = YugenTheme.utcMidnightMillis(2100, 0, 1);
                    result = YugenProvider.queryInstances(this, start, end, searchQuery);
                }
            } else {
                result = null;
            }
            mMainHandler.post(() -> {
                if (token != mLoadToken.get()) return;
                applyLoadedData(tab, mode, result);
            });
        });
    }

    private void applyLoadedData(int tab, int mode, List<YugenCalendar> result) {
        if (result == null) return;
        if (tab == TAB_CALENDAR && mode == MODE_MONTH) {
            mMonthEvents = result;
            if (mMonthView != null) {
                mMonthView.setEvents(result);
                mMonthView.setAlpha(0.72f);
                mMonthView.animate().alpha(1f).setDuration(220L)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
            updateSelectedDayAgenda();
        } else if (tab == TAB_CALENDAR && mode == MODE_WEEK) {
            mWeekEvents = result;
            if (mWeekView != null) {
                mWeekView.setWeekData(mSelectedDate, YugenTheme.weekStart(this), result);
                mWeekView.setAlpha(0.72f);
                mWeekView.animate().alpha(1f).setDuration(220L)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
            updateWeekHeader();
        } else if (tab == TAB_AGENDA) {
            mAgendaEvents = result;
            if (mAgendaView != null) {
                mAgendaView.setEmptyText(mSearchQuery.trim().isEmpty()
                        ? "NO UPCOMING EVENTS" : "NO MATCHING EVENTS");
                mAgendaView.setEvents(result);
            }
        }
    }

    // ------------------------------------------------------------------
    // Event actions
    // ------------------------------------------------------------------

    private void createEventForSelected() {
        Calendar start;
        if (YugenTheme.dayKey(mSelectedDate) == YugenTheme.dayKey(mToday)) {
            start = Calendar.getInstance();
            int minute = start.get(Calendar.MINUTE);
            int add = ((30 - minute % 30) % 30);
            start.add(Calendar.MINUTE, add);
            start.set(Calendar.SECOND, 0);
            start.set(Calendar.MILLISECOND, 0);
        } else {
            start = YugenTheme.startOfDay(mSelectedDate);
            start.set(Calendar.HOUR_OF_DAY, 9);
        }
        openEventEditor(-1, start.getTimeInMillis(), 0, 0, false);
    }

    private void openEventEditor(long eventId, long dayOrStartMillis, int hour, int minute,
            boolean useSlot) {
        Intent intent = new Intent(this, YugenEventEditorActivity.class);
        if (eventId >= 0) {
            intent.putExtra(YugenEventEditorActivity.EXTRA_EVENT_ID, eventId);
        } else {
            long startMillis;
            if (useSlot) {
                Calendar c = Calendar.getInstance();
                c.setTimeInMillis(dayOrStartMillis);
                c.set(Calendar.HOUR_OF_DAY, hour);
                c.set(Calendar.MINUTE, minute);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                startMillis = c.getTimeInMillis();
            } else if (hour == 0 && minute == 0 && dayOrStartMillis != 0
                    && !isDayStartMillis(dayOrStartMillis)) {
                startMillis = dayOrStartMillis;
            } else {
                startMillis = dayOrStartMillis;
            }
            intent.putExtra(YugenEventEditorActivity.EXTRA_START, startMillis);
        }
        startActivity(intent);
    }

    private boolean isDayStartMillis(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.HOUR_OF_DAY) == 0 && c.get(Calendar.MINUTE) == 0;
    }

    private void openEvent(YugenCalendar event) {
        Intent intent = new Intent(this, YugenEventDetailActivity.class);
        intent.putExtra(YugenEventDetailActivity.EXTRA_EVENT_ID, event.eventId);
        intent.putExtra(YugenEventDetailActivity.EXTRA_BEGIN, event.begin);
        intent.putExtra(YugenEventDetailActivity.EXTRA_END, event.end);
        startActivity(intent);
    }
}
