package com.fixnow.app.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.ui.customer.WarrantyHistoryActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Espresso UI tests for {@link WarrantyHistoryActivity} verifying offline-safe
 * toolbar and offline warranty banner rendering without network/auth dependencies.
 */
@RunWith(AndroidJUnit4.class)
public class WarrantyHistoryActivityTest {

    @Before
    public void ensureLoggedOut() {
        // Exercise unauthenticated offline state without triggering Firestore queries.
        AuthRepository.getInstance().signOut();
    }

    @Test
    public void warrantyHistoryScreen_displaysToolbarAndOfflineBannerWithoutCrashing() {
        try (ActivityScenario<WarrantyHistoryActivity> scenario =
                     ActivityScenario.launch(WarrantyHistoryActivity.class)) {

            onView(withId(R.id.toolbarWarranty))
                    .check(matches(allOf(
                            isDisplayed(),
                            hasDescendant(withText(R.string.toolbar_warranty_title))
                    )));

            onView(withId(R.id.layoutOfflineBanner)).check(matches(isDisplayed()));
            onView(withText(R.string.badge_offline_warranty)).check(matches(isDisplayed()));
            onView(withId(R.id.progressWarranty)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withId(R.id.layoutEmptyWarranties)).check(matches(isDisplayed()));
        }
    }
}
