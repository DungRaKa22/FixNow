package com.fixnow.app.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.ui.auth.LoginActivity;
import com.google.android.material.textfield.TextInputLayout;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Espresso UI tests for {@link LoginActivity} covering header visibility and
 * offline client-side email/password validation without Firebase network calls.
 */
@RunWith(AndroidJUnit4.class)
public class LoginActivityTest {

    @Before
    public void ensureLoggedOut() {
        // Keep LoginActivity on the auth form without triggering session auto-redirect.
        AuthRepository.getInstance().signOut();
    }

    @Test
    public void brandHeaderAndLoginInputs_areDisplayed() {
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.cardBrandHeader)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.ivMascotLogin)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.tvBrandBadge)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText(R.string.brand_fixnow_vn))));
            onView(withId(R.id.tvFixBotWelcome)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText(R.string.fixbot_welcome_login))));

            onView(withId(R.id.etEmail)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.etPassword)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.btnLogin)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText(R.string.btn_login))));
            onView(withId(R.id.btnGoogleSignIn)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText(R.string.btn_google_sign_in))));
        }
    }

    @Test
    public void emptyEmail_triggersValidationErrorOnTilEmailWithoutNetworkCall() {
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.etEmail)).perform(scrollTo(), replaceText(""), closeSoftKeyboard());
            onView(withId(R.id.btnLogin)).perform(scrollTo(), click());

            onView(withId(R.id.tilEmail)).perform(scrollTo()).check(matches(hasTilError(true)));
            onView(withId(R.id.tilPassword)).perform(scrollTo()).check(matches(hasTilError(false)));
            onView(withId(R.id.progressBar)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }

    @Test
    public void invalidEmail_triggersValidationErrorOnTilEmailWithoutNetworkCall() {
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.etEmail)).perform(scrollTo(), replaceText("invalid-email"), closeSoftKeyboard());
            onView(withId(R.id.btnLogin)).perform(scrollTo(), click());

            onView(withId(R.id.tilEmail)).perform(scrollTo()).check(matches(hasTilError(true)));
            onView(withId(R.id.tilPassword)).perform(scrollTo()).check(matches(hasTilError(false)));
            onView(withId(R.id.progressBar)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }

    @Test
    public void shortPassword_triggersValidationErrorOnTilPasswordWithoutNetworkCall() {
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.etEmail))
                    .perform(scrollTo(), replaceText("khachhang@fixnow.vn"), closeSoftKeyboard());
            onView(withId(R.id.etPassword))
                    .perform(scrollTo(), replaceText("12345"), closeSoftKeyboard());
            onView(withId(R.id.btnLogin)).perform(scrollTo(), click());

            onView(withId(R.id.tilEmail)).perform(scrollTo()).check(matches(hasTilError(false)));
            onView(withId(R.id.tilPassword)).perform(scrollTo()).check(matches(hasTilError(true)));
            onView(withId(R.id.progressBar)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }

    @Test
    public void forgotPasswordLink_opensResetDialog() {
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.tvForgotPassword)).perform(scrollTo(), click());
            onView(withText(R.string.forgot_password_title)).check(matches(isDisplayed()));
            onView(withText(R.string.forgot_password_submit)).check(matches(isDisplayed()));
        }
    }

    private static Matcher<View> hasTilError(boolean expectedHasError) {
        return new BoundedMatcher<View, TextInputLayout>(TextInputLayout.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText(expectedHasError
                        ? "TextInputLayout with non-empty error"
                        : "TextInputLayout without error");
            }

            @Override
            protected boolean matchesSafely(TextInputLayout view) {
                CharSequence error = view.getError();
                boolean hasError = error != null && !error.toString().trim().isEmpty();
                return hasError == expectedHasError;
            }
        };
    }
}
