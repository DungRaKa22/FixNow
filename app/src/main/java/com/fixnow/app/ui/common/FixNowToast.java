package com.fixnow.app.ui.common;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;

import com.fixnow.app.R;

/**
 * Custom branded floating pill toast for FixNow.
 * Attaches cleanly to android.R.id.content without using deprecated Toast.setView(),
 * replaces any active pill without stacking, and remains non-blocking for Espresso tests.
 */
public final class FixNowToast {

    private static final String TOAST_VIEW_TAG = "fixnow_floating_toast_view";
    private static final long AUTO_DISMISS_DELAY_MS = 2_600L;
    private static final long ENTER_ANIM_MS = 220L;
    private static final long EXIT_ANIM_MS = 180L;
    private static final int BOTTOM_MARGIN_DP = 76;
    private static final int HORIZONTAL_MARGIN_DP = 20;
    private static final int ELEVATION_DP = 12;

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private enum Style {
        SUCCESS(R.drawable.bg_fixnow_toast_success, R.drawable.ic_check_circle, R.color.pill_success_fg, R.color.pill_success_fg),
        ERROR(R.drawable.bg_fixnow_toast_error, R.drawable.ic_error_circle, R.color.pill_danger_fg, R.color.pill_danger_fg),
        WARNING(R.drawable.bg_fixnow_toast_warning, R.drawable.ic_warning_triangle, R.color.pill_warning_fg, R.color.pill_warning_fg),
        INFO(R.drawable.bg_fixnow_toast_info, R.drawable.ic_info_circle, R.color.primary, R.color.text_primary);

        @DrawableRes final int backgroundRes;
        @DrawableRes final int iconRes;
        @ColorRes final int iconTintRes;
        @ColorRes final int textColorRes;

        Style(
                @DrawableRes int backgroundRes,
                @DrawableRes int iconRes,
                @ColorRes int iconTintRes,
                @ColorRes int textColorRes
        ) {
            this.backgroundRes = backgroundRes;
            this.iconRes = iconRes;
            this.iconTintRes = iconTintRes;
            this.textColorRes = textColorRes;
        }
    }

    private FixNowToast() {
        // Utility class
    }

    public static void showSuccess(@Nullable Context context, @Nullable String message) {
        show(context, message, Style.SUCCESS);
    }

    public static void showError(@Nullable Context context, @Nullable String message) {
        show(context, message, Style.ERROR);
    }

    public static void showWarning(@Nullable Context context, @Nullable String message) {
        show(context, message, Style.WARNING);
    }

    public static void showInfo(@Nullable Context context, @Nullable String message) {
        show(context, message, Style.INFO);
    }

    public static void showSuccess(@Nullable Context context, @StringRes int resId) {
        show(context, resolveString(context, resId), Style.SUCCESS);
    }

    public static void showError(@Nullable Context context, @StringRes int resId) {
        show(context, resolveString(context, resId), Style.ERROR);
    }

    public static void showWarning(@Nullable Context context, @StringRes int resId) {
        show(context, resolveString(context, resId), Style.WARNING);
    }

    public static void showInfo(@Nullable Context context, @StringRes int resId) {
        show(context, resolveString(context, resId), Style.INFO);
    }

    private static void show(@Nullable Context context, @Nullable String message, @NonNull Style style) {
        if (context == null || message == null || message.trim().isEmpty()) {
            return;
        }
        String trimmedMessage = message.trim();
        Runnable showTask = () -> showOnMainThread(context, trimmedMessage, style);
        if (Looper.myLooper() == Looper.getMainLooper()) {
            showTask.run();
        } else {
            MAIN_HANDLER.post(showTask);
        }
    }

    private static void showOnMainThread(
            @NonNull Context context,
            @NonNull String message,
            @NonNull Style style
    ) {
        Activity activity = unwrapActivity(context);
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            showFallbackToast(context, message);
            return;
        }

        ViewGroup contentRoot = activity.findViewById(android.R.id.content);
        if (contentRoot == null) {
            showFallbackToast(activity, message);
            return;
        }

