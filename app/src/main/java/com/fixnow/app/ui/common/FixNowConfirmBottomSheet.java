package com.fixnow.app.ui.common;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.fixnow.app.R;
import com.fixnow.app.databinding.BottomSheetConfirmBinding;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Branded Material 3 confirmation BottomSheet replacing raw AlertDialogs across FixNow.
 * Supports primary and destructive actions with safe single-shot callback delivery.
 */
public class FixNowConfirmBottomSheet extends BottomSheetDialogFragment {

    private static final String TAG = "FixNowConfirmBottomSheet";
    private static final String ARG_TITLE = "arg_title";
    private static final String ARG_MESSAGE = "arg_message";
    private static final String ARG_CONFIRM_TEXT = "arg_confirm_text";
    private static final String ARG_CANCEL_TEXT = "arg_cancel_text";
    private static final String ARG_IS_DESTRUCTIVE = "arg_is_destructive";

    private BottomSheetConfirmBinding binding;
    @Nullable
    private Runnable onConfirmCallback;
    private boolean actionHandled = false;

    public static void show(
            @Nullable FragmentActivity activity,
            @Nullable String title,
            @Nullable String message,
            @Nullable String confirmText,
            @Nullable String cancelText,
            boolean isDestructive,
            @Nullable Runnable onConfirm
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        FragmentManager fm = activity.getSupportFragmentManager();
        if (fm.isStateSaved()) {
            return;
        }

        Fragment existing = fm.findFragmentByTag(TAG);
        if (existing instanceof BottomSheetDialogFragment) {
            ((BottomSheetDialogFragment) existing).dismissAllowingStateLoss();
        }

        FixNowConfirmBottomSheet sheet = new FixNowConfirmBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_TITLE, title);
        args.putString(ARG_MESSAGE, message);
        args.putString(ARG_CONFIRM_TEXT, confirmText);
        args.putString(ARG_CANCEL_TEXT, cancelText);
        args.putBoolean(ARG_IS_DESTRUCTIVE, isDestructive);
        sheet.setArguments(args);
        sheet.onConfirmCallback = onConfirm;
        sheet.show(fm, TAG);
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = BottomSheetConfirmBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Bundle args = getArguments();
        String title = args != null ? args.getString(ARG_TITLE, "") : "";
        String message = args != null ? args.getString(ARG_MESSAGE, "") : "";
        String confirmText = args != null ? args.getString(ARG_CONFIRM_TEXT) : null;
        String cancelText = args != null ? args.getString(ARG_CANCEL_TEXT) : null;
        boolean isDestructive = args != null && args.getBoolean(ARG_IS_DESTRUCTIVE, false);

        Context context = requireContext();

        binding.tvConfirmTitle.setText(title);
        binding.tvConfirmTitle.setVisibility(title == null || title.trim().isEmpty() ? View.GONE : View.VISIBLE);

        binding.tvConfirmMessage.setText(message);
        binding.tvConfirmMessage.setVisibility(message == null || message.trim().isEmpty() ? View.GONE : View.VISIBLE);

        binding.btnConfirmOk.setText(
                confirmText != null && !confirmText.trim().isEmpty()
                        ? confirmText.trim()
                        : getString(R.string.notify_confirm_default_ok)
        );
        binding.btnConfirmCancel.setText(
                cancelText != null && !cancelText.trim().isEmpty()
                        ? cancelText.trim()
                        : getString(R.string.notify_confirm_default_cancel)
        );

        if (isDestructive) {
            binding.flConfirmIconBg.setBackgroundResource(R.drawable.bg_fixnow_icon_circle_error);
            binding.ivConfirmIcon.setImageResource(R.drawable.ic_warning_triangle);
            ImageViewCompat.setImageTintList(
                    binding.ivConfirmIcon,
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.pill_danger_fg))
            );
            binding.btnConfirmOk.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.error))
            );
            binding.btnConfirmOk.setTextColor(ContextCompat.getColor(context, R.color.on_error));
        } else {
            binding.flConfirmIconBg.setBackgroundResource(R.drawable.bg_fixnow_icon_circle_info);
            binding.ivConfirmIcon.setImageResource(R.drawable.ic_info_circle);
            ImageViewCompat.setImageTintList(
                    binding.ivConfirmIcon,
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.primary))
            );
            binding.btnConfirmOk.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.primary))
            );
            binding.btnConfirmOk.setTextColor(ContextCompat.getColor(context, R.color.on_primary));
        }

        binding.btnConfirmCancel.setOnClickListener(v -> dismissAllowingStateLoss());
        binding.btnConfirmOk.setOnClickListener(v -> {
            if (actionHandled) {
                return;
            }
            actionHandled = true;
            Runnable callback = onConfirmCallback;
            onConfirmCallback = null;
            dismissAllowingStateLoss();
            if (callback != null) {
                callback.run();
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetDialog bottomSheetDialog = (BottomSheetDialog) dialog;
            FrameLayout bottomSheet = bottomSheetDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundColor(Color.TRANSPARENT);
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        onConfirmCallback = null;
    }
}
