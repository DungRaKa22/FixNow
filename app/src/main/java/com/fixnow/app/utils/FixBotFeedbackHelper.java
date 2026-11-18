package com.fixnow.app.utils;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.view.View;

/**
 * Helper cung cấp phản hồi ngữ cảnh của linh vật FixBot cho giá báo thợ,
 * lời thoại chào theo vai trò và hiệu ứng pulse nhẹ trên UI.
 */
public final class FixBotFeedbackHelper {

    public enum QuoteAdviceLevel {
        EMPTY,
        IN_AI_RANGE,
        SLIGHTLY_HIGH,
        OVER_PRICE_ALERT,
        NO_AI_REF
    }

    public static class QuotePriceFeedback {
        public final QuoteAdviceLevel level;
        public final int overPercent;
        public final String message;

        public QuotePriceFeedback(QuoteAdviceLevel level, int overPercent, String message) {
            this.level = level;
            this.overPercent = overPercent;
            this.message = message;
        }
    }

    private FixBotFeedbackHelper() {
        // Prevent instantiation
    }

    /**
     * Đánh giá mức giá thợ đề xuất so với khung tham chiếu AI.
     * Phương thức thuần Java, không phụ thuộc Android framework để dễ kiểm thử đơn vị.
     */
    public static QuotePriceFeedback evaluateQuotePrice(long proposedPrice, long aiMinPrice, long aiMaxPrice) {
        if (proposedPrice <= 0L) {
            return new QuotePriceFeedback(
                    QuoteAdviceLevel.EMPTY,
                    0,
                    "FixBot: Nhập mức giá dự kiến để đối chiếu khung tham chiếu AI."
            );
        }

        if (aiMaxPrice <= 0L) {
            return new QuotePriceFeedback(
                    QuoteAdviceLevel.NO_AI_REF,
                    0,
                    "FixBot: Đơn chưa có khung giá AI — hãy báo mức giá hợp lý và ghi rõ hạng mục."
            );
        }

        if (proposedPrice <= aiMaxPrice) {
            return new QuotePriceFeedback(
                    QuoteAdviceLevel.IN_AI_RANGE,
                    0,
                    "FixBot: Giá nằm trong khung chuẩn AI, dễ được khách chốt!"
            );
        }

        int overPercent = (int) Math.round(((double) (proposedPrice - aiMaxPrice) / aiMaxPrice) * 100.0);
        double maxBeforeAlert = aiMaxPrice * 1.3;
        boolean isOverAlert = maxBeforeAlert < Long.MAX_VALUE && proposedPrice > (long) maxBeforeAlert;

        if (isOverAlert) {
            return new QuotePriceFeedback(
                    QuoteAdviceLevel.OVER_PRICE_ALERT,
                    overPercent,
                    "FixBot cảnh báo: Cao hơn " + overPercent + "% trần AI (>1.3x), khách sẽ thấy cảnh báo giá cao!"
            );
        }

        return new QuotePriceFeedback(
                QuoteAdviceLevel.SLIGHTLY_HIGH,
                overPercent,
                "FixBot: Cao hơn " + overPercent + "% trần AI — hãy ghi rõ vật tư/công để tăng tỷ lệ chốt."
        );
    }

    /**
     * Trả về lời thoại chào mừng của FixBot tương ứng từng vai trò người dùng.
     */
    public static String getRoleWelcomeSpeech(String vaiTro) {
        if (Constants.ROLE_KHACH_HANG.equals(vaiTro)) {
            return "FixBot giúp bạn chẩn đoán lỗi bằng AI & tìm thợ uy tín trong 15 phút!";
        }
        if (Constants.ROLE_CHU_TRO.equals(vaiTro)) {
            return "FixBot hỗ trợ quản lý bảo trì mọi phòng trọ của bạn nhanh chóng!";
        }
        if (Constants.ROLE_THO.equals(vaiTro)) {
            return "Bật radar nhận việc quanh 5km, báo giá minh bạch không chiết khấu ẩn!";
        }
        return "Chào mừng đến FixNow! Chọn vai trò phù hợp để FixBot đồng hành cùng bạn.";
    }

    /**
     * Bật hiệu ứng pulse nhẹ (scale + alpha) cho icon/linh vật FixBot khi đang quét AI hoặc radar.
     */
    public static ObjectAnimator startPulseAnimation(View view) {
        if (view == null) {
            return null;
        }
        PropertyValuesHolder scaleX = PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.08f);
        PropertyValuesHolder scaleY = PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.08f);
        PropertyValuesHolder alpha = PropertyValuesHolder.ofFloat(View.ALPHA, 1.0f, 0.78f);

        ObjectAnimator animator = ObjectAnimator.ofPropertyValuesHolder(view, scaleX, scaleY, alpha);
        animator.setDuration(750L);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.start();
        return animator;
    }

    /**
     * Dừng hiệu ứng pulse an toàn và khôi phục trạng thái hiển thị ban đầu cho View.
     */
    public static void stopPulseAnimation(ObjectAnimator animator, View view) {
        if (animator != null) {
            animator.cancel();
        }
        if (view != null) {
            view.setScaleX(1.0f);
            view.setScaleY(1.0f);
            view.setAlpha(1.0f);
        }
    }
}