        try {
            removeExistingToast(contentRoot);

            View toastView = LayoutInflater.from(activity)
                    .inflate(R.layout.view_fixnow_toast, contentRoot, false);
            toastView.setTag(TOAST_VIEW_TAG);
            toastView.setBackgroundResource(style.backgroundRes);
            toastView.setClickable(false);
            toastView.setFocusable(false);

            ImageView ivIcon = toastView.findViewById(R.id.ivToastIcon);
            TextView tvMessage = toastView.findViewById(R.id.tvToastMessage);

            ivIcon.setImageResource(style.iconRes);
            ImageViewCompat.setImageTintList(
                    ivIcon,
                    ColorStateList.valueOf(ContextCompat.getColor(activity, style.iconTintRes))
            );
            tvMessage.setText(message);
            tvMessage.setTextColor(ContextCompat.getColor(activity, style.textColorRes));

            float elevationPx = dpToPx(activity, ELEVATION_DP);
            ViewCompat.setElevation(toastView, elevationPx);
            ViewCompat.setTranslationZ(toastView, elevationPx);

            int bottomInset = resolveBottomOverlapInset(contentRoot);
            int horizontalMarginPx = dpToPx(activity, HORIZONTAL_MARGIN_DP);
            int bottomMarginPx = dpToPx(activity, BOTTOM_MARGIN_DP) + bottomInset;

            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
            );
            params.setMargins(horizontalMarginPx, 0, horizontalMarginPx, bottomMarginPx);

            float slideOffsetPx = dpToPx(activity, 24);
            toastView.setAlpha(0f);
            toastView.setTranslationY(slideOffsetPx);

            contentRoot.addView(toastView, params);

            Runnable dismissRunnable = () -> dismissToastView(toastView, slideOffsetPx);
            toastView.setTag(R.id.fixnowToastRoot, dismissRunnable);

            toastView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View v) {
                    // No-op
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View v) {
                    MAIN_HANDLER.removeCallbacks(dismissRunnable);
                    v.animate().cancel();
                }
            });

            toastView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(ENTER_ANIM_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            MAIN_HANDLER.postDelayed(dismissRunnable, AUTO_DISMISS_DELAY_MS);
        } catch (Exception ignored) {
            showFallbackToast(activity, message);
        }
    }

    private static void removeExistingToast(@NonNull ViewGroup contentRoot) {
        for (int i = contentRoot.getChildCount() - 1; i >= 0; i--) {
            View child = contentRoot.getChildAt(i);
            if (TOAST_VIEW_TAG.equals(child.getTag())) {
                Object pending = child.getTag(R.id.fixnowToastRoot);
                if (pending instanceof Runnable) {
                    MAIN_HANDLER.removeCallbacks((Runnable) pending);
                }
                child.animate().cancel();
                contentRoot.removeViewAt(i);
            }
        }
    }

    private static void dismissToastView(@NonNull View toastView, float slideOffsetPx) {
        if (!ViewCompat.isAttachedToWindow(toastView)) {
            return;
        }
        toastView.animate()
                .alpha(0f)
                .translationY(slideOffsetPx * 0.65f)
                .setDuration(EXIT_ANIM_MS)
                .withEndAction(() -> {
                    if (toastView.getParent() instanceof ViewGroup) {
                        ((ViewGroup) toastView.getParent()).removeView(toastView);
                    }
                })
                .start();
    }

    private static void showFallbackToast(@NonNull Context context, @NonNull String message) {
        try {
            Context appContext = context.getApplicationContext();
            Toast.makeText(appContext != null ? appContext : context, message, Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {
            // Safe no-op in non-UI environments
        }
    }

    @Nullable
    private static Activity unwrapActivity(@Nullable Context context) {
        Context current = context;
        int depth = 0;
        while (current instanceof ContextWrapper && depth < 12) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            Context next = ((ContextWrapper) current).getBaseContext();
            if (next == current) {
                break;
            }
            current = next;
            depth++;
        }
        return null;
    }

    private static int resolveBottomOverlapInset(@NonNull View contentRoot) {
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(contentRoot);
        if (insets == null) {
            return 0;
        }
        Insets navInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
        if (navInsets.bottom <= 0) {
            return 0;
        }
        View rootView = contentRoot.getRootView();
        if (rootView == null || rootView.getHeight() <= 0) {
            return 0;
        }
        int[] rootLoc = new int[2];
        int[] contentLoc = new int[2];
        rootView.getLocationOnScreen(rootLoc);
        contentRoot.getLocationOnScreen(contentLoc);
        int contentBottomFromRootBottom = (rootLoc[1] + rootView.getHeight()) - (contentLoc[1] + contentRoot.getHeight());
        return Math.max(0, navInsets.bottom - Math.max(0, contentBottomFromRootBottom));
    }

    @Nullable
    private static String resolveString(@Nullable Context context, @StringRes int resId) {
        if (context == null || resId == 0) {
            return null;
        }
        try {
            return context.getString(resId);
        } catch (Resources.NotFoundException ignored) {
            return null;
        }
    }

    private static int dpToPx(@NonNull Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                context.getResources().getDisplayMetrics()
        ));
    }
}
