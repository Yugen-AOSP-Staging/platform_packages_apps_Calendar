package com.yugen.calendar.yugen;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;

/** Draws a lightweight blurred snapshot of the content behind the floating nav pill. */
public class YugenBlurView extends View {
    private static final int DOWNSCALE = 8;
    private static final int BLUR_RADIUS = 4;

    private final View mSource;
    private final Paint mBitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path mClipPath = new Path();
    private final RectF mClipRect = new RectF();
    private final Rect mSrcRect = new Rect();
    private final Rect mDstRect = new Rect();
    private final int[] mSrcLoc = new int[2];
    private final int[] mThisLoc = new int[2];
    private Bitmap mBitmap;
    private long mLastInvalidate;
    private boolean mListening;

    private final ViewTreeObserver.OnPreDrawListener mPreDrawListener =
            new ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    long now = SystemClock.uptimeMillis();
                    if (now - mLastInvalidate > 90) {
                        mLastInvalidate = now;
                        invalidate();
                    }
                    return true;
                }
            };

    public YugenBlurView(Context context, View source) {
        super(context);
        mSource = source;
        setWillNotDraw(false);
        setBackgroundColor(0x00000000);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!mListening && mSource != null) {
            mSource.getViewTreeObserver().addOnPreDrawListener(mPreDrawListener);
            mSource.getViewTreeObserver().addOnScrollChangedListener(this::invalidate);
            mListening = true;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mListening && mSource != null) {
            ViewTreeObserver observer = mSource.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnPreDrawListener(mPreDrawListener);
            }
            mListening = false;
        }
        if (mBitmap != null) {
            mBitmap.recycle();
            mBitmap = null;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || mSource == null) return;

        int bw = Math.max(1, w / DOWNSCALE);
        int bh = Math.max(1, h / DOWNSCALE);
        if (mBitmap == null || mBitmap.isRecycled()
                || mBitmap.getWidth() != bw || mBitmap.getHeight() != bh) {
            if (mBitmap != null) mBitmap.recycle();
            mBitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        }

        getLocationInWindow(mThisLoc);
        mSource.getLocationInWindow(mSrcLoc);
        float relX = mThisLoc[0] - mSrcLoc[0];
        float relY = mThisLoc[1] - mSrcLoc[1];
        float scale = 1f / DOWNSCALE;

        Canvas bitmapCanvas = new Canvas(mBitmap);
        bitmapCanvas.scale(scale, scale);
        bitmapCanvas.translate(-relX, -relY);
        mSource.draw(bitmapCanvas);
        bitmapCanvas.setBitmap(null);

        blurBitmap(mBitmap);

        float radius = YugenTheme.dp(getContext(), 32f);
        mClipRect.set(0f, 0f, w, h);
        mClipPath.reset();
        mClipPath.addRoundRect(mClipRect, radius, radius, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(mClipPath);
        mSrcRect.set(0, 0, bw, bh);
        mDstRect.set(0, 0, w, h);
        canvas.drawBitmap(mBitmap, mSrcRect, mDstRect, mBitmapPaint);
        // Subtle dark tint keeps the pill readable over bright content.
        canvas.drawColor(0x0D000000);
        canvas.restore();
    }

    private static void blurBitmap(Bitmap bitmap) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
        int[] temp = new int[pixels.length];
        for (int pass = 0; pass < 2; pass++) {
            horizontalBlur(pixels, temp, w, h, BLUR_RADIUS);
            verticalBlur(temp, pixels, w, h, BLUR_RADIUS);
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
    }

    private static void horizontalBlur(int[] src, int[] dst, int w, int h, int radius) {
        int div = radius * 2 + 1;
        for (int y = 0; y < h; y++) {
            int r = 0, g = 0, b = 0, a = 0;
            int base = y * w;
            for (int i = -radius; i <= radius; i++) {
                int c = src[base + clamp(i, 0, w - 1)];
                a += (c >>> 24) & 0xff;
                r += (c >> 16) & 0xff;
                g += (c >> 8) & 0xff;
                b += c & 0xff;
            }
            for (int x = 0; x < w; x++) {
                dst[base + x] = ((a / div) << 24) | ((r / div) << 16)
                        | ((g / div) << 8) | (b / div);
                int out = src[base + clamp(x - radius, 0, w - 1)];
                int in = src[base + clamp(x + radius + 1, 0, w - 1)];
                a += ((in >>> 24) & 0xff) - ((out >>> 24) & 0xff);
                r += ((in >> 16) & 0xff) - ((out >> 16) & 0xff);
                g += ((in >> 8) & 0xff) - ((out >> 8) & 0xff);
                b += (in & 0xff) - (out & 0xff);
            }
        }
    }

    private static void verticalBlur(int[] src, int[] dst, int w, int h, int radius) {
        int div = radius * 2 + 1;
        for (int x = 0; x < w; x++) {
            int r = 0, g = 0, b = 0, a = 0;
            for (int i = -radius; i <= radius; i++) {
                int c = src[clamp(i, 0, h - 1) * w + x];
                a += (c >>> 24) & 0xff;
                r += (c >> 16) & 0xff;
                g += (c >> 8) & 0xff;
                b += c & 0xff;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = ((a / div) << 24) | ((r / div) << 16)
                        | ((g / div) << 8) | (b / div);
                int out = src[clamp(y - radius, 0, h - 1) * w + x];
                int in = src[clamp(y + radius + 1, 0, h - 1) * w + x];
                a += ((in >>> 24) & 0xff) - ((out >>> 24) & 0xff);
                r += ((in >> 16) & 0xff) - ((out >> 16) & 0xff);
                g += ((in >> 8) & 0xff) - ((out >> 8) & 0xff);
                b += (in & 0xff) - (out & 0xff);
            }
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
