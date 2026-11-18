package com.fixnow.app.utils;

import com.fixnow.app.utils.FixBotFeedbackHelper.QuoteAdviceLevel;
import com.fixnow.app.utils.FixBotFeedbackHelper.QuotePriceFeedback;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class FixBotFeedbackHelperTest {

    @Test
    public void testEvaluateQuotePriceThresholdsAndZeroMax() {
        long aiMin = 180_000L;
        long aiMax = 300_000L;

        // Giá <= 0 -> EMPTY
        QuotePriceFeedback zeroPrice = FixBotFeedbackHelper.evaluateQuotePrice(0L, aiMin, aiMax);
        assertEquals(QuoteAdviceLevel.EMPTY, zeroPrice.level);
        assertEquals(0, zeroPrice.overPercent);
        assertNotNull(zeroPrice.message);
        assertFalse(zeroPrice.message.trim().isEmpty());

        QuotePriceFeedback negativePrice = FixBotFeedbackHelper.evaluateQuotePrice(-50_000L, aiMin, aiMax);
        assertEquals(QuoteAdviceLevel.EMPTY, negativePrice.level);

        QuotePriceFeedback zeroPriceNoAi = FixBotFeedbackHelper.evaluateQuotePrice(0L, 0L, 0L);
        assertEquals(QuoteAdviceLevel.EMPTY, zeroPriceNoAi.level);

        // Giá nằm trong khung [180000, 300000] -> IN_AI_RANGE
        QuotePriceFeedback inRange = FixBotFeedbackHelper.evaluateQuotePrice(240_000L, aiMin, aiMax);
        assertEquals(QuoteAdviceLevel.IN_AI_RANGE, inRange.level);
        assertEquals(0, inRange.overPercent);
        assertNotNull(inRange.message);
        assertFalse(inRange.message.trim().isEmpty());

        QuotePriceFeedback exactMax = FixBotFeedbackHelper.evaluateQuotePrice(300_000L, aiMin, aiMax);
        assertEquals(QuoteAdviceLevel.IN_AI_RANGE, exactMax.level);
        assertEquals(0, exactMax.overPercent);

        // Giá > max và <= 1.3 * max -> SLIGHTLY_HIGH
        QuotePriceFeedback slightlyHigh = FixBotFeedbackHelper.evaluateQuotePrice(350_000L, aiMin, aiMax);
        assertEquals(QuoteAdviceLevel.SLIGHTLY_HIGH, slightlyHigh.level);
        assertTrue(slightlyHigh.overPercent > 0);
        assertNotNull(slightlyHigh.message);
        assertFalse(slightlyHigh.message.trim().isEmpty());

        // Đúng 1.3 * max = 390000 -> SLIGHTLY_HIGH
        QuotePriceFeedback exactThreshold = FixBotFeedbackHelper.evaluateQuotePrice(390_000L, aiMin, aiMax);
        assertEquals(QuoteAdviceLevel.SLIGHTLY_HIGH, exactThreshold.level);
        assertEquals(30, exactThreshold.overPercent);

        // Vượt > 1.3 * max -> OVER_PRICE_ALERT với overPercent chính xác (40%)
        QuotePriceFeedback overAlert = FixBotFeedbackHelper.evaluateQuotePrice(420_000L, aiMin, aiMax);
        assertEquals(QuoteAdviceLevel.OVER_PRICE_ALERT, overAlert.level);
        assertEquals(40, overAlert.overPercent);
        assertNotNull(overAlert.message);
        assertFalse(overAlert.message.trim().isEmpty());

        // aiMaxPrice <= 0 -> NO_AI_REF
        QuotePriceFeedback noAiRef = FixBotFeedbackHelper.evaluateQuotePrice(250_000L, 0L, 0L);
        assertEquals(QuoteAdviceLevel.NO_AI_REF, noAiRef.level);
        assertEquals(0, noAiRef.overPercent);
        assertNotNull(noAiRef.message);
        assertFalse(noAiRef.message.trim().isEmpty());

        QuotePriceFeedback negativeMaxRef = FixBotFeedbackHelper.evaluateQuotePrice(250_000L, 0L, -100L);
        assertEquals(QuoteAdviceLevel.NO_AI_REF, negativeMaxRef.level);
    }

    @Test
    public void testRoleWelcomeSpeechHandlesNullAndAllRoles() {
        String customerSpeech = FixBotFeedbackHelper.getRoleWelcomeSpeech(Constants.ROLE_KHACH_HANG);
        String landlordSpeech = FixBotFeedbackHelper.getRoleWelcomeSpeech(Constants.ROLE_CHU_TRO);
        String techSpeech = FixBotFeedbackHelper.getRoleWelcomeSpeech(Constants.ROLE_THO);
        String nullSpeech = FixBotFeedbackHelper.getRoleWelcomeSpeech(null);

        for (String speech : Arrays.asList(customerSpeech, landlordSpeech, techSpeech, nullSpeech)) {
            assertNotNull(speech);
            assertFalse("Lời thoại FixBot không được rỗng", speech.trim().isEmpty());
        }

        Set<String> uniqueSpeeches = new HashSet<>(Arrays.asList(
                customerSpeech, landlordSpeech, techSpeech, nullSpeech
        ));
        assertEquals("Mỗi vai trò và mặc định phải có câu chào riêng", 4, uniqueSpeeches.size());
    }
}
