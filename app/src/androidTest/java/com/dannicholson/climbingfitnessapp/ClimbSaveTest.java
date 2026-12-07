package com.dannicholson.climbingfitnessapp;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasErrorText;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertTrue;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static org.hamcrest.Matchers.containsString;

@RunWith(AndroidJUnit4.class)
public class ClimbSaveTest {

    private static final String TEST_DATABASE = "climb-save-ui-test";

    private Context context;
    private ClimbDatabase database;
    private ActivityScenario<MainActivity> scenario;
    private IdlingResource databaseWork;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();

        // Each test starts with an empty, separate database.
        context.deleteDatabase(TEST_DATABASE);

        database = Room.databaseBuilder(
                context,
                ClimbDatabase.class,
                TEST_DATABASE
        ).build();

        ClimbDatabaseProvider.setTestDatabase(database);
        openScreen();
    }

    @After
    public void tearDown() {
        try {
            closeScreen();
        } finally {
            // Restore normal database selection and remove test records.
            ClimbDatabaseProvider.setTestDatabase(null);

            if (database != null) {
                database.close();
            }

            if (context != null) {
                context.deleteDatabase(TEST_DATABASE);
            }
        }
    }

    @Test
    public void savedClimb_appearsAfterReopeningScreen() {
        onView(withId(R.id.logClimbButton)).perform(scrollTo(), click());
        onView(withId(R.id.gradeInput))
                .perform(scrollTo(), replaceText("V3"),
                        closeSoftKeyboard());

        onView(withId(R.id.attemptsInput))
                .perform(scrollTo(), replaceText("4"),
                        closeSoftKeyboard());

        onView(withId(R.id.notesInput))
                .perform(scrollTo(), replaceText("Steep overhang"),
                        closeSoftKeyboard());

        onView(withId(R.id.saveButton))
                .perform(scrollTo(), click());

        // Espresso waits for the save and screen update to finish.
        onView(withText(org.hamcrest.Matchers.startsWith("V3 · 4 attempts\n"))).perform(scrollTo()).check(matches(isDisplayed()));

        // Close and open the screen to exercise its history-loading path.
        closeScreen();
        openScreen();

        // After reopening, the saved climb should have a tappable history row.
        onView(withText(org.hamcrest.Matchers.startsWith("V3 · 4 attempts\n")))
                .perform(scrollTo(), click());

        // Check that tapping the row shows the details we saved.
        onView(withText(containsString(
                "Grade: V3\nAttempts: 4\nNotes: Steep overhang\nLogged: "
        )))
                .inRoot(isDialog())
                .check(matches(isDisplayed()));

        onView(withText(containsString("Logged: Date unknown")))
                .inRoot(isDialog())
                .check(doesNotExist());
    }

    @Test
    public void invalidClimb_isNotSaved() {
        onView(withId(R.id.logClimbButton)).perform(scrollTo(), click());
        // Leave the required fields blank and press Save.
        onView(withId(R.id.saveButton))
                .perform(scrollTo(), click());

        onView(withId(R.id.gradeInput))
                .check(matches(hasErrorText("Enter a grade")));

        Espresso.pressBack();
        onView(withId(R.id.historyText))
                .check(matches(withText("No climbs saved yet.")));

        // Check the database too, rather than only trusting the screen.
        assertTrue(database.climbDao().getAll().isEmpty());
    }

    @Test
    public void workoutSave_returnsToHistoryAndPersists() {
        onView(withId(R.id.logWorkoutButton)).perform(scrollTo(), click());
        onView(withId(R.id.exerciseInput)).perform(replaceText("Pull-up"), closeSoftKeyboard());
        onView(withId(R.id.setsInput)).perform(replaceText("3"), closeSoftKeyboard());
        onView(withId(R.id.repsInput)).perform(replaceText("5"), closeSoftKeyboard());
        onView(withId(R.id.weightInput)).perform(replaceText("7,5"), closeSoftKeyboard());
        onView(withId(R.id.saveButton)).perform(scrollTo(), click());
        onView(withText(org.hamcrest.Matchers.startsWith("Pull-up · 3 × 5 · 7.5 kg\n"))).perform(scrollTo())
                .check(matches(isDisplayed()));
        closeScreen();
        openScreen();
        onView(withText(org.hamcrest.Matchers.startsWith("Pull-up · 3 × 5 · 7.5 kg\n"))).perform(scrollTo())
                .check(matches(isDisplayed()));
        org.junit.Assert.assertEquals(1, database.workoutDao().getAll().size());
        org.junit.Assert.assertEquals(java.time.LocalDate.now().toString(),
                database.workoutDao().getAll().get(0).loggedDate);
    }

    @Test
    public void cancelClimb_discardsEntry() {
        onView(withId(R.id.logClimbButton)).perform(scrollTo(), click());
        onView(withId(R.id.gradeInput)).perform(replaceText("V4"), closeSoftKeyboard());
        onView(withId(R.id.cancelButton)).perform(scrollTo(), click());
        onView(withId(R.id.logClimbButton)).check(matches(isDisplayed()));
        assertTrue(database.climbDao().getAll().isEmpty());
    }

    @Test
    public void invalidWorkout_staysOpenAndBackDiscardsIt() {
        onView(withId(R.id.logWorkoutButton)).perform(scrollTo(), click());
        onView(withId(R.id.exerciseInput)).perform(replaceText("Pull-up"), closeSoftKeyboard());
        onView(withId(R.id.setsInput)).perform(replaceText("0"), closeSoftKeyboard());
        onView(withId(R.id.saveButton)).perform(scrollTo(), click());
        onView(withId(R.id.setsInput)).check(matches(
                hasErrorText("Enter a whole number greater than 0")));
        onView(withId(R.id.setsInput)).perform(closeSoftKeyboard());
        Espresso.pressBack();
        onView(withId(R.id.logWorkoutButton)).check(matches(isDisplayed()));
        assertTrue(database.workoutDao().getAll().isEmpty());
    }

    @Test
    public void selectedClimbDate_isSaved() {
        java.time.LocalDate yesterday = java.time.LocalDate.now().minusDays(1);
        onView(withId(R.id.logClimbButton)).perform(scrollTo(), click());
        onView(withId(R.id.gradeInput)).perform(replaceText("V2"), closeSoftKeyboard());
        onView(withId(R.id.attemptsInput)).perform(replaceText("2"), closeSoftKeyboard());
        onView(withId(R.id.loggedDateButton)).perform(scrollTo(), click());
        onView(androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(
                android.widget.DatePicker.class)).perform(new androidx.test.espresso.ViewAction() {
            @Override public org.hamcrest.Matcher<android.view.View> getConstraints() {
                return androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(
                        android.widget.DatePicker.class);
            }
            @Override public String getDescription() { return "Choose yesterday"; }
            @Override public void perform(androidx.test.espresso.UiController controller,
                    android.view.View view) {
                ((android.widget.DatePicker) view).updateDate(yesterday.getYear(),
                        yesterday.getMonthValue() - 1, yesterday.getDayOfMonth());
                controller.loopMainThreadUntilIdle();
            }
        });
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
        onView(withId(R.id.saveButton)).perform(scrollTo(), click());
        onView(withText(org.hamcrest.Matchers.startsWith("V2 · 2 attempts\n"))).perform(scrollTo()).check(matches(isDisplayed()));
        org.junit.Assert.assertEquals(yesterday.toString(),
                database.climbDao().getAll().get(0).loggedDate);
    }

    // Editing must update the selected row and retain its original date.
    @Test
    public void editClimb_updatesExistingRowAndKeepsDate() {
        ClimbEntity entry = new ClimbEntity("V3", 4, "Original notes");
        entry.loggedDate = "2026-10-01";
        long id = database.climbDao().insert(entry);
        closeScreen();
        openScreen();
        onView(withText(org.hamcrest.Matchers.startsWith("V3 · 4 attempts\n"))).perform(scrollTo(), click());
        onView(withText("Edit")).inRoot(isDialog()).perform(click());
        onView(withId(R.id.formTitle)).check(matches(withText("Edit climb")));
        onView(withId(R.id.gradeInput)).check(matches(withText("V3")));
        onView(withId(R.id.gradeInput)).perform(replaceText("V5"), closeSoftKeyboard());
        onView(withId(R.id.saveButton)).check(matches(withText("Save changes")))
                .perform(scrollTo(), click());
        onView(withText(org.hamcrest.Matchers.startsWith("V5 · 4 attempts\n"))).perform(scrollTo()).check(matches(isDisplayed()));
        java.util.List<ClimbEntity> rows = database.climbDao().getAll();
        org.junit.Assert.assertEquals(1, rows.size());
        org.junit.Assert.assertEquals(id, rows.get(0).id);
        org.junit.Assert.assertEquals("2026-10-01", rows.get(0).loggedDate);
    }

    // Cancelling an edit must not write any of the changed fields.
    @Test
    public void cancelWorkoutEdit_keepsOriginalValues() {
        database.workoutDao().insert(new WorkoutEntity("Pull-up", 3, 5, 7.5));
        closeScreen();
        openScreen();
        onView(withText(org.hamcrest.Matchers.startsWith("Pull-up · 3 × 5 · 7.5 kg\n"))).perform(scrollTo(), click());
        onView(withText("Edit")).inRoot(isDialog()).perform(click());
        onView(withId(R.id.formTitle)).check(matches(withText("Edit exercise")));
        onView(withId(R.id.setsInput)).check(matches(withText("3")))
                .perform(replaceText("9"), closeSoftKeyboard());
        onView(withId(R.id.cancelButton)).perform(scrollTo(), click());
        onView(withText(org.hamcrest.Matchers.startsWith("Pull-up · 3 × 5 · 7.5 kg\n"))).perform(scrollTo())
                .check(matches(isDisplayed()));
        org.junit.Assert.assertEquals(3, database.workoutDao().getAll().get(0).sets);
    }

    // Updating an older exercise must not silently assign today's date.
    @Test
    public void editWorkout_keepsIdAndUnknownDate() {
        long id = database.workoutDao().insert(new WorkoutEntity("Pull-up", 3, 5, 7.5));
        closeScreen();
        openScreen();
        onView(withText(org.hamcrest.Matchers.startsWith("Pull-up · 3 × 5 · 7.5 kg\n"))).perform(scrollTo(), click());
        onView(withText("Edit")).inRoot(isDialog()).perform(click());
        onView(withId(R.id.loggedDateButton)).check(matches(withText("Date unknown — choose date")));
        onView(withId(R.id.setsInput)).perform(scrollTo(), replaceText("4"), closeSoftKeyboard());
        onView(withId(R.id.saveButton)).perform(scrollTo(), click());
        onView(withText(org.hamcrest.Matchers.startsWith("Pull-up · 4 × 5 · 7.5 kg\n"))).perform(scrollTo())
                .check(matches(isDisplayed()));
        java.util.List<WorkoutEntity> rows = database.workoutDao().getAll();
        org.junit.Assert.assertEquals(1, rows.size());
        org.junit.Assert.assertEquals(id, rows.get(0).id);
        org.junit.Assert.assertNull(rows.get(0).loggedDate);
    }

    // Both histories share the filter; editing a date refreshes the selected view.
    @Test
    public void weekFilter_appliesToBothListsAndSurvivesEditing() {
        java.time.LocalDate today = java.time.LocalDate.now();
        ClimbEntity climb = new ClimbEntity("V8", 1, "");
        climb.loggedDate = today.toString();
        database.climbDao().insert(climb);
        WorkoutEntity workout = new WorkoutEntity("Row", 3, 5, 0);
        workout.loggedDate = today.minusWeeks(1).toString();
        database.workoutDao().insert(workout);
        closeScreen();
        openScreen();
        onView(withId(R.id.filterThisWeek)).perform(scrollTo(), click());
        onView(withId(R.id.workoutHistoryText)).check(matches(withText("No exercises this week.")));
        onView(withText(org.hamcrest.Matchers.startsWith("V8 · 1 attempt\n")))
                .perform(scrollTo(), click());
        onView(withText("Edit")).inRoot(isDialog()).perform(click());
        onView(withId(R.id.loggedDateButton)).perform(scrollTo(), click());
        java.time.LocalDate previousWeek = today.minusWeeks(1);
        onView(androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(
                android.widget.DatePicker.class)).perform(new androidx.test.espresso.ViewAction() {
            @Override public org.hamcrest.Matcher<android.view.View> getConstraints() {
                return androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(android.widget.DatePicker.class);
            }
            @Override public String getDescription() { return "Move entry to last week"; }
            @Override public void perform(androidx.test.espresso.UiController controller, android.view.View view) {
                ((android.widget.DatePicker) view).updateDate(previousWeek.getYear(),
                        previousWeek.getMonthValue() - 1, previousWeek.getDayOfMonth());
                controller.loopMainThreadUntilIdle();
            }
        });
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
        onView(withId(R.id.saveButton)).perform(scrollTo(), click());
        onView(withId(R.id.filterThisWeek)).check(matches(
                androidx.test.espresso.matcher.ViewMatchers.isChecked()));
        onView(withId(R.id.historyText)).check(matches(withText("No climbs this week.")));
        onView(withId(R.id.filterLastWeek)).perform(scrollTo(), click());
        onView(withText(org.hamcrest.Matchers.startsWith("V8 · 1 attempt\n")))
                .perform(scrollTo()).check(matches(isDisplayed()));
        onView(withText(org.hamcrest.Matchers.startsWith("Row · 3 × 5 · 0.0 kg\n")))
                .perform(scrollTo()).check(matches(isDisplayed()));
        // Recreating the main screen must keep the selected period.
        scenario.recreate();
        onView(withId(R.id.filterLastWeek)).check(matches(
                androidx.test.espresso.matcher.ViewMatchers.isChecked()));
    }

    // Save a two-exercise workout, reopen it, then check its summary totals.
    @Test public void sessionForm_savesAndReopensMultipleExercises() {
        onView(withId(R.id.logSessionButton)).perform(scrollTo(), click());
        onView(withId(R.id.sessionNameInput)).perform(replaceText("Pull day"), closeSoftKeyboard());
        fillSessionExercise(0, "Pull-up", "3", "5", "7.5");
        onView(withId(R.id.addSessionExerciseButton)).perform(scrollTo(), click());
        fillSessionExercise(1, "Row", "4", "8", "20");
        // The action button stays visible below the scrolling fields.
        onView(withId(R.id.saveButton)).check(matches(isDisplayed())).perform(click());
        onView(withText(org.hamcrest.Matchers.startsWith("Pull day · 2 exercises\n")))
                .perform(scrollTo()).check(matches(isDisplayed()));
        closeScreen();
        openScreen();
        onView(withText(org.hamcrest.Matchers.startsWith("Pull day · 2 exercises\n")))
                .perform(scrollTo(), click());
        onView(withText("Edit")).inRoot(isDialog()).perform(click());
        onView(withId(R.id.sessionNameInput)).check(matches(withText("Pull day")));
        onView(androidx.test.espresso.matcher.ViewMatchers.withTagValue(org.hamcrest.Matchers.is((Object) "exercise1")))
                .check(matches(withText("Row")));
        onView(withId(R.id.sessionNameInput)).perform(scrollTo(), replaceText("Discard this"), closeSoftKeyboard());
        // The action button stays visible below the scrolling fields.
        onView(withId(R.id.cancelButton)).check(matches(isDisplayed())).perform(click());
        onView(withId(R.id.weeklySummaryButton)).perform(scrollTo(), click());
        onView(withText(containsString("Workouts logged: 1\nExercises logged: 2")))
                .inRoot(isDialog()).check(matches(isDisplayed()));
    }

    // Tags distinguish the repeated inputs without relying on their screen position.
    private void fillSessionExercise(int row, String name, String sets, String reps, String weight) {
        String[] keys = {"exercise", "sets", "reps", "weight"};
        String[] values = {name, sets, reps, weight};
        for (int i = 0; i < keys.length; i++) {
            onView(androidx.test.espresso.matcher.ViewMatchers.withTagValue(
                    org.hamcrest.Matchers.is((Object) (keys[i] + row))))
                    .perform(scrollTo(), replaceText(values[i]), closeSoftKeyboard());
        }
    }

    private void openScreen() {
        scenario = ActivityScenario.launch(MainActivity.class);

        scenario.onActivity(activity -> {
            databaseWork = activity.getDatabaseWork();
            IdlingRegistry.getInstance().register(databaseWork);
        });
    }

    private void closeScreen() {
        if (scenario != null) {
            // Finish pending work before closing or changing databases.
            Espresso.onIdle();

            IdlingRegistry.getInstance().unregister(databaseWork);
            scenario.close();
            scenario = null;
        }
    }
}