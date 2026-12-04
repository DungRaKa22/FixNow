package com.fixnow.app.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isNotChecked;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.fixnow.app.R;
import com.fixnow.app.ui.auth.RegisterRoleActivity;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Espresso UI tests for {@link RegisterRoleActivity} verifying role selection
 * updates FixBot speech and toggles landlord/technician form sections.
 */
@RunWith(AndroidJUnit4.class)
public class RegisterRoleActivityTest {

    @Test
    public void selectingRoles_updatesMascotSpeechAndTogglesRoleSpecificSections() {
        try (ActivityScenario<RegisterRoleActivity> scenario =
                     ActivityScenario.launch(RegisterRoleActivity.class)) {

            // Default selection: ROLE_KHACH_HANG
            assertMascotSpeechMatches(Constants.ROLE_KHACH_HANG);
            onView(withId(R.id.rbRoleKhachHang)).perform(scrollTo()).check(matches(isChecked()));
            onView(withId(R.id.layoutLandlord)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withId(R.id.layoutTechnicianSkills)).check(matches(withEffectiveVisibility(Visibility.GONE)));

            // Select landlord role: ROLE_CHU_TRO
            onView(withId(R.id.cardRoleChuTro)).perform(scrollTo(), click());
            assertMascotSpeechMatches(Constants.ROLE_CHU_TRO);
            onView(withId(R.id.rbRoleChuTro)).perform(scrollTo()).check(matches(isChecked()));
            onView(withId(R.id.rbRoleKhachHang)).perform(scrollTo()).check(matches(isNotChecked()));
            onView(withId(R.id.layoutLandlord)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.layoutTechnicianSkills)).check(matches(withEffectiveVisibility(Visibility.GONE)));

            // Select technician role: ROLE_THO
            onView(withId(R.id.cardRoleTho)).perform(scrollTo(), click());
            assertMascotSpeechMatches(Constants.ROLE_THO);
            onView(withId(R.id.rbRoleTho)).perform(scrollTo()).check(matches(isChecked()));
            onView(withId(R.id.rbRoleChuTro)).perform(scrollTo()).check(matches(isNotChecked()));
            onView(withId(R.id.layoutTechnicianSkills)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.layoutLandlord)).check(matches(withEffectiveVisibility(Visibility.GONE)));

            // Switch back to customer role: ROLE_KHACH_HANG
            onView(withId(R.id.cardRoleKhachHang)).perform(scrollTo(), click());
            assertMascotSpeechMatches(Constants.ROLE_KHACH_HANG);
            onView(withId(R.id.rbRoleKhachHang)).perform(scrollTo()).check(matches(isChecked()));
            onView(withId(R.id.layoutLandlord)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withId(R.id.layoutTechnicianSkills)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }

    @Test
    public void googleOnboardingExtra_hidesEmailPasswordAndPrefillsFullName() {
        Intent intent = new Intent(
                ApplicationProvider.getApplicationContext(),
                RegisterRoleActivity.class
        );
        intent.putExtra(RegisterRoleActivity.EXTRA_GOOGLE_ONBOARDING, true);
        intent.putExtra(RegisterRoleActivity.EXTRA_GOOGLE_NAME, "Minh Google");

        try (ActivityScenario<RegisterRoleActivity> scenario = ActivityScenario.launch(intent)) {
            onView(withId(R.id.tilEmail)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withId(R.id.tilPassword)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withId(R.id.etFullName)).perform(scrollTo())
                    .check(matches(withText("Minh Google")));
            onView(withId(R.id.btnRegister)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText(R.string.btn_complete_google_profile))));
        }
    }

    private static void assertMascotSpeechMatches(String role) {
        onView(withId(R.id.tvMascotSpeech))
                .perform(scrollTo())
                .check(matches(allOf(
                        isDisplayed(),
                        withText(FixBotFeedbackHelper.getRoleWelcomeSpeech(role))
                )));
    }
}
