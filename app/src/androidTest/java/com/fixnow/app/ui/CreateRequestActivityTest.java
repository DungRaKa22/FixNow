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
import static org.hamcrest.Matchers.containsString;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.rule.GrantPermissionRule;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.ui.customer.CreateRequestActivity;
import com.fixnow.app.utils.Constants;
import com.google.android.material.textfield.TextInputLayout;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Espresso UI tests for {@link CreateRequestActivity} verifying Intent extra prefill
 * and client-side description validation without triggering permission dialogs or network calls.
 */
@RunWith(AndroidJUnit4.class)
public class CreateRequestActivityTest {

    @Rule
    public GrantPermissionRule permissionRule = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ? GrantPermissionRule.grant(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.POST_NOTIFICATIONS
            )
            : GrantPermissionRule.grant(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            );

    @Before
    public void ensureLoggedOut() {
        // Prevent profile preload from hitting Firestore during instrumentation tests.
        AuthRepository.getInstance().signOut();
    }

    @Test
    public void intentExtrasPrefillCategoryAndAddress_andEmptyDescriptionShowsError() {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, CreateRequestActivity.class);
        intent.putExtra(CreateRequestActivity.EXTRA_CATEGORY, Constants.CAT_DIEN);
        intent.putExtra(CreateRequestActivity.EXTRA_ADDRESS, "123 Xuan Thuy");

        try (ActivityScenario<CreateRequestActivity> scenario = ActivityScenario.launch(intent)) {
            onView(withId(R.id.tvSelectedCategoryBadge))
                    .perform(scrollTo())
                    .check(matches(allOf(
                            isDisplayed(),
                            withText(containsString(context.getString(R.string.skill_dien)))
                    )));

            onView(withId(R.id.etAddress))
                    .perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText("123 Xuan Thuy"))));

            onView(withId(R.id.etDescription))
                    .perform(scrollTo(), replaceText(""), closeSoftKeyboard());
            onView(withId(R.id.btnSubmitRequest)).perform(scrollTo(), click());

            onView(withId(R.id.tilDescription))
                    .perform(scrollTo())
                    .check(matches(hasTextInputLayoutError()));
            onView(withId(R.id.progressBarSubmit))
                    .check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }

    @Test
    public void launchWithPrefillDescriptionExtra_populatesDescriptionInput() {
        Context context = ApplicationProvider.getApplicationContext();
        String expected = "[Yêu cầu bảo hành #BH-REQ-1 - Thợ: Hùng] Sự cố tái diễn: Chập aptomat";
        Intent intent = new Intent(context, CreateRequestActivity.class);
        intent.putExtra(CreateRequestActivity.EXTRA_CATEGORY, Constants.CAT_DIEN);
        intent.putExtra(CreateRequestActivity.EXTRA_PREFILL_DESCRIPTION, expected);

        try (ActivityScenario<CreateRequestActivity> scenario = ActivityScenario.launch(intent)) {
            onView(withId(R.id.etDescription))
                    .perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), withText(expected))));
        }
    }

    @Test
    public void launchWithoutCategoryExtra_hidesSelectedCategoryBadge() {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, CreateRequestActivity.class);

        try (ActivityScenario<CreateRequestActivity> scenario = ActivityScenario.launch(intent)) {
            onView(withId(R.id.tvSelectedCategoryBadge))
                    .check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }

    @Test
    public void videoAttachmentButtonsAreDisplayed() {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, CreateRequestActivity.class);

        try (ActivityScenario<CreateRequestActivity> scenario = ActivityScenario.launch(intent)) {
            onView(withId(R.id.btnRecordVideo))
                    .perform(scrollTo())
                    .check(matches(isDisplayed()));
            onView(withId(R.id.btnPickVideo))
                    .perform(scrollTo())
                    .check(matches(isDisplayed()));
        }
    }

    private static Matcher<View> hasTextInputLayoutError() {
        return new BoundedMatcher<View, TextInputLayout>(TextInputLayout.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("TextInputLayout with non-empty error");
            }

            @Override
            protected boolean matchesSafely(TextInputLayout view) {
                CharSequence error = view.getError();
                return error != null && !error.toString().trim().isEmpty();
            }
        };
    }
}
