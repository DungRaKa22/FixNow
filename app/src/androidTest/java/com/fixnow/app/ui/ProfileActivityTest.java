package com.fixnow.app.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.ui.profile.ProfileActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ProfileActivityTest {

    @Before
    public void ensureLoggedOut() {
        AuthRepository.getInstance().signOut();
    }

    @Test
    public void profileFormFieldsAndSaveButton_areDisplayedOffline() {
        try (ActivityScenario<ProfileActivity> scenario = ActivityScenario.launch(ProfileActivity.class)) {
            onView(withId(R.id.toolbarProfile)).check(matches(isDisplayed()));
            onView(withId(R.id.btnChangeAvatar)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.etProfileName)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.etProfilePhone)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.etProfileBio)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.btnSaveProfile)).perform(scrollTo())
                    .check(matches(withText(R.string.profile_save_btn)));
        }
    }
}
