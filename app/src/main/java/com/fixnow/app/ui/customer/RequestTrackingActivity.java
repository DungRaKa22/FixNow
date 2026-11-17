package com.fixnow.app.ui.customer;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.R;
import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityRequestTrackingBinding;
import com.fixnow.app.ui.adapter.BaoGiaAdapter;
import com.fixnow.app.utils.Constants;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

public class RequestTrackingActivity extends AppCompatActivity {

    public static final String EXTRA_REQUEST_ID = "requestId";

    private ActivityRequestTrackingBinding binding;
    private String requestId;
    private YeuCauSuaChua currentRequest;
    private BaoGiaAdapter quoteAdapter;

    private ListenerRegistration requestRegistration;
    private ListenerRegistration quotesRegistration;
    private boolean isReviewDialogShown = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRequestTrackingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        requestId = getIntent().getStringExtra(EXTRA_REQUEST_ID);
        if (requestId == null || requestId.trim().isEmpty()) {
            Toast.makeText(this, "Không tìm thấy mã yêu cầu", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        startListening();
    }

    private void initViews() {
        binding.tvRequestId.setText("#" + requestId);

        quoteAdapter = new BaoGiaAdapter(0, this::showConfirmAcceptQuoteDialog);
        binding.rvIncomingQuotes.setLayoutManager(new LinearLayoutManager(this));
        binding.rvIncomingQuotes.setAdapter(quoteAdapter);

        binding.btnCancelRequest.setOnClickListener(v -> showCancelConfirmDialog());
    }

    private void startListening() {
        requestRegistration = RepairRepository.getInstance().listenToRequest(requestId, new RepairRepository.RequestListener() {
            @Override
            public void onUpdate(YeuCauSuaChua request) {
                if (isFinishing() || isDestroyed()) return;
                currentRequest = request;
                updateRequestUI(request);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(RequestTrackingActivity.this, "Lỗi lắng nghe yêu cầu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        quotesRegistration = RepairRepository.getInstance().listenToQuotations(requestId, new RepairRepository.QuotationsListener() {
            @Override
            public void onUpdate(List<BaoGia> quotations) {
                if (isFinishing() || isDestroyed()) return;
                long aiMaxPrice = (currentRequest != null && currentRequest.getChanDoanAi() != null)
                        ? currentRequest.getChanDoanAi().getEstimatedMaxPrice() : 0;
                quoteAdapter.updateQuotes(quotations, aiMaxPrice);

                if (quotations == null || quotations.isEmpty()) {
                    binding.tvWaitingQuotes.setVisibility(View.VISIBLE);
                    binding.rvIncomingQuotes.setVisibility(View.GONE);
                } else {
                    binding.tvWaitingQuotes.setVisibility(View.GONE);
                    binding.rvIncomingQuotes.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(RequestTrackingActivity.this, "Lỗi danh sách báo giá: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateRequestUI(YeuCauSuaChua request) {
        String status = request.getTrangThai();
        if (status == null) status = Constants.STATUS_CHO_BAO_GIA;

        int activeColor = ContextCompat.getColor(this, R.color.primary);
        int inactiveColor = 0xFF777777;

        switch (status) {
            case Constants.STATUS_CHO_BAO_GIA:
                binding.tvCurrentStageName.setText("Giai đoạn 1: Đang chờ báo giá từ các thợ lân cận");
                binding.progressStepper.setProgress(25);
                setStepColors(activeColor, inactiveColor, inactiveColor, inactiveColor);
                binding.cardAcceptedTech.setVisibility(View.GONE);
                binding.tvQuotesHeader.setVisibility(View.VISIBLE);
                binding.tvQuotesSubheader.setVisibility(View.VISIBLE);
                binding.btnCancelRequest.setVisibility(View.VISIBLE);
                break;

            case Constants.STATUS_DA_CHOT:
                binding.tvCurrentStageName.setText("Giai đoạn 2: Đã chốt thợ, thợ đang di chuyển tới");
                binding.progressStepper.setProgress(50);
                setStepColors(activeColor, activeColor, inactiveColor, inactiveColor);
                displayAcceptedTechInfo(request);
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_DANG_SUA:
                binding.tvCurrentStageName.setText("Giai đoạn 3: Thợ đang tiến hành sửa chữa");
                binding.progressStepper.setProgress(75);
                setStepColors(activeColor, activeColor, activeColor, inactiveColor);
                displayAcceptedTechInfo(request);
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_CHO_NGHIEM_THU:
                binding.tvCurrentStageName.setText("Giai đoạn 4: Thợ đã hoàn tất - Chờ bạn nghiệm thu");
                binding.progressStepper.setProgress(90);
                setStepColors(activeColor, activeColor, activeColor, activeColor);
                displayAcceptedTechInfo(request);
                binding.btnCancelRequest.setVisibility(View.GONE);
                showReviewDialogIfNeeded(request);
                break;

            case Constants.STATUS_HOAN_THANH:
                binding.tvCurrentStageName.setText("Giai đoạn 4: Đã hoàn tất sửa chữa & Kích hoạt bảo hành");
                binding.progressStepper.setProgress(100);
                setStepColors(activeColor, activeColor, activeColor, activeColor);
                displayAcceptedTechInfo(request);
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_DA_HUY:
                binding.tvCurrentStageName.setText("Yêu cầu sửa chữa này đã được hủy");
                binding.progressStepper.setProgress(0);
                binding.cardAcceptedTech.setVisibility(View.GONE);
                binding.btnCancelRequest.setVisibility(View.GONE);
                binding.tvWaitingQuotes.setVisibility(View.GONE);
                binding.rvIncomingQuotes.setVisibility(View.GONE);
                break;
        }
    }

    private void displayAcceptedTechInfo(YeuCauSuaChua request) {
        binding.cardAcceptedTech.setVisibility(View.VISIBLE);
        binding.tvAcceptedTechName.setText(request.getTenThoDuocChon() != null ? request.getTenThoDuocChon() : "Thợ sửa chữa");
        binding.tvAcceptedTechPhone.setText("Hotline thợ: " + (request.getSoDienThoaiTho() != null ? request.getSoDienThoaiTho() : "---"));
        binding.tvAgreedPrice.setText("Giá đã thỏa thuận: " + RepairRepository.formatVnd(request.getGiaThoaThuan()));
        binding.tvWaitingQuotes.setVisibility(View.GONE);
    }

    private void showReviewDialogIfNeeded(YeuCauSuaChua request) {
        if (!isReviewDialogShown && !isFinishing() && !isDestroyed()) {
            isReviewDialogShown = true;
            CompleteAndReviewDialog dialog = CompleteAndReviewDialog.newInstance(request, baoHanh -> {
                Toast.makeText(RequestTrackingActivity.this, "Cảm ơn bạn đã đánh giá dịch vụ!", Toast.LENGTH_SHORT).show();
            });
            dialog.show(getSupportFragmentManager(), "CompleteAndReviewDialog");
        }
    }

    private void setStepColors(int c1, int c2, int c3, int c4) {
        binding.tvStep1.setTextColor(c1);
        binding.tvStep2.setTextColor(c2);
        binding.tvStep3.setTextColor(c3);
        binding.tvStep4.setTextColor(c4);
    }

    private void showConfirmAcceptQuoteDialog(BaoGia quote) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Xác nhận chọn thợ")
                .setMessage("Bạn có chắc chắn muốn chọn thợ " + quote.getTenTho() +
                        " với mức giá thỏa thuận " + RepairRepository.formatVnd(quote.getGiaDeXuat()) + " không?")
                .setPositiveButton("Đồng ý", (dialog, which) -> acceptQuote(quote))
                .setNegativeButton("Xem lại", null)
                .show();
    }

    private void acceptQuote(BaoGia quote) {
        RepairRepository.getInstance().acceptQuotation(requestId, quote, new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                Toast.makeText(RequestTrackingActivity.this, "Đã chốt thợ thành công!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(RequestTrackingActivity.this, "Không thể chốt thợ: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showCancelConfirmDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Hủy yêu cầu sửa chữa")
                .setMessage("Bạn có chắc chắn muốn hủy yêu cầu sửa chữa này không? Các thợ sẽ không thể gửi báo giá nữa.")
                .setPositiveButton("Hủy yêu cầu", (dialog, which) -> cancelRequest())
                .setNegativeButton("Giữ lại", null)
                .show();
    }

    private void cancelRequest() {
        RepairRepository.getInstance().cancelRequest(requestId, new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                Toast.makeText(RequestTrackingActivity.this, "Đã hủy yêu cầu sửa chữa", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(RequestTrackingActivity.this, "Không thể hủy: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        RepairRepository.safeRemoveListener(requestRegistration);
        RepairRepository.safeRemoveListener(quotesRegistration);
    }
}
