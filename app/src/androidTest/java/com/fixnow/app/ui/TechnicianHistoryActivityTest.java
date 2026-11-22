package com.fixnow.app.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.ui.technician.TechnicianHistoryActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TechnicianHistoryActivityTest {

    @Before
    public void ensureLoggedOut() {
        AuthRepository.getInstance().signOut();
    }

    @Test
    public void earningsCardAndFilterChips_areDisplayedAndInteractiveOffline() {
        try (ActivityScenario<TechnicianHistoryActivity> scenario =
                     ActivityScenario.launch(TechnicianHistoryActivity.class)) {
            onView(withId(R.id.toolbarTechHistory)).check(matches(isDisplayed()));
            onView(withId(R.id.cardEarningsHero)).check(matches(isDisplayed()));
            onView(withId(R.id.tvRevenueLabel)).check(matches(withText(R.string.tech_history_total_revenue)));

            onView(withId(R.id.chipFilterThisMonth)).perform(click());
            onView(withId(R.id.tvRevenueLabel)).check(matches(withText(R.string.tech_history_monthly_revenue)));

            onView(withId(R.id.chipFilterAll)).perform(click());
            onView(withId(R.id.tvRevenueLabel)).check(matches(withText(R.string.tech_history_total_revenue)));
        }
    }
}
