package com.yugen.calendar.yugen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** Minimal monochrome icon set drawn in code for a consistent Nothing-inspired look. */
public class YugenIconView extends View {
    public enum Icon {
        PLUS, CHEVRON_LEFT, CHEVRON_RIGHT, CALENDAR, AGENDA, SEARCH, SETTINGS,
        BACK, EDIT, TRASH, LOCATION, CLOCK, TODAY, CLOSE
    }

    private Icon mIcon = Icon.PLUS;
    private int mColor = Color.WHITE;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public YugenIconView(Context context) {
        this(context, null);
    }

    public YugenIconView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeCap(Paint.Cap.ROUND);
        mPaint.setStrokeJoin(Paint.Join.ROUND);
        mPaint.setStrokeWidth(YugenTheme.dp(context, 2f));
        setFocusable(false);
        setClickable(false);
    }

    public void setIcon(Icon icon) {
        mIcon = icon;
        invalidate();
    }

    public void setIconColor(int color) {
        mColor = color;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int defaultSize = YugenTheme.dp(getContext(), 24f);
        int w = resolveSize(defaultSize, widthMeasureSpec);
        int h = resolveSize(defaultSize, heightMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        mPaint.setColor(mColor);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(Math.max(YugenTheme.dp(getContext(), 1.8f),
                Math.min(getWidth(), getHeight()) * 0.085f));
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) * 0.34f;
        switch (mIcon) {
            case PLUS:
                canvas.drawLine(cx - r, cy, cx + r, cy, mPaint);
                canvas.drawLine(cx, cy - r, cx, cy + r, mPaint);
                break;
            case CHEVRON_LEFT:
                canvas.drawLine(cx + r * 0.45f, cy - r, cx - r * 0.45f, cy, mPaint);
                canvas.drawLine(cx - r * 0.45f, cy, cx + r * 0.45f, cy + r, mPaint);
                break;
            case CHEVRON_RIGHT:
                canvas.drawLine(cx - r * 0.45f, cy - r, cx + r * 0.45f, cy, mPaint);
                canvas.drawLine(cx + r * 0.45f, cy, cx - r * 0.45f, cy + r, mPaint);
                break;
            case CALENDAR:
                RectF rect = new RectF(cx - r, cy - r * 0.85f, cx + r, cy + r);
                canvas.drawRoundRect(rect, r * 0.22f, r * 0.22f, mPaint);
                canvas.drawLine(cx - r, cy - r * 0.35f, cx + r, cy - r * 0.35f, mPaint);
                canvas.drawLine(cx - r * 0.45f, cy - r * 1.1f, cx - r * 0.45f, cy - r * 0.6f, mPaint);
                canvas.drawLine(cx + r * 0.45f, cy - r * 1.1f, cx + r * 0.45f, cy - r * 0.6f, mPaint);
                canvas.drawPoint(cx - r * 0.45f, cy + r * 0.25f, dotPaint());
                canvas.drawPoint(cx, cy + r * 0.25f, dotPaint());
                canvas.drawPoint(cx + r * 0.45f, cy + r * 0.25f, dotPaint());
                break;
            case AGENDA:
                canvas.drawLine(cx - r, cy - r * 0.7f, cx + r, cy - r * 0.7f, mPaint);
                canvas.drawLine(cx - r, cy, cx + r, cy, mPaint);
                canvas.drawLine(cx - r, cy + r * 0.7f, cx + r * 0.35f, cy + r * 0.7f, mPaint);
                break;
            case SEARCH:
                canvas.drawCircle(cx - r * 0.25f, cy - r * 0.25f, r * 0.72f, mPaint);
                canvas.drawLine(cx + r * 0.35f, cy + r * 0.35f, cx + r, cy + r, mPaint);
                break;
            case SETTINGS:
                canvas.drawCircle(cx, cy, r * 0.42f, mPaint);
                canvas.drawCircle(cx, cy, r * 0.92f, mPaint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 4 * i;
                    float x1 = cx + (float) (Math.cos(a) * r * 0.9f);
                    float y1 = cy + (float) (Math.sin(a) * r * 0.9f);
                    float x2 = cx + (float) (Math.cos(a) * r * 1.15f);
                    float y2 = cy + (float) (Math.sin(a) * r * 1.15f);
                    canvas.drawLine(x1, y1, x2, y2, mPaint);
                }
                break;
            case BACK:
                canvas.drawLine(cx + r * 0.7f, cy - r, cx - r * 0.35f, cy, mPaint);
                canvas.drawLine(cx - r * 0.35f, cy, cx + r * 0.7f, cy + r, mPaint);
                canvas.drawLine(cx + r * 0.7f, cy, cx - r * 0.7f, cy, mPaint);
                break;
            case EDIT:
                Path p = new Path();
                p.moveTo(cx - r, cy + r);
                p.lineTo(cx - r * 0.7f, cy + r * 0.25f);
                p.lineTo(cx + r * 0.55f, cy - r);
                p.lineTo(cx + r, cy - r * 0.55f);
                p.lineTo(cx - r * 0.25f, cy + r * 0.7f);
                p.close();
                canvas.drawPath(p, mPaint);
                break;
            case TRASH:
                canvas.drawLine(cx - r, cy - r * 0.6f, cx + r, cy - r * 0.6f, mPaint);
                canvas.drawLine(cx - r * 0.45f, cy - r, cx + r * 0.45f, cy - r, mPaint);
                RectF bin = new RectF(cx - r * 0.72f, cy - r * 0.6f, cx + r * 0.72f, cy + r);
                canvas.drawRoundRect(bin, r * 0.12f, r * 0.12f, mPaint);
                canvas.drawLine(cx - r * 0.25f, cy - r * 0.2f, cx - r * 0.25f, cy + r * 0.55f, mPaint);
                canvas.drawLine(cx + r * 0.25f, cy - r * 0.2f, cx + r * 0.25f, cy + r * 0.55f, mPaint);
                break;
            case LOCATION:
                Path pin = new Path();
                pin.addCircle(cx, cy - r * 0.35f, r * 0.55f, Path.Direction.CW);
                canvas.drawCircle(cx, cy - r * 0.35f, r * 0.55f, mPaint);
                canvas.drawCircle(cx, cy - r * 0.35f, r * 0.18f, dotPaint());
                canvas.drawLine(cx - r * 0.38f, cy, cx, cy + r, mPaint);
                canvas.drawLine(cx + r * 0.38f, cy, cx, cy + r, mPaint);
                break;
            case CLOCK:
                canvas.drawCircle(cx, cy, r, mPaint);
                canvas.drawLine(cx, cy, cx, cy - r * 0.55f, mPaint);
                canvas.drawLine(cx, cy, cx + r * 0.42f, cy + r * 0.15f, mPaint);
                break;
            case TODAY:
                canvas.drawCircle(cx, cy, r, mPaint);
                canvas.drawCircle(cx, cy, r * 0.22f, dotPaint());
                break;
            case CLOSE:
                canvas.drawLine(cx - r * 0.75f, cy - r * 0.75f, cx + r * 0.75f, cy + r * 0.75f, mPaint);
                canvas.drawLine(cx + r * 0.75f, cy - r * 0.75f, cx - r * 0.75f, cy + r * 0.75f, mPaint);
                break;
            default:
                break;
        }
    }

    private Paint dotPaint() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(mColor);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(Math.max(YugenTheme.dp(getContext(), 2.6f),
                Math.min(getWidth(), getHeight()) * 0.09f));
        return p;
    }
}
