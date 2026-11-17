package com.fixnow.app.ui.customer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;
import com.fixnow.app.databinding.DialogCompleteAndReviewBinding;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class CompleteAndReviewDialog extends BottomSheetDialogFragment {

    public interface OnReviewCompletedListener {
        void onCompleted(BaoHanhDanhGia baoHanh);
    }

    private DialogCompleteAndReviewBinding binding;
    private YeuCauSuaChua currentRequest;
    private OnReviewCompletedListener listener;

    public static CompleteAndReviewDialog newInstance(YeuCauSuaChua request, OnReviewCompletedListener listener) {
        CompleteAndReviewDialog dialog = new CompleteAndReviewDialog();
        dialog.currentRequest = request;
        dialog.listener = listener;
        return dialog;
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
            dismiss();
            return;
        }

        bindRequestData();
        setupListeners();
    }

    private void bindRequestData() {
        binding.tvFinalPrice.setText("Chi phí thanh toán: " + RepairRepository.formatVnd(currentRequest.getGiaCuoiCung()));
        binding.tvWarrantyPeriod.setText("Thời hạn bảo hành: " + currentRequest.getSoThangBaoHanh() + " tháng");

        String terms = currentRequest.getDieuKhoanBaoHanh();
        if (terms != null && !terms.isEmpty()) {
            binding.tvWarrantyTerms.setText("Điều khoản: " + terms);
        } else {
            binding.tvWarrantyTerms.setText("Điều khoản: Bảo hành theo cam kết tiêu chuẩn FixNow");
        }

        if (currentRequest.getDanhSachAnhSauSua() != null && !currentRequest.getDanhSachAnhSauSua().isEmpty()) {
            String imgUrl = currentRequest.getDanhSachAnhSauSua().get(0);
            binding.ivAfterRepairPreview.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(imgUrl)
                    .centerCrop()
                    .into(binding.ivAfterRepairPreview);
        } else {
            binding.ivAfterRepairPreview.setVisibility(View.GONE);
        }
    }

    private void setupListeners() {
        binding.btnConfirmReview.setOnClickListener(v -> submitReview());

        setupQuickReviewChip(binding.chipDungGio, "Đúng giờ");
        setupQuickReviewChip(binding.chipTayNgheGioi, "Tay nghề giỏi");
        setupQuickReviewChip(binding.chipGiaDungCamKet, "Giá đúng cam kết");
        setupQuickReviewChip(binding.chipDonDepSachSe, "Dọn dẹp sạch sẽ");
    }

    private void setupQuickReviewChip(com.google.android.material.chip.Chip chip, String text) {
        chip.setOnClickListener(v -> {
            String current = binding.etReviewComment.getText() != null ?
                    binding.etReviewComment.getText().toString().trim() : "";
            if (current.isEmpty()) {
                binding.etReviewComment.setText(text);
            } else if (!current.contains(text)) {
                binding.etReviewComment.setText(current + ", " + text);
            }
        });
    }

    private void submitReview() {
        float rating = binding.ratingBar.getRating();
        if (rating < 1.0f) rating = 1.0f;

        String comment = binding.etReviewComment.getText() != null ?
                binding.etReviewComment.getText().toString().trim() : "";

        setLoading(true);

        ReviewWarrantyRepository.getInstance().completeJobAndReviewTransaction(
                requireContext(),
                currentRequest,
                rating,
                comment,
                new ReviewWarrantyRepository.Callback<BaoHanhDanhGia>() {
                    @Override
                    public void onSuccess(BaoHanhDanhGia result) {
                        setLoading(false);
                        Toast.makeText(getContext(), "Đã nghiệm thu và kích hoạt bảo hành điện tử thành công!", Toast.LENGTH_LONG).show();
                        if (listener != null) {
                            listener.onCompleted(result);
                        }
                        dismiss();
                    }

                    @Override
                    public void onError(Exception exception) {
                        setLoading(false);
                        Toast.makeText(getContext(), "Nghiệm thu thất bại: " + exception.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void setLoading(boolean isLoading) {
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
