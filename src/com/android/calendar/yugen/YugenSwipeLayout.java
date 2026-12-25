package com.yugen.calendar.yugen;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;

/** Horizontal page swipe container with live drag feedback. */
public class YugenSwipeLayout extends FrameLayout {
    public interface Listener {
        /** direction +1 = next page (swipe left), -1 = previous page (swipe right). */
        boolean onPageSwipe(int direction);
    }

    private Listener mListener;
    private final int mTouchSlop;
    private final int mMinFling;
    private float mDownX;
    private float mDownY;
    private float mLastX;
    private boolean mDragging;
    private VelocityTracker mVelocity;

    public YugenSwipeLayout(Context context) {
        super(context);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        mMinFling = YugenTheme.dp(context, 420f);
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            mDownX = ev.getX();
            mDownY = ev.getY();
            mLastX = mDownX;
            mDragging = false;
            if (mVelocity != null) mVelocity.recycle();
            mVelocity = VelocityTracker.obtain();
            mVelocity.addMovement(ev);
            View child = getChildAt(0);
            if (child != null) {
                child.animate().cancel();
                child.setTranslationX(0f);
                child.setAlpha(1f);
            }
            return false;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (mVelocity != null) mVelocity.addMovement(ev);
            float dx = ev.getX() - mDownX;
            float dy = ev.getY() - mDownY;
            if (!mDragging && Math.abs(dx) > mTouchSlop
                    && Math.abs(dx) > Math.abs(dy) * 1.35f) {
                mDragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            mLastX = ev.getX();
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (mVelocity != null) mVelocity.addMovement(ev);
        View child = getChildAt(0);
        switch (action) {
            case MotionEvent.ACTION_MOVE:
                if (mDragging && child != null) {
                    float dx = ev.getX() - mDownX;
                    float width = Math.max(1f, getWidth());
                    child.setTranslationX(dx * 0.82f);
                    float fade = Math.min(0.35f, Math.abs(dx) / width * 0.55f);
                    child.setAlpha(1f - fade);
                    mLastX = ev.getX();
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mDragging && child != null) {
                    float dx = ev.getX() - mDownX;
                    float vx = 0f;
                    if (mVelocity != null) {
                        mVelocity.computeCurrentVelocity(1000);
                        vx = mVelocity.getXVelocity();
                    }
                    int direction = dx < 0 ? 1 : -1;
                    boolean farEnough = Math.abs(dx) > getWidth() * 0.18f;
                    boolean fastEnough = Math.abs(vx) > mMinFling;
                    mDragging = false;
                    if (action == MotionEvent.ACTION_UP
                            && (farEnough || fastEnough)
                            && mListener != null
                            && mListener.onPageSwipe(direction)) {
                        return true;
                    }
                    bounceBack(child);
                    return true;
                }
                break;
            default:
                break;
        }
        return super.onTouchEvent(ev);
    }

    public void bounceBack(View child) {
        if (child == null) return;
        child.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(240L)
                .setInterpolator(new OvershootInterpolator(0.9f))
                .start();
    }
}
