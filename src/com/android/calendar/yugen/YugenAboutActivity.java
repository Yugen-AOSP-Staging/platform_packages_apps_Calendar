package com.yugen.calendar.yugen;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Full-page About screen for Yugen Calendar. */
public class YugenAboutActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        YugenTheme.applyWindow(this);
        buildUi();
    }

    private void buildUi() {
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
        TextView title = new TextView(this);
        title.setText("ABOUT");
        YugenTheme.styleText(title, 17f, YugenTheme.TEXT, YugenTheme.dot(this));
        title.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = YugenTheme.dp(this, 4f);
        header.addView(title, titleLp);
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
        content.setPadding(YugenTheme.dp(this, 20f), YugenTheme.dp(this, 22f),
                YugenTheme.dp(this, 20f), YugenTheme.dp(this, 112f));
        scroll.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        // Hero
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(this);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(YugenTheme.RED);
        barBg.setCornerRadius(YugenTheme.dp(this, 2f));
        bar.setBackground(barBg);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 4f), YugenTheme.dp(this, 38f));
        barLp.rightMargin = YugenTheme.dp(this, 14f);
        hero.addView(bar, barLp);
        LinearLayout heroText = new LinearLayout(this);
        heroText.setOrientation(LinearLayout.VERTICAL);
        hero.addView(heroText, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView appName = new TextView(this);
        appName.setText("YUGEN CALENDAR");
        YugenTheme.styleText(appName, 24f, YugenTheme.TEXT, YugenTheme.dot(this));
        appName.setLetterSpacing(0.06f);
        heroText.addView(appName);
        TextView tagline = new TextView(this);
        tagline.setText("Native calendar for Yugen ROM");
        YugenTheme.styleText(tagline, 11.5f, YugenTheme.SECONDARY, YugenTheme.body(this));
        tagline.setPadding(0, YugenTheme.dp(this, 5f), 0, 0);
        heroText.addView(tagline);
        content.addView(hero, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        String versionName = "17";
        long versionCode = 37;
        try {
            android.content.pm.PackageInfo info = getPackageManager()
                    .getPackageInfo(getPackageName(), 0);
            if (info.versionName != null) versionName = info.versionName;
            if (Build.VERSION.SDK_INT >= 28) versionCode = info.getLongVersionCode();
        } catch (PackageManager.NameNotFoundException ignored) {
        }

        addAccentDivider(content);
        addInfoRow(content, "VERSION", "v" + versionName + "  ·  build " + versionCode);
        addInfoRow(content, "PACKAGE", getPackageName());
        addInfoRow(content, "PLATFORM", "Android " + Build.VERSION.RELEASE
                + "  ·  API " + Build.VERSION.SDK_INT);
        addInfoRow(content, "CALENDAR ENGINE", "Android Calendar Provider");
        addInfoRow(content, "DESIGN LANGUAGE", "AMOLED Black  ·  Monochrome");

        addAccentDivider(content);
        TextView footer = new TextView(this);
        footer.setText("CLEAN, CALM, CONSIDERED.");
        YugenTheme.styleText(footer, 10.5f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        footer.setLetterSpacing(0.12f);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, YugenTheme.dp(this, 30f), 0, 0);
        content.addView(footer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        YugenTheme.animateIn(content, 0L);
    }

    private void addAccentDivider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(YugenTheme.DIVIDER);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        lineLp.topMargin = YugenTheme.dp(this, 26f);
        parent.addView(line, lineLp);
    }

    private void addInfoRow(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, YugenTheme.dp(this, 18f), 0, 0);
        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(YugenTheme.RED);
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                YugenTheme.dp(this, 6f), YugenTheme.dp(this, 6f));
        dotLp.rightMargin = YugenTheme.dp(this, 8f);
        labelRow.addView(dot, dotLp);
        TextView labelView = new TextView(this);
        labelView.setText(label);
        YugenTheme.styleText(labelView, 10f, YugenTheme.SECONDARY, YugenTheme.dot(this));
        labelView.setLetterSpacing(0.1f);
        labelRow.addView(labelView);
        row.addView(labelRow);
        TextView valueView = new TextView(this);
        valueView.setText(value);
        YugenTheme.styleText(valueView, 14.5f, YugenTheme.TEXT, YugenTheme.body(this));
        valueView.setPadding(0, YugenTheme.dp(this, 6f), 0, 0);
        row.addView(valueView);
        parent.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        YugenTheme.animateIn(row, Math.min(parent.getChildCount(), 8) * 26L);
        View divider = new View(this);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divLp.topMargin = YugenTheme.dp(this, 18f);
        parent.addView(divider, divLp);
    }
}
