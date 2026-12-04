package com.fixnow.app.ui.auth;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.fixnow.app.R;
import com.fixnow.app.databinding.DialogOnboardingBinding;
import com.fixnow.app.utils.UiMotionHelper;

/**
 * Interactive 3-slide walkthrough modal highlighting FixNow's core flow:
 * 1) Vision AI Diagnosis -> 2) 5km Transparent Quotes -> 3) Offline Electronic Warranty.
 */
public class OnboardingDialogFragment extends DialogFragment {

    public static final String TAG = "onboarding";
    private static final String KEY_CURRENT_SLIDE = "key_current_slide";

    private static final class SlideSpec {
        @DrawableRes final int illustrationRes;
        @StringRes final int titleRes;
        @StringRes final int descRes;
        @StringRes final int point1Res;
        @StringRes final int point2Res;

        SlideSpec(@DrawableRes int illustrationRes,
                  @StringRes int titleRes,
                  @StringRes int descRes,
                  @StringRes int point1Res,
                  @StringRes int point2Res) {
            this.illustrationRes = illustrationRes;
            this.titleRes = titleRes;
            this.descRes = descRes;
            this.point1Res = point1Res;
            this.point2Res = point2Res;
        }
    }

    private static final SlideSpec[] SLIDES = new SlideSpec[] {
            new SlideSpec(
                    R.drawable.ic_mascot_fixbot_scan,
                    R.string.onboarding_slide1_title,
                    R.string.onboarding_slide1_desc,
                    R.string.onboarding_slide1_point1,
                    R.string.onboarding_slide1_point2
            ),
            new SlideSpec(
                    R.drawable.ic_mascot_fixbot_radar,
                    R.string.onboarding_slide2_title,
                    R.string.onboarding_slide2_desc,
                    R.string.onboarding_slide2_point1,
                    R.string.onboarding_slide2_point2
            ),
            new SlideSpec(
                    R.drawable.ic_mascot_fixbot_warranty,
                    R.string.onboarding_slide3_title,
                    R.string.onboarding_slide3_desc,
                    R.string.onboarding_slide3_point1,
                    R.string.onboarding_slide3_point2
            )
    };

    private DialogOnboardingBinding binding;
    private int currentSlide = 0;

    public static OnboardingDialogFragment newInstance() {
        return new OnboardingDialogFragment();
    }

    public static void showSafe(@NonNull FragmentManager fragmentManager) {
        if (fragmentManager.isStateSaved() || fragmentManager.findFragmentByTag(TAG) != null) {
            return;
        }
        newInstance().show(fragmentManager, TAG);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = DialogOnboardingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            currentSlide = Math.max(0, Math.min(SLIDES.length - 1,
                    savedInstanceState.getInt(KEY_CURRENT_SLIDE, 0)));
        }

        UiMotionHelper.attachPressScale(binding.btnOnboardingNext);

        binding.tvOnboardingSkip.setOnClickListener(v -> dismissAllowingStateLoss());
        binding.btnOnboardingPrev.setOnClickListener(v -> {
            if (currentSlide > 0) {
                currentSlide--;
                renderSlide(true);
            }
        });
        binding.btnOnboardingNext.setOnClickListener(v -> {
            if (currentSlide < SLIDES.length - 1) {
                currentSlide++;
                renderSlide(true);
            } else {
                dismissAllowingStateLoss();
            }
        });

        renderSlide(false);
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            Window window = dialog.getWindow();
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int horizontalMargin = dpToPx(20);
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int maxWidth = dpToPx(420);
            int targetWidth = Math.min(screenWidth - (horizontalMargin * 2), maxWidth);
            window.setLayout(targetWidth, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_CURRENT_SLIDE, currentSlide);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void renderSlide(boolean animate) {
        if (binding == null) {
            return;
        }
        SlideSpec spec = SLIDES[currentSlide];

        Runnable applyContent = () -> {
            if (binding == null) {
                return;
            }
            binding.tvSlideStepBadge.setText(getString(R.string.onboarding_step_badge, currentSlide + 1));
            binding.ivSlideIllustration.setImageResource(spec.illustrationRes);
            binding.tvSlideTitle.setText(spec.titleRes);
            binding.tvSlideDescription.setText(spec.descRes);
            binding.tvSlidePoint1.setText(spec.point1Res);
            binding.tvSlidePoint2.setText(spec.point2Res);
        };

        if (animate) {
            binding.layoutSlideContent.animate().cancel();
            binding.layoutSlideContent.setAlpha(0f);
            binding.layoutSlideContent.setTranslationY(dpToPx(8));
            applyContent.run();
            binding.layoutSlideContent.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(200L)
                    .start();
        } else {
            applyContent.run();
        }

        boolean isFirst = currentSlide == 0;
        boolean isLast = currentSlide == SLIDES.length - 1;
        binding.btnOnboardingPrev.setVisibility(isFirst ? View.INVISIBLE : View.VISIBLE);
        binding.btnOnboardingNext.setText(isLast ? R.string.onboarding_start : R.string.onboarding_next);
        binding.tvOnboardingSkip.setVisibility(isLast ? View.INVISIBLE : View.VISIBLE);

        updateDot(binding.dotSlide0, currentSlide == 0);
        updateDot(binding.dotSlide1, currentSlide == 1);
        updateDot(binding.dotSlide2, currentSlide == 2);
    }

    private void updateDot(View dot, boolean active) {
        ViewGroup.LayoutParams params = dot.getLayoutParams();
        params.width = dpToPx(active ? 24 : 7);
        params.height = dpToPx(7);
        dot.setLayoutParams(params);
        dot.setBackgroundResource(active ? R.drawable.bg_auth_dot_active : R.drawable.bg_auth_dot_inactive);
    }

    private int dpToPx(int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        ));
    }
}
