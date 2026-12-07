package com.dannicholson.climbingfitnessapp;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.is;

@RunWith(AndroidJUnit4.class)
public class SessionFormTest {
    // A draft must retain all rows, even incomplete numeric text, after rotation.
    @Test public void recreationKeepsMultipleDraftExercises() {
        try (ActivityScenario<LogSessionActivity> scenario = ActivityScenario.launch(LogSessionActivity.class)) {
            onView(withId(R.id.sessionNameInput)).perform(replaceText("Pull day"), closeSoftKeyboard());
            onView(withTagValue(is((Object) "exercise0"))).perform(scrollTo(), replaceText("Pull-up"), closeSoftKeyboard());
            onView(withTagValue(is((Object) "sets0"))).perform(scrollTo(), replaceText("3"), closeSoftKeyboard());
            onView(withId(R.id.addSessionExerciseButton)).perform(scrollTo(), click());
            onView(withTagValue(is((Object) "exercise1"))).perform(scrollTo(), replaceText("Row"), closeSoftKeyboard());
            onView(withTagValue(is((Object) "weight1"))).perform(scrollTo(), replaceText("7."), closeSoftKeyboard());
            scenario.recreate();
            onView(withId(R.id.sessionNameInput)).check(matches(withText("Pull day")));
            onView(withTagValue(is((Object) "exercise0"))).check(matches(withText("Pull-up")));
            onView(withTagValue(is((Object) "sets0"))).check(matches(withText("3")));
            onView(withTagValue(is((Object) "exercise1"))).check(matches(withText("Row")));
            onView(withTagValue(is((Object) "weight1"))).check(matches(withText("7.")));
        }
    }
}
