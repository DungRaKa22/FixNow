package com.fixnow.app.ui.customer;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.fixnow.app.R;
import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.DialogCompleteAndReviewBinding;
import com.fixnow.app.ui.common.FixNowBanner;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.viewmodel.CompleteReviewViewModel;
import com.fixnow.app.utils.UiMotionHelper;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;

public class CompleteAndReviewDialog extends BottomSheetDialogFragment {

    public interface OnReviewCompletedListener {
        void onCompleted(BaoHanhDanhGia baoHanh);
    }

    private static final String ARG_REQUEST = "arg_request";

    private DialogCompleteAndReviewBinding binding;
    private CompleteReviewViewModel viewModel;
    private YeuCauSuaChua currentRequest;
    private OnReviewCompletedListener listener;

    public static CompleteAndReviewDialog newInstance(YeuCauSuaChua request, OnReviewCompletedListener listener) {
        CompleteAndReviewDialog dialog = new CompleteAndReviewDialog();
        Bundle args = new Bundle();
        if (request != null) {
            args.putSerializable(ARG_REQUEST, request);
        }
        dialog.setArguments(args);
        dialog.listener = listener;
        return dialog;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (listener == null && context instanceof OnReviewCompletedListener) {
            listener = (OnReviewCompletedListener) context;
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        currentRequest = readRequestFromBundle(getArguments());
        if (currentRequest == null && savedInstanceState != null) {
            currentRequest = readRequestFromBundle(savedInstanceState);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (currentRequest != null) {
            outState.putSerializable(ARG_REQUEST, currentRequest);
        }
    }

    @Nullable
    private YeuCauSuaChua readRequestFromBundle(@Nullable Bundle bundle) {
        if (bundle == null || !bundle.containsKey(ARG_REQUEST)) {
            return null;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return bundle.getSerializable(ARG_REQUEST, YeuCauSuaChua.class);
        }
        Object value = bundle.getSerializable(ARG_REQUEST);
        return value instanceof YeuCauSuaChua ? (YeuCauSuaChua) value : null;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = DialogCompleteAndReviewBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (currentRequest == null) {
            dismissAllowingStateLoss();
            return;
        }

        viewModel = new ViewModelProvider(this).get(CompleteReviewViewModel.class);

        bindRequestData();
        setupListeners();
        observeViewModel();
    }

    private void bindRequestData() {
        binding.tvFinalPrice.setText("Chi phí thanh toán: " + RepairRepository.formatVnd(currentRequest.getGiaCuoiCung()));
        binding.tvWarrantyPeriod.setText("Thời hạn bảo hành: " + currentRequest.getSoThangBaoHanh() + " tháng");

        String terms = currentRequest.getDieuKhoanBaoHanh();
        if (terms != null && !terms.trim().isEmpty()) {
            binding.tvWarrantyTerms.setText("Điều khoản: " + terms.trim());
        } else {
            binding.tvWarrantyTerms.setText("Điều khoản: Bảo hành theo cam kết tiêu chuẩn FixNow");
        }

        if (currentRequest.getDanhSachAnhSauSua() != null
                && !currentRequest.getDanhSachAnhSauSua().isEmpty()
                && currentRequest.getDanhSachAnhSauSua().get(0) != null
                && !currentRequest.getDanhSachAnhSauSua().get(0).trim().isEmpty()) {
            String imgUrl = currentRequest.getDanhSachAnhSauSua().get(0).trim();
            binding.cardAfterRepairPreview.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(imgUrl)
                    .centerCrop()
                    .into(binding.ivAfterRepairPreview);
        } else {
            binding.cardAfterRepairPreview.setVisibility(View.GONE);
        }
    }

    private void setupListeners() {
        binding.btnConfirmReview.setOnClickListener(v -> submitReview());
        UiMotionHelper.attachPressScale(binding.btnConfirmReview);

        setupQuickReviewChip(binding.chipDungGio, getString(R.string.review_chip_on_time));
        setupQuickReviewChip(binding.chipTayNgheGioi, getString(R.string.review_chip_skilled));
        setupQuickReviewChip(binding.chipGiaDungCamKet, getString(R.string.review_chip_fair_price));
        setupQuickReviewChip(binding.chipDonDepSachSe, getString(R.string.review_chip_clean));
    }

    private void observeViewModel() {
        viewModel.getIsSubmitting().observe(getViewLifecycleOwner(), submitting ->
                setLoading(Boolean.TRUE.equals(submitting)));

        viewModel.getCompletedWarranty().observe(getViewLifecycleOwner(), result -> {
            if (result != null) {
                viewModel.clearCompletedWarranty();
                Activity hostActivity = getActivity();
                if (hostActivity != null && !hostActivity.isFinishing() && !hostActivity.isDestroyed()) {
                    FixNowBanner.show(
                            hostActivity,
                            FixNowBanner.Type.SUCCESS,
                            getString(R.string.warranty_review_success_title),
                            getString(R.string.warranty_review_success_msg)
                    );
                } else {
                    FixNowToast.showSuccess(requireContext(), R.string.warranty_review_success_msg);
                }
                if (listener != null) {
                    listener.onCompleted(result);
                }
                dismissAllowingStateLoss();
            }
        });

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isEmpty()) {
                FixNowToast.showError(requireContext(), msg);
                viewModel.clearErrorMessage();
            }
        });
    }

    private void setupQuickReviewChip(Chip chip, String text) {
        chip.setOnClickListener(v -> {
            String current = binding.etReviewComment.getText() != null
                    ? binding.etReviewComment.getText().toString().trim()
                    : "";
            if (current.isEmpty()) {
                binding.etReviewComment.setText(text);
            } else if (!current.contains(text)) {
                binding.etReviewComment.setText(current + ", " + text);
            }
        });
    }

    private void submitReview() {
        if (currentRequest == null || !isAdded()) {
            return;
        }
        float rating = binding.ratingBar.getRating();
        String comment = binding.etReviewComment.getText() != null
                ? binding.etReviewComment.getText().toString().trim()
                : "";

        viewModel.submitReview(requireContext(), currentRequest, rating, comment);
    }

    private void setLoading(boolean isLoading) {
        if (binding == null) return;
        binding.progressReview.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnConfirmReview.setEnabled(!isLoading);
        binding.btnConfirmReview.setText(isLoading ? "" : "XÁC NHẬN & KÍCH HOẠT BẢO HÀNH");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
