package com.yugen.calendar.yugen;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Custom Yugen-styled dialogs: AMOLED black, dot-matrix headings, white text and red accents. */
public final class YugenDialog {
    public interface OnChoice {
        void onChosen(int which);
    }

    public interface OnInput {
        void onInput(String text);
    }

    private YugenDialog() {}

    public static void choice(Context context, String title, String[] options, int checked,
            OnChoice callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = createRoot(context);
        root.addView(createTitle(context, title));

        View divider = new View(context);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        root.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout optionList = new LinearLayout(context);
        optionList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(optionList, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(YugenTheme.dp(context, 4f), YugenTheme.dp(context, 14f),
                    YugenTheme.dp(context, 4f), YugenTheme.dp(context, 14f));
            row.setBackgroundColor(Color.TRANSPARENT);
            row.setClickable(true);
            row.setOnClickListener(v -> {
                YugenTheme.haptic(v);
                dialog.dismiss();
                if (callback != null) callback.onChosen(index);
            });
            TextView label = new TextView(context);
            label.setText(options[i]);
            YugenTheme.styleText(label, 12.5f, YugenTheme.TEXT, YugenTheme.dot(context));
            label.setLetterSpacing(0.04f);
            row.addView(label, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            if (i == checked) {
                View dot = new View(context);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(YugenTheme.RED);
                dot.setBackground(dotBg);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                        YugenTheme.dp(context, 7f), YugenTheme.dp(context, 7f));
                dotLp.leftMargin = YugenTheme.dp(context, 10f);
                row.addView(dot, dotLp);
            }
            optionList.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            if (i < options.length - 1) {
                View d = new View(context);
                d.setBackgroundColor(YugenTheme.DIVIDER);
                optionList.addView(d, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 1));
            }
        }
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout buttonRow = new LinearLayout(context);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.END);
        buttonRow.setPadding(0, YugenTheme.dp(context, 8f), 0, 0);
        TextView cancel = createButton(context, "CANCEL", YugenTheme.SECONDARY);
        cancel.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            dialog.dismiss();
        });
        buttonRow.addView(cancel);
        root.addView(buttonRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        show(dialog, root);
    }

    public static void confirm(Context context, String title, String message, String positive,
            String negative, Runnable onPositive, Runnable onNegative, boolean destructive) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = createRoot(context);
        root.addView(createTitle(context, title));

        View divider = new View(context);
        divider.setBackgroundColor(YugenTheme.DIVIDER);
        root.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));

        TextView body = new TextView(context);
        body.setText(message);
        YugenTheme.styleText(body, 13f, YugenTheme.SECONDARY, YugenTheme.body(context));
        body.setLineSpacing(YugenTheme.dp(context, 2f), 1f);
        body.setPadding(0, YugenTheme.dp(context, 16f), 0, YugenTheme.dp(context, 10f));
        root.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout buttonRow = new LinearLayout(context);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.END);
        if (negative != null) {
            TextView neg = createButton(context, negative, YugenTheme.SECONDARY);
            neg.setOnClickListener(v -> {
                YugenTheme.haptic(v);
                dialog.dismiss();
                if (onNegative != null) onNegative.run();
            });
            buttonRow.addView(neg);
        }
        TextView pos = createButton(context, positive,
                destructive ? YugenTheme.RED : YugenTheme.TEXT);
        pos.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            dialog.dismiss();
            if (onPositive != null) onPositive.run();
        });
        buttonRow.addView(pos);
        root.addView(buttonRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        show(dialog, root);
    }

    public static void input(Context context, String title, String hint, String initial,
            OnInput callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = createRoot(context);
        root.addView(createTitle(context, title));

        EditText input = new EditText(context);
        input.setBackground(null);
        input.setHint(hint);
        input.setHintTextColor(YugenTheme.TERTIARY);
        input.setTextColor(YugenTheme.TEXT);
        input.setText(initial == null ? "" : initial);
        input.setTypeface(YugenTheme.body(context));
        input.setTextSize(15f);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setPadding(0, YugenTheme.dp(context, 16f), 0, YugenTheme.dp(context, 12f));
        root.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        View divider = new View(context);
        divider.setBackgroundColor(YugenTheme.RED);
        root.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, YugenTheme.dp(context, 1.5f)));

        LinearLayout buttonRow = new LinearLayout(context);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.END);
        buttonRow.setPadding(0, YugenTheme.dp(context, 8f), 0, 0);
        TextView cancel = createButton(context, "CANCEL", YugenTheme.SECONDARY);
        cancel.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            dialog.dismiss();
        });
        buttonRow.addView(cancel);
        TextView ok = createButton(context, "OK", YugenTheme.TEXT);
        ok.setOnClickListener(v -> {
            YugenTheme.haptic(v);
            String value = input.getText().toString().trim();
            dialog.dismiss();
            if (callback != null) callback.onInput(value);
        });
        buttonRow.addView(ok);
        root.addView(buttonRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        show(dialog, root);
    }

    private static LinearLayout createRoot(Context context) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0A0A0A);
        bg.setCornerRadius(YugenTheme.dp(context, 18f));
        bg.setStroke(YugenTheme.dp(context, 1f), YugenTheme.DIVIDER);
        root.setBackground(bg);
        root.setPadding(YugenTheme.dp(context, 20f), YugenTheme.dp(context, 18f),
                YugenTheme.dp(context, 20f), YugenTheme.dp(context, 14f));
        return root;
    }

    private static View createTitle(Context context, String title) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, 0, YugenTheme.dp(context, 14f));
        View bar = new View(context);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(YugenTheme.RED);
        barBg.setCornerRadius(YugenTheme.dp(context, 1.5f));
        bar.setBackground(barBg);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                YugenTheme.dp(context, 3f), YugenTheme.dp(context, 14f));
        barLp.rightMargin = YugenTheme.dp(context, 9f);
        row.addView(bar, barLp);
        TextView titleView = new TextView(context);
        titleView.setText(title);
        YugenTheme.styleText(titleView, 13f, YugenTheme.TEXT, YugenTheme.dot(context));
        titleView.setLetterSpacing(0.08f);
        row.addView(titleView);
        return row;
    }

    private static TextView createButton(Context context, String text, int color) {
        TextView button = new TextView(context);
        button.setText(text);
        YugenTheme.styleText(button, 11.5f, color, YugenTheme.dot(context));
        button.setLetterSpacing(0.1f);
        button.setPadding(YugenTheme.dp(context, 14f), YugenTheme.dp(context, 12f),
                YugenTheme.dp(context, 6f), YugenTheme.dp(context, 10f));
        button.setClickable(true);
        return button;
    }

    private static void show(Dialog dialog, View content) {
        FrameLayout outer = new FrameLayout(dialog.getContext());
        outer.setBackgroundColor(Color.TRANSPARENT);
        int margin = YugenTheme.dp(dialog.getContext(), 22f);
        outer.setPadding(margin, 0, margin, 0);
        outer.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(outer);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.72f;
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            window.setAttributes(lp);
        }
        dialog.show();
        content.setScaleX(0.92f);
        content.setScaleY(0.92f);
        content.setAlpha(0f);
        content.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(210L)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
    }
}
