package com.fixnow.app.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;

import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.fixnow.app.R;
import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.ui.technician.JobDetailQuoteActivity;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;

/**
 * Espresso UI tests for {@link JobDetailQuoteActivity} verifying AI reference card display
 * and real-time FixBot price advisor feedback thresholds.
 */
@RunWith(AndroidJUnit4.class)
public class JobDetailQuoteActivityTest {

    private static final long AI_MIN_PRICE = 180_000L;
    private static final long AI_MAX_PRICE = 300_000L;
    private static final double DISTANCE_KM = 1.2;

    @Before
    public void ensureLoggedOut() {
        // Keep technician profile lookup local/non-blocking during offline UI tests.
        AuthRepository.getInstance().signOut();
    }

    @Test
    public void aiReferenceCardDisplays_andFixBotAdvisorReactsToPriceThresholds() {
        Intent intent = buildJobIntent();

        try (ActivityScenario<JobDetailQuoteActivity> scenario = ActivityScenario.launch(intent)) {
            String expectedPriceRange = RepairRepository.formatVnd(AI_MIN_PRICE)
                    + " – " + RepairRepository.formatVnd(AI_MAX_PRICE);

            onView(withId(R.id.cardAiRef)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.tvAiPriceRef)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText(expectedPriceRange))));
            onView(withId(R.id.tvAiDetectedIssue)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText("Chập aptomat tổng"))));
            onView(withId(R.id.tvJobDistance)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText("Cách 1.2 km"))));

            // In-range price (220,000 inside 180,000..300,000)
            onView(withId(R.id.etQuotedPrice))
                    .perform(scrollTo(), replaceText("220000"), closeSoftKeyboard());
            String expectedInRange = FixBotFeedbackHelper
                    .evaluateQuotePrice(220_000L, AI_MIN_PRICE, AI_MAX_PRICE).message;
            onView(withId(R.id.tvFixBotAdvice))
                    .perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText(expectedInRange))));

            // Over-price alert (>1.3x of 300,000 = >390,000)
            onView(withId(R.id.etQuotedPrice))
                    .perform(scrollTo(), replaceText("450000"), closeSoftKeyboard());
            String expectedOverPrice = FixBotFeedbackHelper
                    .evaluateQuotePrice(450_000L, AI_MIN_PRICE, AI_MAX_PRICE).message;
            onView(withId(R.id.tvFixBotAdvice))
                    .perform(scrollTo())
                    .check(matches(allOf(
                            isDisplayed(),
                            withText(expectedOverPrice),
                            withText(containsString(">1.3x"))
                    )));
        }
    }

    @Test
    public void videoCardIsGoneWhenVideoUrlIsNullOrEmpty() {
        Intent nullVideoIntent = buildJobIntent(null);
        try (ActivityScenario<JobDetailQuoteActivity> scenario = ActivityScenario.launch(nullVideoIntent)) {
            onView(withId(R.id.cardJobVideo))
                    .check(matches(withEffectiveVisibility(Visibility.GONE)));
        }

        Intent emptyVideoIntent = buildJobIntent("");
        try (ActivityScenario<JobDetailQuoteActivity> scenario = ActivityScenario.launch(emptyVideoIntent)) {
            onView(withId(R.id.cardJobVideo))
                    .check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }

    private static Intent buildJobIntent() {
        return buildJobIntent(null);
    }

    private static Intent buildJobIntent(String videoUrl) {
        KetQuaChanDoanAi aiResult = new KetQuaChanDoanAi(
                true,
                Constants.CAT_DIEN,
                "Chập aptomat tổng",
                "CAO",
                AI_MIN_PRICE,
                AI_MAX_PRICE,
                "Bao gồm công kiểm tra và thay thế aptomat",
                Collections.singletonList(Constants.CAT_DIEN),
                "Ngắt cầu dao tổng trước khi kiểm tra"
        );

        YeuCauSuaChua job = new YeuCauSuaChua();
        job.setMaYeuCau("yc_test_quote_001");
        job.setChuyenMon(Constants.CAT_DIEN);
        job.setMoTaSuCo("Aptomat nhảy liên tục khi bật điều hòa");
        job.setDiaChiText("123 Xuân Thủy, Cầu Giấy, Hà Nội");
        job.setChanDoanAi(aiResult);
        job.setVideoUrl(videoUrl);
        job.setTrangThai(Constants.STATUS_CHO_BAO_GIA);

        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), JobDetailQuoteActivity.class);
        intent.putExtra("job", job);
        intent.putExtra("distanceKm", DISTANCE_KM);
        return intent;
    }
}
