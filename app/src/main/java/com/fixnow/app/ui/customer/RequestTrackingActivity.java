package com.fixnow.app.ui.customer;

import android.animation.ObjectAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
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
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;

import org.osmdroid.util.GeoPoint;

import java.util.List;
import java.util.Locale;

public class RequestTrackingActivity extends AppCompatActivity {

    public static final String EXTRA_REQUEST_ID = "requestId";

    private ActivityRequestTrackingBinding binding;
    private String requestId;
    private YeuCauSuaChua currentRequest;
    private BaoGiaAdapter quoteAdapter;

    private ListenerRegistration requestRegistration;
    private ListenerRegistration quotesRegistration;
    private ObjectAnimator radarPulseAnimator;
    private boolean isReviewDialogShown = false;
    private boolean isMapInitialized = false;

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
    }

    @Override
    protected void onStart() {
        super.onStart();
        startListening();
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopListening();
        stopRadarPulse();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding.mapViewTracking != null) {
            binding.mapViewTracking.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (binding.mapViewTracking != null) {
            binding.mapViewTracking.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isMapInitialized && binding != null && binding.mapViewTracking != null) {
            binding.mapViewTracking.onDetach();
        }
    }

    private void initViews() {
        binding.toolbarTracking.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        binding.tvRequestId.setText("#" + requestId);

        quoteAdapter = new BaoGiaAdapter(0, this::showConfirmAcceptQuoteDialog);
        binding.rvIncomingQuotes.setLayoutManager(new LinearLayoutManager(this));
        binding.rvIncomingQuotes.setAdapter(quoteAdapter);

        binding.btnCancelRequest.setOnClickListener(v -> showCancelConfirmDialog());
        binding.btnCallTech.setOnClickListener(v -> callTechnician());
        binding.btnOpenReviewDialog.setOnClickListener(v -> {
            if (currentRequest != null) {
                openReviewDialog(currentRequest);
            }
        });
    }

    private void startListening() {
        stopListening();

        requestRegistration = RepairRepository.getInstance().listenToRequest(requestId, new RepairRepository.RequestListener() {
            @Override
            public void onUpdate(YeuCauSuaChua request) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                currentRequest = request;
                updateRequestUI(request);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(RequestTrackingActivity.this, "Lỗi lắng nghe yêu cầu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        quotesRegistration = RepairRepository.getInstance().listenToQuotations(requestId, new RepairRepository.QuotationsListener() {
            @Override
            public void onUpdate(List<BaoGia> quotations) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                long aiMaxPrice = (currentRequest != null && currentRequest.getChanDoanAi() != null)
                        ? currentRequest.getChanDoanAi().getEstimatedMaxPrice() : 0;
                quoteAdapter.updateQuotes(quotations, aiMaxPrice);
                updateQuotesVisibility(quotations);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(RequestTrackingActivity.this, "Lỗi danh sách báo giá: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void stopListening() {
        RepairRepository.safeRemoveListener(requestRegistration);
        requestRegistration = null;
        RepairRepository.safeRemoveListener(quotesRegistration);
        quotesRegistration = null;
    }

    private void updateQuotesVisibility(List<BaoGia> quotations) {
        String status = currentRequest != null && currentRequest.getTrangThai() != null
                ? currentRequest.getTrangThai()
                : Constants.STATUS_CHO_BAO_GIA;

        if (!Constants.STATUS_CHO_BAO_GIA.equals(status)) {
            binding.layoutWaitingQuotes.setVisibility(View.GONE);
            binding.rvIncomingQuotes.setVisibility(View.GONE);
            stopRadarPulse();
            return;
        }

        if (quotations == null || quotations.isEmpty()) {
            binding.layoutWaitingQuotes.setVisibility(View.VISIBLE);
            binding.rvIncomingQuotes.setVisibility(View.GONE);
            startRadarPulse();
        } else {
            binding.layoutWaitingQuotes.setVisibility(View.GONE);
            binding.rvIncomingQuotes.setVisibility(View.VISIBLE);
            stopRadarPulse();
        }
    }

    private void startRadarPulse() {
        if (radarPulseAnimator == null || !radarPulseAnimator.isRunning()) {
            FixBotFeedbackHelper.stopPulseAnimation(radarPulseAnimator, binding.ivMascotRadar);
            radarPulseAnimator = FixBotFeedbackHelper.startPulseAnimation(binding.ivMascotRadar);
        }
    }

    private void stopRadarPulse() {
        FixBotFeedbackHelper.stopPulseAnimation(radarPulseAnimator, binding.ivMascotRadar);
        radarPulseAnimator = null;
    }

    private void updateRequestUI(YeuCauSuaChua request) {
        updateIssueSummaryCard(request);

        long aiMaxPrice = request.getChanDoanAi() != null ? request.getChanDoanAi().getEstimatedMaxPrice() : 0;
        quoteAdapter.updateAiMaxPrice(aiMaxPrice);

        String status = request.getTrangThai();
        if (status == null) {
            status = Constants.STATUS_CHO_BAO_GIA;
        }

        switch (status) {
            case Constants.STATUS_CHO_BAO_GIA:
                binding.tvCurrentStageName.setText("Giai đoạn 1: Đang chờ báo giá từ các thợ lân cận");
                updateStepperState(1, 25, R.color.primary);
                binding.cardAcceptedTech.setVisibility(View.GONE);
                binding.layoutLiveTrackingMap.setVisibility(View.GONE);
                binding.btnCallTech.setVisibility(View.GONE);
                binding.btnOpenReviewDialog.setVisibility(View.GONE);
                binding.tvQuotesHeader.setVisibility(View.VISIBLE);
                binding.tvQuotesSubheader.setVisibility(View.VISIBLE);
                binding.btnCancelRequest.setVisibility(View.VISIBLE);
                if (quoteAdapter.getItemCount() == 0) {
                    binding.layoutWaitingQuotes.setVisibility(View.VISIBLE);
                    binding.rvIncomingQuotes.setVisibility(View.GONE);
                    startRadarPulse();
                } else {
                    binding.layoutWaitingQuotes.setVisibility(View.GONE);
                    binding.rvIncomingQuotes.setVisibility(View.VISIBLE);
                    stopRadarPulse();
                }
                break;

            case Constants.STATUS_DA_CHOT:
                binding.tvCurrentStageName.setText("Giai đoạn 2: Đã chốt thợ, thợ đang di chuyển tới");
                updateStepperState(2, 50, R.color.primary);
                displayAcceptedTechInfo(request, true);
                binding.btnOpenReviewDialog.setVisibility(View.GONE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_DANG_SUA:
                binding.tvCurrentStageName.setText("Giai đoạn 3: Thợ đang tiến hành sửa chữa");
                updateStepperState(3, 75, R.color.primary);
                displayAcceptedTechInfo(request, true);
                binding.btnOpenReviewDialog.setVisibility(View.GONE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_CHO_NGHIEM_THU:
                binding.tvCurrentStageName.setText("Giai đoạn 4: Thợ đã hoàn tất - Chờ bạn nghiệm thu");
                updateStepperState(4, 90, R.color.tertiary_container);
                displayAcceptedTechInfo(request, false);
                binding.btnOpenReviewDialog.setVisibility(View.VISIBLE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                showReviewDialogIfNeeded(request);
                break;

            case Constants.STATUS_HOAN_THANH:
                binding.tvCurrentStageName.setText("Giai đoạn 4: Đã hoàn tất sửa chữa & Kích hoạt bảo hành");
                updateStepperState(4, 100, R.color.tertiary_container);
                displayAcceptedTechInfo(request, false);
                binding.btnOpenReviewDialog.setVisibility(View.GONE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_DA_HUY:
                binding.tvCurrentStageName.setText("Yêu cầu sửa chữa này đã được hủy");
                updateStepperState(0, 0, R.color.error);
                binding.cardAcceptedTech.setVisibility(View.GONE);
                binding.layoutLiveTrackingMap.setVisibility(View.GONE);
                binding.btnCallTech.setVisibility(View.GONE);
                binding.btnOpenReviewDialog.setVisibility(View.GONE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;
        }
    }

    private void hideQuotesAuctionSection() {
        binding.tvQuotesHeader.setVisibility(View.GONE);
        binding.tvQuotesSubheader.setVisibility(View.GONE);
        binding.layoutWaitingQuotes.setVisibility(View.GONE);
        binding.rvIncomingQuotes.setVisibility(View.GONE);
        stopRadarPulse();
    }

    private void updateIssueSummaryCard(YeuCauSuaChua request) {
        binding.cardIssueSummary.setVisibility(View.VISIBLE);
        binding.tvSummaryCategory.setText(formatCategoryLabel(request.getChuyenMon()));

        String issueText = request.getMoTaSuCo() != null ? request.getMoTaSuCo().trim() : "";
        if (request.getChanDoanAi() != null && request.getChanDoanAi().getDetectedIssue() != null
                && !request.getChanDoanAi().getDetectedIssue().trim().isEmpty()) {
            String detected = request.getChanDoanAi().getDetectedIssue().trim();
            issueText = issueText.isEmpty() ? detected : detected + " • " + issueText;
        }
        binding.tvSummaryIssue.setText(!issueText.isEmpty() ? issueText : "Yêu cầu sửa chữa tại nhà");

        String address = request.getDiaChiText() != null && !request.getDiaChiText().trim().isEmpty()
                ? request.getDiaChiText().trim()
                : "Địa chỉ đang cập nhật";
        binding.tvSummaryAddress.setText(address);

        if (request.getChanDoanAi() != null && request.getChanDoanAi().getEstimatedMaxPrice() > 0) {
            binding.tvSummaryAiPill.setVisibility(View.VISIBLE);
            binding.layoutSummaryAiPrice.setVisibility(View.VISIBLE);
            String range = RepairRepository.formatVnd(request.getChanDoanAi().getEstimatedMinPrice())
                    + " – "
                    + RepairRepository.formatVnd(request.getChanDoanAi().getEstimatedMaxPrice());
            binding.tvSummaryAiPriceRange.setText(range);
        } else {
            binding.tvSummaryAiPill.setVisibility(View.GONE);
            binding.layoutSummaryAiPrice.setVisibility(View.GONE);
        }
    }

    private void updateStepperState(int activeSteps, int progress, int indicatorColorRes) {
        binding.progressStepper.setProgress(progress);
        binding.progressStepper.setIndicatorColor(ContextCompat.getColor(this, indicatorColorRes));

        styleStepNode(binding.tvStepCircle1, binding.tvStep1, activeSteps >= 1);
        styleStepNode(binding.tvStepCircle2, binding.tvStep2, activeSteps >= 2);
        styleStepNode(binding.tvStepCircle3, binding.tvStep3, activeSteps >= 3);
        styleStepNode(binding.tvStepCircle4, binding.tvStep4, activeSteps >= 4);
    }

    private void styleStepNode(TextView circle, TextView label, boolean isActive) {
        if (isActive) {
            circle.setBackgroundResource(R.drawable.bg_stepper_circle_active);
            circle.setTextColor(ContextCompat.getColor(this, R.color.on_primary));
            label.setTextColor(ContextCompat.getColor(this, R.color.primary));
            label.setTypeface(null, Typeface.BOLD);
        } else {
            circle.setBackgroundResource(R.drawable.bg_stepper_circle_inactive);
            circle.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            label.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            label.setTypeface(null, Typeface.NORMAL);
        }
    }

    private void displayAcceptedTechInfo(YeuCauSuaChua request, boolean showLiveMap) {
        binding.cardAcceptedTech.setVisibility(View.VISIBLE);

        String techName = request.getTenThoDuocChon() != null && !request.getTenThoDuocChon().trim().isEmpty()
                ? request.getTenThoDuocChon().trim()
                : "Thợ sửa chữa";
        binding.tvAcceptedTechName.setText(techName);
        binding.tvAcceptedTechInitial.setText(techName.substring(0, 1).toUpperCase(Locale.getDefault()));

        String phone = request.getSoDienThoaiTho() != null && !request.getSoDienThoaiTho().trim().isEmpty()
                ? request.getSoDienThoaiTho().trim()
                : "---";
        binding.tvAcceptedTechPhone.setText("Hotline thợ: " + phone);
        binding.tvAgreedPrice.setText("Giá đã thỏa thuận: " + RepairRepository.formatVnd(request.getGiaThoaThuan()));
        binding.btnCallTech.setVisibility(View.VISIBLE);

        if (showLiveMap) {
            binding.layoutLiveTrackingMap.setVisibility(View.VISIBLE);
            updateLiveTrackingMap(request);
        } else {
            binding.layoutLiveTrackingMap.setVisibility(View.GONE);
        }
    }

    private void updateLiveTrackingMap(YeuCauSuaChua request) {
        double custLat = request.getViDo() != 0.0 ? request.getViDo() : LocationHelper.DEFAULT_LAT;
        double custLng = request.getKinhDo() != 0.0 ? request.getKinhDo() : LocationHelper.DEFAULT_LNG;
        double techLat = request.getViDoThoHienTai();
        double techLng = request.getKinhDoThoHienTai();

        if (!isMapInitialized) {
            OsmMapHelper.setupMapView(binding.mapViewTracking, custLat, custLng, 14.5);
            isMapInitialized = true;
        }

        OsmMapHelper.clearOverlays(binding.mapViewTracking);
        OsmMapHelper.addMarker(
                binding.mapViewTracking,
                custLat,
                custLng,
                "Vị trí của bạn",
                request.getDiaChiText() != null ? request.getDiaChiText() : "Khách hàng"
        );

        if (techLat != 0.0 && techLng != 0.0) {
            String techTitle = request.getTenThoDuocChon() != null ? request.getTenThoDuocChon() : "Thợ sửa chữa";
            OsmMapHelper.addMarker(
                    binding.mapViewTracking,
                    techLat,
                    techLng,
                    techTitle,
                    "Vị trí trực tiếp của thợ"
            );

            double distKm = LocationHelper.distanceInMeters(custLat, custLng, techLat, techLng) / 1000.0;
            binding.tvLiveTrackingStatus.setText(String.format(
                    Locale.getDefault(),
                    "Thợ đang di chuyển • Cách bạn %.1f km",
                    distKm
            ));

            GeoPoint midpoint = new GeoPoint((custLat + techLat) / 2.0, (custLng + techLng) / 2.0);
            binding.mapViewTracking.getController().animateTo(midpoint);
        } else {
            binding.tvLiveTrackingStatus.setText("Đang chờ cập nhật vị trí trực tiếp từ thợ...");
            binding.mapViewTracking.getController().animateTo(new GeoPoint(custLat, custLng));
        }
    }

    private void callTechnician() {
        String phone = currentRequest != null ? currentRequest.getSoDienThoaiTho() : null;
        if (phone == null || phone.trim().isEmpty()) {
            Toast.makeText(this, "Chưa có số điện thoại của thợ", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim()));
        try {
            startActivity(dialIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Thiết bị không hỗ trợ mở trình quay số", Toast.LENGTH_SHORT).show();
        }
    }

    private void showReviewDialogIfNeeded(YeuCauSuaChua request) {
        if (!isReviewDialogShown && !isFinishing() && !isDestroyed()
                && getSupportFragmentManager().findFragmentByTag("CompleteAndReviewDialog") == null) {
            isReviewDialogShown = true;
            openReviewDialog(request);
        }
    }

    private void openReviewDialog(YeuCauSuaChua request) {
        if (isFinishing() || isDestroyed()
                || getSupportFragmentManager().findFragmentByTag("CompleteAndReviewDialog") != null) {
            return;
        }
        CompleteAndReviewDialog dialog = CompleteAndReviewDialog.newInstance(request, baoHanh -> {
            if (!isFinishing() && !isDestroyed()) {
                Toast.makeText(RequestTrackingActivity.this, "Cảm ơn bạn đã đánh giá dịch vụ!", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show(getSupportFragmentManager(), "CompleteAndReviewDialog");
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
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(RequestTrackingActivity.this, "Đã chốt thợ thành công!", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(Exception e) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(RequestTrackingActivity.this, "Không thể chốt thợ: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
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
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(RequestTrackingActivity.this, "Đã hủy yêu cầu sửa chữa", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(Exception e) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(RequestTrackingActivity.this, "Không thể hủy: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private String formatCategoryLabel(String categoryCode) {
        if (Constants.CAT_DIEN.equals(categoryCode)) return getString(R.string.skill_dien);
        if (Constants.CAT_NUOC.equals(categoryCode)) return getString(R.string.skill_nuoc);
        if (Constants.CAT_DIEU_HOA.equals(categoryCode)) return getString(R.string.skill_dieu_hoa);
        if (Constants.CAT_MAY_TINH.equals(categoryCode)) return getString(R.string.skill_may_tinh);
        if (Constants.CAT_GIA_DUNG.equals(categoryCode)) return getString(R.string.skill_gia_dung);
        return "Sửa chữa";
    }
}
