package com.fixnow.app.ui.customer;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.R;
import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityRequestTrackingBinding;
import com.fixnow.app.ui.adapter.BaoGiaAdapter;
import com.fixnow.app.ui.common.FixNowBanner;
import com.fixnow.app.ui.common.FixNowConfirmBottomSheet;
import com.fixnow.app.ui.common.FixNowNotificationHelper;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.viewmodel.RequestTrackingViewModel;
import com.fixnow.app.utils.AlertFeedbackHelper;
import com.fixnow.app.utils.AlertTransitionDetector;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.fixnow.app.utils.UiMotionHelper;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RequestTrackingActivity extends AppCompatActivity
        implements CompleteAndReviewDialog.OnReviewCompletedListener {

    public static final String EXTRA_REQUEST_ID = "requestId";
    private static final String KEY_REVIEW_DIALOG_SHOWN = "review_dialog_shown";

    private ActivityRequestTrackingBinding binding;
    private RequestTrackingViewModel viewModel;
    private String requestId;
    private YeuCauSuaChua currentRequest;
    private BaoGiaAdapter quoteAdapter;

    private ObjectAnimator radarPulseAnimator;
    private AnimatorSet radarRingAnimator;
    private ObjectAnimator activeStepPulseAnimator;
    private View pulsingStepView;

    private boolean isReviewDialogShown = false;
    private boolean isMapInitialized = false;
    private final AlertTransitionDetector alertTransitionDetector = new AlertTransitionDetector();
    private AlertFeedbackHelper alertFeedbackHelper;
    private boolean skipInitialPlaceholderQuotes = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRequestTrackingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {
            isReviewDialogShown = savedInstanceState.getBoolean(KEY_REVIEW_DIALOG_SHOWN, false);
        }

        requestId = getIntent().getStringExtra(EXTRA_REQUEST_ID);
        if (requestId == null || requestId.trim().isEmpty()) {
            FixNowToast.showError(this, R.string.tracking_missing_id);
            finish();
            return;
        }

        alertFeedbackHelper = new AlertFeedbackHelper(this);
        viewModel = new ViewModelProvider(this).get(RequestTrackingViewModel.class);

        initViews();
        observeViewModel();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_REVIEW_DIALOG_SHOWN, isReviewDialogShown);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (viewModel != null && requestId != null && !requestId.trim().isEmpty()) {
            viewModel.startListening(requestId);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (viewModel != null) {
            viewModel.stopListening();
        }
        stopRadarPulse();
        stopActiveStepPulse();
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
        if (alertFeedbackHelper != null) {
            alertFeedbackHelper.release();
            alertFeedbackHelper = null;
        }
        if (isMapInitialized && binding != null && binding.mapViewTracking != null) {
            binding.mapViewTracking.onDetach();
        }
    }

    private void initViews() {
        binding.toolbarTracking.setNavigationOnClickListener(v -> {
            getOnBackPressedDispatcher().onBackPressed();
            UiMotionHelper.applyBackTransition(this);
        });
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

        UiMotionHelper.attachPressScale(binding.btnCancelRequest);
        UiMotionHelper.attachPressScale(binding.btnCallTech);
        UiMotionHelper.attachPressScale(binding.btnOpenReviewDialog);
    }

    private void observeViewModel() {
        viewModel.getRequest().observe(this, request -> {
            if (request != null) {
                currentRequest = request;
                if (alertTransitionDetector.onRequestStatusUpdated(request.getTrangThai())) {
                    if (alertFeedbackHelper != null) {
                        alertFeedbackHelper.playSuccessAlert();
                    }
                    notifyStatusChanged(request.getTrangThai());
                }
                updateRequestUI(request);
            }
        });

        viewModel.getQuotations().observe(this, quotations -> {
            long aiMaxPrice = (currentRequest != null && currentRequest.getChanDoanAi() != null)
                    ? currentRequest.getChanDoanAi().getEstimatedMaxPrice() : 0;
            quoteAdapter.updateQuotes(quotations, aiMaxPrice);
            updateQuotesVisibility(quotations);

            if (skipInitialPlaceholderQuotes) {
                skipInitialPlaceholderQuotes = false;
                if (quotations == null || quotations.isEmpty()) {
                    return;
                }
            }

            boolean hasNewQuote = alertTransitionDetector.onQuotesUpdated(extractQuoteIds(quotations));
            String status = currentRequest != null && currentRequest.getTrangThai() != null
                    ? currentRequest.getTrangThai()
                    : Constants.STATUS_CHO_BAO_GIA;
            if (hasNewQuote && Constants.STATUS_CHO_BAO_GIA.equals(status)) {
                if (alertFeedbackHelper != null) {
                    alertFeedbackHelper.playQuoteAlert();
                }
                notifyNewQuoteArrived(quotations);
            }
        });

        viewModel.getIsProcessing().observe(this, processing ->
                binding.btnCancelRequest.setEnabled(!Boolean.TRUE.equals(processing)));

        viewModel.getToastMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                String lower = msg.toLowerCase(Locale.getDefault());
                if (lower.contains("lỗi") || lower.contains("không thể") || lower.contains("thất bại")) {
                    FixNowToast.showError(RequestTrackingActivity.this, msg);
                } else if (lower.contains("hủy")) {
                    FixNowToast.showWarning(RequestTrackingActivity.this, msg);
                } else {
                    FixNowToast.showSuccess(RequestTrackingActivity.this, msg);
                }
                viewModel.clearToastMessage();
            }
        });

        viewModel.getAcceptSuccess().observe(this, success -> {
            if (Boolean.TRUE.equals(success)) {
                viewModel.clearActionEvents();
            }
        });

        viewModel.getCancelSuccess().observe(this, success -> {
            if (Boolean.TRUE.equals(success)) {
                viewModel.clearActionEvents();
            }
        });
    }

    private void notifyNewQuoteArrived(List<BaoGia> quotations) {
        String title = getString(R.string.tracking_quote_banner_title);
        String message = getString(R.string.tracking_quote_banner_msg);
        if (quotations != null && !quotations.isEmpty()) {
            BaoGia latest = quotations.get(0);
            if (latest != null && latest.getGiaDeXuat() > 0) {
                String techName = (latest.getTenTho() != null && !latest.getTenTho().trim().isEmpty())
                        ? latest.getTenTho().trim()
                        : "Thợ gần bạn";
                message = getString(
                        R.string.tracking_quote_banner_msg_detail,
                        techName,
                        RepairRepository.formatVnd(latest.getGiaDeXuat())
                );
            }
        }
        FixNowBanner.show(
                this,
                FixNowBanner.Type.QUOTE,
                title,
                message,
                getString(R.string.tracking_quote_banner_action),
                this::scrollToQuotes
        );
        FixNowNotificationHelper.postQuoteAlert(this, requestId, title, message);
    }

    private void notifyStatusChanged(String status) {
        if (status == null || Constants.STATUS_CHO_BAO_GIA.equals(status)) {
            return;
        }
        String title = getString(R.string.tracking_status_banner_title);
        String message;
        FixNowBanner.Type bannerType;

        switch (status) {
            case Constants.STATUS_DA_CHOT:
                message = getString(R.string.tracking_status_accepted_msg);
                bannerType = FixNowBanner.Type.SUCCESS;
                break;
            case Constants.STATUS_DANG_SUA:
                message = getString(R.string.tracking_status_repairing_msg);
                bannerType = FixNowBanner.Type.INFO;
                break;
            case Constants.STATUS_CHO_NGHIEM_THU:
                message = getString(R.string.tracking_status_ready_review_msg);
                bannerType = FixNowBanner.Type.SUCCESS;
                break;
            case Constants.STATUS_HOAN_THANH:
                message = getString(R.string.tracking_status_completed_msg);
                bannerType = FixNowBanner.Type.SUCCESS;
                break;
            case Constants.STATUS_DA_HUY:
                message = getString(R.string.tracking_status_cancelled_msg);
                bannerType = FixNowBanner.Type.WARNING;
                break;
            default:
                return;
        }

        FixNowBanner.show(this, bannerType, title, message);
        FixNowNotificationHelper.postStatusAlert(this, requestId, title, message);
    }

    private void scrollToQuotes() {
        if (binding == null) {
            return;
        }
        binding.scrollTracking.post(() -> {
            if (binding != null) {
                binding.scrollTracking.smoothScrollTo(0, binding.tvQuotesHeader.getTop());
            }
        });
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
        if (radarRingAnimator == null || !radarRingAnimator.isRunning()) {
            UiMotionHelper.stopRadarRipple(radarRingAnimator, binding.viewRadarRing);
            radarRingAnimator = UiMotionHelper.startRadarRipple(binding.viewRadarRing);
        }
    }

    private void stopRadarPulse() {
        if (binding != null) {
            FixBotFeedbackHelper.stopPulseAnimation(radarPulseAnimator, binding.ivMascotRadar);
            UiMotionHelper.stopRadarRipple(radarRingAnimator, binding.viewRadarRing);
        }
        radarPulseAnimator = null;
        radarRingAnimator = null;
    }

    private void stopActiveStepPulse() {
        FixBotFeedbackHelper.stopPulseAnimation(activeStepPulseAnimator, pulsingStepView);
        activeStepPulseAnimator = null;
        pulsingStepView = null;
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
                updateStepperState(1, false, 25, R.color.primary);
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
                updateStepperState(2, false, 50, R.color.primary);
                displayAcceptedTechInfo(request, true);
                binding.btnOpenReviewDialog.setVisibility(View.GONE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_DANG_SUA:
                binding.tvCurrentStageName.setText("Giai đoạn 3: Thợ đang tiến hành sửa chữa");
                updateStepperState(3, false, 75, R.color.primary);
                displayAcceptedTechInfo(request, true);
                binding.btnOpenReviewDialog.setVisibility(View.GONE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_CHO_NGHIEM_THU:
                binding.tvCurrentStageName.setText("Giai đoạn 4: Thợ đã hoàn tất - Chờ bạn nghiệm thu");
                updateStepperState(4, false, 90, R.color.tertiary_container);
                displayAcceptedTechInfo(request, false);
                binding.btnOpenReviewDialog.setVisibility(View.VISIBLE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                showReviewDialogIfNeeded(request);
                break;

            case Constants.STATUS_HOAN_THANH:
                binding.tvCurrentStageName.setText("Giai đoạn 4: Đã hoàn tất sửa chữa & Kích hoạt bảo hành");
                updateStepperState(4, true, 100, R.color.tertiary_container);
                displayAcceptedTechInfo(request, false);
                binding.btnOpenReviewDialog.setVisibility(View.GONE);
                hideQuotesAuctionSection();
                binding.btnCancelRequest.setVisibility(View.GONE);
                break;

            case Constants.STATUS_DA_HUY:
                binding.tvCurrentStageName.setText("Yêu cầu sửa chữa này đã được hủy");
                updateStepperState(0, false, 0, R.color.error);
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

    private void updateStepperState(int currentStep, boolean allDone, int progress, int indicatorColorRes) {
        stopActiveStepPulse();
        binding.progressStepper.setProgress(progress);
        binding.progressStepper.setIndicatorColor(ContextCompat.getColor(this, indicatorColorRes));

        styleStepNode(binding.tvStepCircle1, binding.ivStepCheck1, binding.tvStep1, 1, currentStep, allDone);
        styleStepNode(binding.tvStepCircle2, binding.ivStepCheck2, binding.tvStep2, 2, currentStep, allDone);
        styleStepNode(binding.tvStepCircle3, binding.ivStepCheck3, binding.tvStep3, 3, currentStep, allDone);
        styleStepNode(binding.tvStepCircle4, binding.ivStepCheck4, binding.tvStep4, 4, currentStep, allDone);
    }

    private void styleStepNode(
            TextView circle,
            ImageView checkIcon,
            TextView label,
            int stepIndex,
            int currentStep,
            boolean allDone
    ) {
        boolean isCompleted = currentStep > 0 && (allDone || stepIndex < currentStep);
        boolean isActive = currentStep > 0 && !allDone && stepIndex == currentStep;

        if (isCompleted) {
            circle.setVisibility(View.GONE);
            checkIcon.setVisibility(View.VISIBLE);
            label.setTextColor(ContextCompat.getColor(this, R.color.pill_success_fg));
            label.setTypeface(null, Typeface.BOLD);
        } else if (isActive) {
            checkIcon.setVisibility(View.GONE);
            circle.setVisibility(View.VISIBLE);
            circle.setBackgroundResource(R.drawable.bg_stepper_circle_active);
            circle.setTextColor(ContextCompat.getColor(this, R.color.on_primary));
            label.setTextColor(ContextCompat.getColor(this, R.color.primary));
            label.setTypeface(null, Typeface.BOLD);

            pulsingStepView = circle;
            activeStepPulseAnimator = FixBotFeedbackHelper.startPulseAnimation(circle);
        } else {
            checkIcon.setVisibility(View.GONE);
            circle.setVisibility(View.VISIBLE);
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
            int etaMinutes = Math.max(2, (int) Math.round(distKm * 3.5));
            binding.tvLiveTrackingStatus.setText(String.format(
                    Locale.getDefault(),
                    "Thợ đang di chuyển • Cách bạn %.1f km",
                    distKm
            ));
            binding.tvMapEtaBadge.setText(getString(R.string.tracking_eta_live, distKm, etaMinutes));

            GeoPoint midpoint = new GeoPoint((custLat + techLat) / 2.0, (custLng + techLng) / 2.0);
            binding.mapViewTracking.getController().animateTo(midpoint);
        } else {
            binding.tvLiveTrackingStatus.setText("Đang chờ cập nhật vị trí trực tiếp từ thợ...");
            binding.tvMapEtaBadge.setText(R.string.tracking_eta_waiting);
            binding.mapViewTracking.getController().animateTo(new GeoPoint(custLat, custLng));
        }
    }

    private void callTechnician() {
        String phone = currentRequest != null ? currentRequest.getSoDienThoaiTho() : null;
        if (phone == null || phone.trim().isEmpty()) {
            FixNowToast.showWarning(this, R.string.tracking_no_tech_phone);
            return;
        }
        Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim()));
        try {
            startActivity(dialIntent);
        } catch (ActivityNotFoundException e) {
            FixNowToast.showError(this, R.string.tracking_dialer_unsupported);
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
        CompleteAndReviewDialog dialog = CompleteAndReviewDialog.newInstance(request, this);
        dialog.show(getSupportFragmentManager(), "CompleteAndReviewDialog");
    }

    @Override
    public void onCompleted(BaoHanhDanhGia baoHanh) {
        if (!isFinishing() && !isDestroyed()) {
            FixNowToast.showSuccess(RequestTrackingActivity.this, R.string.tracking_review_thanks);
        }
    }

    private void showConfirmAcceptQuoteDialog(BaoGia quote) {
        String techName = (quote.getTenTho() != null && !quote.getTenTho().trim().isEmpty())
                ? quote.getTenTho().trim()
                : "Thợ sửa chữa";
        String priceText = RepairRepository.formatVnd(quote.getGiaDeXuat());
        FixNowConfirmBottomSheet.show(
                this,
                getString(R.string.tracking_confirm_accept_title),
                getString(R.string.tracking_confirm_accept_msg, techName, priceText),
                getString(R.string.tracking_confirm_accept_ok),
                getString(R.string.tracking_confirm_accept_cancel),
                false,
                () -> viewModel.acceptQuotation(requestId, quote)
        );
    }

    private void showCancelConfirmDialog() {
        FixNowConfirmBottomSheet.show(
                this,
                getString(R.string.tracking_confirm_cancel_title),
                getString(R.string.tracking_confirm_cancel_msg),
                getString(R.string.tracking_confirm_cancel_ok),
                getString(R.string.tracking_confirm_cancel_keep),
                true,
                () -> viewModel.cancelRequest(requestId)
        );
    }

    private List<String> extractQuoteIds(List<BaoGia> quotations) {
        List<String> quoteIds = new ArrayList<>();
        if (quotations != null) {
            for (BaoGia quote : quotations) {
                if (quote != null && quote.getMaBaoGia() != null) {
                    quoteIds.add(quote.getMaBaoGia());
                }
            }
        }
        return quoteIds;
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
