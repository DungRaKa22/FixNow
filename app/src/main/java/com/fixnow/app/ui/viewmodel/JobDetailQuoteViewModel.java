package com.fixnow.app.ui.viewmodel;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.utils.FixBotFeedbackHelper;

/**
 * ViewModel cho màn hình chi tiết đơn và gửi báo giá của thợ ({@code JobDetailQuoteActivity}).
 */
public class JobDetailQuoteViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final GeoTechnicianRepository geoRepository;

    private final MutableLiveData<NguoiDung> technicianProfile = new MutableLiveData<>();
    private final MutableLiveData<FixBotFeedbackHelper.QuotePriceFeedback> priceFeedback = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isSubmitting = new MutableLiveData<>(false);
    private final MutableLiveData<String> submitSuccessQuoteId = new MutableLiveData<>();
    private final MutableLiveData<String> quotedPriceError = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();

    private boolean isLoadingProfile = false;

    public JobDetailQuoteViewModel() {
        this(AuthRepository.getInstance(), GeoTechnicianRepository.getInstance());
    }

    public JobDetailQuoteViewModel(@NonNull AuthRepository authRepository,
                                   @NonNull GeoTechnicianRepository geoRepository) {
        this.authRepository = authRepository;
        this.geoRepository = geoRepository;
    }

    public LiveData<NguoiDung> getTechnicianProfile() {
        return technicianProfile;
    }

    public LiveData<FixBotFeedbackHelper.QuotePriceFeedback> getPriceFeedback() {
        return priceFeedback;
    }

    public LiveData<Boolean> getIsSubmitting() {
        return isSubmitting;
    }

    public LiveData<String> getSubmitSuccessQuoteId() {
        return submitSuccessQuoteId;
    }

    public LiveData<String> getQuotedPriceError() {
        return quotedPriceError;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public void loadTechnicianProfile() {
        if (isLoadingProfile || technicianProfile.getValue() != null) {
            return;
        }
        isLoadingProfile = true;
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                isLoadingProfile = false;
                updateLiveData(technicianProfile, user);
            }

            @Override
            public void onError(Exception exception) {
                isLoadingProfile = false;
            }
        });
    }

    public void evaluatePriceInput(@Nullable String rawPrice, long aiMin, long aiMax) {
        if (quotedPriceError.getValue() != null) {
            updateLiveData(quotedPriceError, null);
        }
        long proposedPrice = parsePriceSafely(rawPrice);
        FixBotFeedbackHelper.QuotePriceFeedback feedback =
                FixBotFeedbackHelper.evaluateQuotePrice(proposedPrice, aiMin, aiMax);
        updateLiveData(priceFeedback, feedback);
    }

    public void submitQuotation(@Nullable YeuCauSuaChua job,
                                double distanceKm,
                                @Nullable String rawPrice,
                                @Nullable String costDetails,
                                @Nullable String rawEta) {
        if (job == null || job.getMaYeuCau() == null || job.getMaYeuCau().trim().isEmpty()) {
            updateLiveData(toastMessage, "Không tìm thấy dữ liệu yêu cầu");
            return;
        }

        String priceStr = rawPrice != null ? rawPrice.trim() : "";
        if (priceStr.isEmpty()) {
            updateLiveData(quotedPriceError, "Vui lòng nhập giá đề xuất");
            return;
        }
        updateLiveData(quotedPriceError, null);

        long price = parsePriceSafely(priceStr);
        if (price <= 0L) {
            updateLiveData(quotedPriceError, "Giá phải lớn hơn 0");
            return;
        }

        if (Boolean.TRUE.equals(isSubmitting.getValue())) {
            return;
        }

        String safeCostDetails = costDetails != null ? costDetails.trim() : "";
        int eta = parseEtaSafely(rawEta);

        updateLiveData(isSubmitting, true);

        BaoGia quotation = new BaoGia();
        quotation.setMaYeuCau(job.getMaYeuCau());
        quotation.setGiaDeXuat(price);
        quotation.setChiTietChiPhi(safeCostDetails);
        quotation.setThoiGianDuKienPhut(eta);
        quotation.setKhoangCachKm(distanceKm);

        NguoiDung currentTech = technicianProfile.getValue();
        if (currentTech != null) {
            quotation.setMaTho(currentTech.getUid());
            quotation.setTenTho(currentTech.getHoTen() != null ? currentTech.getHoTen() : "Thợ Sửa Chữa");
            quotation.setSoDienThoaiTho(currentTech.getSoDienThoai() != null ? currentTech.getSoDienThoai() : "");
            quotation.setAnhTho(currentTech.getAnhDaiDien() != null ? currentTech.getAnhDaiDien() : "");
            quotation.setDiemDanhGiaTho(currentTech.getDiemDanhGia() > 0 ? currentTech.getDiemDanhGia() : 5.0);
            quotation.setSoDonThoHoanThanh(currentTech.getSoDonHoanThanh());
        } else {
            String fallbackUid = authRepository.getCurrentUserId() != null
                    ? authRepository.getCurrentUserId()
                    : "tech_demo";
            quotation.setMaTho(fallbackUid);
            quotation.setTenTho("Thợ FixNow");
            quotation.setDiemDanhGiaTho(5.0);
        }

        geoRepository.submitQuotation(quotation, new GeoTechnicianRepository.Callback<String>() {
            @Override
            public void onSuccess(String quoteId) {
                updateLiveData(isSubmitting, false);
                updateLiveData(toastMessage, "Đã gửi báo giá thành công tới khách hàng!");
                updateLiveData(submitSuccessQuoteId, quoteId);
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isSubmitting, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Gửi báo giá thất bại";
                updateLiveData(toastMessage, msg);
            }
        });
    }

    public static long parsePriceSafely(@Nullable String raw) {
        if (raw == null) {
            return 0L;
        }
        String cleaned = raw.trim().replace(".", "").replace(",", "");
        if (cleaned.isEmpty()) {
            return 0L;
        }
        try {
            return Long.parseLong(cleaned);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static int parseEtaSafely(@Nullable String rawEta) {
        if (rawEta == null || rawEta.trim().isEmpty()) {
            return 15;
        }
        try {
            int parsed = Integer.parseInt(rawEta.trim());
            return parsed > 0 ? parsed : 15;
        } catch (NumberFormatException e) {
            return 15;
        }
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    public void clearSubmitSuccessQuoteId() {
        updateLiveData(submitSuccessQuoteId, null);
    }

    private static <T> void updateLiveData(MutableLiveData<T> liveData, T value) {
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            liveData.setValue(value);
        } else {
            liveData.postValue(value);
        }
    }
}
