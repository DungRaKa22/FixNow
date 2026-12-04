package com.fixnow.app.ui.common;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;

import com.fixnow.app.R;

/**
 * Custom heads-up floating notification banner for FixNow.
 * Slides down from the top of android.R.id.content, supports optional pill CTA,
 * tap-to-dismiss, swipe-up dismissal, auto-dismiss after 4.5s, and automatic
 * persistence into NotificationInboxStore.
 */
public final class FixNowBanner {

    public enum Type {
        INFO,
        SUCCESS,
        WARNING,
        QUOTE,
        JOB
    }

    private static final String BANNER_VIEW_TAG = "fixnow_heads_up_banner_view";
    private static final long AUTO_DISMISS_DELAY_MS = 4_500L;
    private static final long ENTER_ANIM_MS = 280L;
    private static final long EXIT_ANIM_MS = 220L;
    private static final int TOP_MARGIN_DP = 10;
    private static final int ELEVATION_DP = 14;

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private FixNowBanner() {
        // Utility class
    }

    public static void show(
            @Nullable Activity activity,
            @Nullable Type type,
            @Nullable String title,
            @Nullable String message
    ) {
        show(activity, type, title, message, null, null);
    }

    public static void show(
            @Nullable Activity activity,
            @Nullable Type type,
            @Nullable String title,
            @Nullable String message,
            @Nullable String actionText,
            @Nullable Runnable onAction
    ) {
        if (activity == null) {
            return;
        }
        Type resolvedType = type != null ? type : Type.INFO;
        String safeTitle = title != null ? title.trim() : "";
        String safeMessage = message != null ? message.trim() : "";
        if (safeTitle.isEmpty() && safeMessage.isEmpty()) {
            return;
        }

        // Persist automatically to local notification inbox
        NotificationInboxStore.addNotification(
                activity.getApplicationContext(),
                safeTitle,
                safeMessage,
                resolvedType.name(),
                null
        );

        Runnable showTask = () -> showOnMainThread(
                activity,
                resolvedType,
                safeTitle,
                safeMessage,
                actionText,
                onAction
        );
        if (Looper.myLooper() == Looper.getMainLooper()) {
            showTask.run();
        } else {
            MAIN_HANDLER.post(showTask);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private static void showOnMainThread(
            @NonNull Activity activity,
            @NonNull Type type,
            @NonNull String title,
            @NonNull String message,
            @Nullable String actionText,
            @Nullable Runnable onAction
    ) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        ViewGroup contentRoot = activity.findViewById(android.R.id.content);
        if (contentRoot == null) {
            return;
        }

        removeExistingBanner(contentRoot);

        View bannerView = LayoutInflater.from(activity)
                .inflate(R.layout.view_fixnow_banner, contentRoot, false);
        bannerView.setTag(BANNER_VIEW_TAG);

        View cardContainer = bannerView.findViewById(R.id.bannerCardContainer);
        View stripeView = bannerView.findViewById(R.id.viewBannerStripe);
        FrameLayout iconBg = bannerView.findViewById(R.id.flBannerIconBg);
        ImageView ivIcon = bannerView.findViewById(R.id.ivBannerIcon);
        TextView tvTitle = bannerView.findViewById(R.id.tvBannerTitle);
        TextView tvMessage = bannerView.findViewById(R.id.tvBannerMessage);
        TextView btnAction = bannerView.findViewById(R.id.btnBannerAction);

        applyStyle(activity, type, stripeView, iconBg, ivIcon, btnAction);

        tvTitle.setText(title);
        tvTitle.setVisibility(title.isEmpty() ? View.GONE : View.VISIBLE);
        tvMessage.setText(message);
        tvMessage.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);

        float elevationPx = dpToPx(activity, ELEVATION_DP);
        ViewCompat.setElevation(bannerView, elevationPx);
        ViewCompat.setTranslationZ(bannerView, elevationPx);

        int topOverlapInset = resolveTopOverlapInset(contentRoot);
        int topMarginPx = topOverlapInset + dpToPx(activity, TOP_MARGIN_DP);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
        );
        params.topMargin = topMarginPx;

