package com.fixnow.app.utils;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import com.fixnow.app.R;

/**
 * Shared micro-interaction and motion helpers for FixNow.
 * Provides spring press feedback, AI laser scan sweeps, skeleton shimmer pulses,
 * technician radar ripples, and standard slide transitions.
 */
public final class UiMotionHelper {

    private static final float PRESS_SCALE = 0.97f;
    private static final long PRESS_DOWN_MS = 90L;
    private static final long PRESS_UP_MS = 160L;

    private static final long LASER_SWEEP_MS = 1500L;
    private static final long SHIMMER_PULSE_MS = 750L;
    private static final long RADAR_RIPPLE_MS = 1600L;

    private UiMotionHelper() {
        // Utility class
    }

    /**
     * Attaches subtle tactile press-scale micro-interaction without consuming click events.
     */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachPressScale(View view) {
        if (view == null) {
            return;
        }
        view.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) {
                return false;
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate()
                        .scaleX(PRESS_SCALE)
                        .scaleY(PRESS_SCALE)
                        .setDuration(PRESS_DOWN_MS)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(PRESS_UP_MS)
                        .setInterpolator(new OvershootInterpolator(1.2f))
                        .start();
            }
            return false;
        });
    }

    /**
     * Starts a vertical back-and-forth AI laser scan animation inside containerView.
     */
    public static ObjectAnimator startLaserScanAnimation(View scanLineView, View containerView) {
        if (scanLineView == null) {
            return null;
        }
        scanLineView.setVisibility(View.VISIBLE);
        scanLineView.setTranslationY(0f);

        float density = scanLineView.getResources() != null
                ? scanLineView.getResources().getDisplayMetrics().density
                : 1f;
        float fallbackTravel = 200f * density;
        float initialTravel = computeLaserTravel(scanLineView, containerView, fallbackTravel);

        ObjectAnimator animator = ObjectAnimator.ofFloat(scanLineView, View.TRANSLATION_Y, 0f, initialTravel);
        animator.setDuration(LASER_SWEEP_MS);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());

        if (containerView != null && containerView.getHeight() <= 0) {
            containerView.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                           int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    int measuredHeight = bottom - top;
                    if (measuredHeight > 0) {
                        v.removeOnLayoutChangeListener(this);
                        float updatedTravel = computeLaserTravel(scanLineView, containerView, fallbackTravel);
                        if (animator.isStarted() || animator.isRunning()) {
                            animator.setFloatValues(0f, updatedTravel);
                        }
                    }
                }
            });
        }

        animator.start();
        return animator;
    }

    private static float computeLaserTravel(View scanLineView, View containerView, float fallbackTravel) {
        if (containerView == null || containerView.getHeight() <= 0) {
            return fallbackTravel;
        }
        int lineHeight = scanLineView.getHeight();
        int available = containerView.getHeight() - containerView.getPaddingTop()
                - containerView.getPaddingBottom() - lineHeight;
        return Math.max(24f, available);
    }

    /**
     * Stops the AI laser scan animation and hides the scan line.
     */
    public static void stopLaserScanAnimation(ObjectAnimator animator, View scanLineView) {
        if (animator != null) {
            animator.cancel();
        }
        if (scanLineView != null) {
            scanLineView.setTranslationY(0f);
            scanLineView.setVisibility(View.GONE);
        }
    }

    /**
     * Starts a gentle alpha breathing pulse for skeleton loading containers.
     */
    public static ObjectAnimator startShimmerPulse(View shimmerContainer) {
        if (shimmerContainer == null) {
            return null;
        }
        shimmerContainer.setAlpha(1.0f);
        ObjectAnimator animator = ObjectAnimator.ofFloat(shimmerContainer, View.ALPHA, 1.0f, 0.42f);
        animator.setDuration(SHIMMER_PULSE_MS);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.start();
        return animator;
    }

    /**
     * Stops the skeleton shimmer pulse and restores full alpha.
     */
    public static void stopShimmerPulse(ObjectAnimator animator, View shimmerContainer) {
        if (animator != null) {
            animator.cancel();
        }
        if (shimmerContainer != null) {
            shimmerContainer.setAlpha(1.0f);
        }
    }

    /**
     * Starts an expanding, fading concentric radar ripple on ringView.
     */
    public static AnimatorSet startRadarRipple(View ringView) {
        if (ringView == null) {
            return null;
        }
        ringView.setVisibility(View.VISIBLE);
        ringView.setScaleX(0.6f);
        ringView.setScaleY(0.6f);
        ringView.setAlpha(0.85f);

        ObjectAnimator scaleX = ObjectAnimator.ofFloat(ringView, View.SCALE_X, 0.6f, 1.85f);
        scaleX.setRepeatCount(ValueAnimator.INFINITE);
        scaleX.setRepeatMode(ValueAnimator.RESTART);

        ObjectAnimator scaleY = ObjectAnimator.ofFloat(ringView, View.SCALE_Y, 0.6f, 1.85f);
        scaleY.setRepeatCount(ValueAnimator.INFINITE);
        scaleY.setRepeatMode(ValueAnimator.RESTART);

        ObjectAnimator alpha = ObjectAnimator.ofFloat(ringView, View.ALPHA, 0.85f, 0.0f);
        alpha.setRepeatCount(ValueAnimator.INFINITE);
        alpha.setRepeatMode(ValueAnimator.RESTART);

        AnimatorSet set = new AnimatorSet();
        set.setDuration(RADAR_RIPPLE_MS);
        set.setInterpolator(new DecelerateInterpolator());
        set.playTogether(scaleX, scaleY, alpha);
        set.start();
        return set;
    }

    /**
     * Stops the radar ripple animation and resets view transform properties.
     */
    public static void stopRadarRipple(AnimatorSet animator, View ringView) {
        if (animator != null) {
            animator.cancel();
        }
        if (ringView != null) {
            ringView.setScaleX(1.0f);
            ringView.setScaleY(1.0f);
            ringView.setAlpha(1.0f);
        }
    }

    /**
     * Applies forward horizontal slide transition after startActivity().
     */
    @SuppressWarnings("deprecation")
    public static void applyForwardTransition(Activity activity) {
        if (activity == null) {
            return;
        }
        activity.overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
    }

    /**
     * Applies backward horizontal slide transition after finish().
     */
    @SuppressWarnings("deprecation")
    public static void applyBackTransition(Activity activity) {
        if (activity == null) {
            return;
        }
        activity.overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }
}