        float slideOffsetPx = dpToPx(activity, 120);
        bannerView.setAlpha(0f);
        bannerView.setTranslationY(-slideOffsetPx);

        contentRoot.addView(bannerView, params);

        final boolean[] dismissed = {false};
        Runnable autoDismiss = () -> dismissBanner(bannerView, slideOffsetPx, dismissed);
        bannerView.setTag(R.id.fixnowBannerWrapper, autoDismiss);

        bannerView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
                // No-op
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                MAIN_HANDLER.removeCallbacks(autoDismiss);
                v.animate().cancel();
            }
        });

        boolean hasActionText = actionText != null && !actionText.trim().isEmpty();
        if (hasActionText) {
            btnAction.setText(actionText.trim());
            btnAction.setVisibility(View.VISIBLE);
            btnAction.setOnClickListener(v -> {
                MAIN_HANDLER.removeCallbacks(autoDismiss);
                dismissBanner(bannerView, slideOffsetPx, dismissed);
                if (onAction != null) {
                    onAction.run();
                }
            });
        } else if (onAction != null) {
            btnAction.setText(R.string.notify_banner_default_action);
            btnAction.setVisibility(View.VISIBLE);
            btnAction.setOnClickListener(v -> {
                MAIN_HANDLER.removeCallbacks(autoDismiss);
                dismissBanner(bannerView, slideOffsetPx, dismissed);
                onAction.run();
            });
        } else {
            btnAction.setVisibility(View.GONE);
        }

        // Support tap-to-dismiss and smooth swipe-up dismissal
        final int touchSlop = ViewConfiguration.get(activity).getScaledTouchSlop();
        final float dismissThresholdPx = dpToPx(activity, 28);
        cardContainer.setOnTouchListener(new View.OnTouchListener() {
            private float downRawY = 0f;
            private boolean isDragging = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawY = event.getRawY();
                        isDragging = false;
                        MAIN_HANDLER.removeCallbacks(autoDismiss);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float deltaY = event.getRawY() - downRawY;
                        if (Math.abs(deltaY) > touchSlop) {
                            isDragging = true;
                        }
                        if (deltaY < 0f) {
                            bannerView.setTranslationY(deltaY);
                            float progress = Math.min(1f, Math.abs(deltaY) / (dismissThresholdPx * 3f));
                            bannerView.setAlpha(Math.max(0.25f, 1f - progress * 0.7f));
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        float totalDeltaY = event.getRawY() - downRawY;
                        if (!isDragging) {
                            v.performClick();
                            dismissBanner(bannerView, slideOffsetPx, dismissed);
                        } else if (totalDeltaY <= -dismissThresholdPx) {
                            dismissBanner(bannerView, slideOffsetPx, dismissed);
                        } else {
                            bannerView.animate()
                                    .translationY(0f)
                                    .alpha(1f)
                                    .setDuration(180L)
                                    .start();
                            MAIN_HANDLER.postDelayed(autoDismiss, AUTO_DISMISS_DELAY_MS);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        bannerView.animate()
                                .translationY(0f)
                                .alpha(1f)
                                .setDuration(180L)
                                .start();
                        MAIN_HANDLER.postDelayed(autoDismiss, AUTO_DISMISS_DELAY_MS);
                        return true;
                    default:
                        return false;
                }
            }
        });

        bannerView.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(ENTER_ANIM_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        MAIN_HANDLER.postDelayed(autoDismiss, AUTO_DISMISS_DELAY_MS);
    }

    private static void applyStyle(
            @NonNull Context context,
            @NonNull Type type,
            @NonNull View stripeView,
            @NonNull FrameLayout iconBg,
            @NonNull ImageView ivIcon,
            @NonNull TextView btnAction
    ) {
        @DrawableRes int stripeRes;
        @DrawableRes int iconCircleRes;
        @DrawableRes int iconRes;
        @ColorRes int iconTintRes = 0;
        @ColorRes int ctaTintRes;

        switch (type) {
            case SUCCESS:
                stripeRes = R.drawable.bg_fixnow_banner_stripe_success;
                iconCircleRes = R.drawable.bg_fixnow_icon_circle_success;
                iconRes = R.drawable.ic_check_circle;
                iconTintRes = R.color.pill_success_fg;
                ctaTintRes = R.color.tertiary_container;
                break;
            case WARNING:
                stripeRes = R.drawable.bg_fixnow_banner_stripe_warning;
                iconCircleRes = R.drawable.bg_fixnow_icon_circle_warning;
                iconRes = R.drawable.ic_warning_triangle;
                iconTintRes = R.color.pill_warning_fg;
                ctaTintRes = R.color.secondary_container;
                break;
            case QUOTE:
                stripeRes = R.drawable.bg_fixnow_banner_stripe_quote;
                iconCircleRes = R.drawable.bg_fixnow_icon_circle_quote;
                iconRes = R.drawable.ic_mascot_fixbot_wave;
                ctaTintRes = R.color.secondary_container;
                break;
            case JOB:
                stripeRes = R.drawable.bg_fixnow_banner_stripe_job;
                iconCircleRes = R.drawable.bg_fixnow_icon_circle_job;
                iconRes = R.drawable.ic_mascot_fixbot_radar;
                ctaTintRes = R.color.primary;
                break;
            case INFO:
            default:
                stripeRes = R.drawable.bg_fixnow_banner_stripe_info;
                iconCircleRes = R.drawable.bg_fixnow_icon_circle_info;
                iconRes = R.drawable.ic_info_circle;
                iconTintRes = R.color.primary;
                ctaTintRes = R.color.primary;
                break;
        }

        stripeView.setBackgroundResource(stripeRes);
        iconBg.setBackgroundResource(iconCircleRes);
        ivIcon.setImageResource(iconRes);
        if (iconTintRes != 0) {
            ImageViewCompat.setImageTintList(
                    ivIcon,
                    ColorStateList.valueOf(ContextCompat.getColor(context, iconTintRes))
            );
        } else {
            ImageViewCompat.setImageTintList(ivIcon, null);
        }

        ViewCompat.setBackgroundTintList(
                btnAction,
                ColorStateList.valueOf(ContextCompat.getColor(context, ctaTintRes))
        );
    }

    private static void removeExistingBanner(@NonNull ViewGroup contentRoot) {
        for (int i = contentRoot.getChildCount() - 1; i >= 0; i--) {
            View child = contentRoot.getChildAt(i);
            if (BANNER_VIEW_TAG.equals(child.getTag())) {
                Object pending = child.getTag(R.id.fixnowBannerWrapper);
                if (pending instanceof Runnable) {
                    MAIN_HANDLER.removeCallbacks((Runnable) pending);
                }
                child.animate().cancel();
                contentRoot.removeViewAt(i);
            }
        }
    }

    private static void dismissBanner(
            @NonNull View bannerView,
            float slideOffsetPx,
            @NonNull boolean[] dismissed
    ) {
        if (dismissed[0]) {
            return;
        }
        dismissed[0] = true;
        Object pending = bannerView.getTag(R.id.fixnowBannerWrapper);
        if (pending instanceof Runnable) {
            MAIN_HANDLER.removeCallbacks((Runnable) pending);
        }
        if (!ViewCompat.isAttachedToWindow(bannerView)) {
            return;
        }
        bannerView.animate()
                .translationY(-slideOffsetPx)
                .alpha(0f)
                .setDuration(EXIT_ANIM_MS)
                .withEndAction(() -> {
                    if (bannerView.getParent() instanceof ViewGroup) {
                        ((ViewGroup) bannerView.getParent()).removeView(bannerView);
                    }
                })
                .start();
    }

    private static int resolveTopOverlapInset(@NonNull View contentRoot) {
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(contentRoot);
        if (insets == null) {
            return 0;
        }
        Insets statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars());
        if (statusBars.top <= 0) {
            return 0;
        }
        int[] loc = new int[2];
        contentRoot.getLocationOnScreen(loc);
        return Math.max(0, statusBars.top - loc[1]);
    }

    private static int dpToPx(@NonNull Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                context.getResources().getDisplayMetrics()
        ));
    }
}
