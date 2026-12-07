package com.dannicholson.climbingfitnessapp;

import android.os.Bundle;
import android.content.Intent;
import android.util.Log;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.espresso.idling.CountingIdlingResource;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.view.View;
import android.widget.LinearLayout;

import androidx.appcompat.app.AlertDialog;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;

public class MainActivity extends AppCompatActivity {

    // Keep complete histories so switching filters needs no database work.
    private List<ClimbEntity> allClimbs;
    private List<WorkoutEntity> allWorkouts;
    private List<WorkoutSessionWithExercises> allSessions;
    private Button logSessionButton;
    private LinearLayout sessionRows;
    private TextView sessionHistoryText;
    private HistoryPeriod historyPeriod = HistoryPeriod.ALL;
    private TextView saveStatus;
    private TextView historyText;
    private LinearLayout historyRows;
    private Button logClimbButton;
    private Button logWorkoutButton;
    private TextView workoutHistoryText;
    // The database stores records; the repository handles climb operations.
    private ClimbDatabase database;
    private ClimbRepository repository;
    // Run database jobs one at a time, away from the screen thread.
    private final ExecutorService databaseExecutor =
            Executors.newSingleThreadExecutor();
    // Lets Espresso know when database work and its screen update are done.
    private final CountingIdlingResource databaseWork =
            SaveEntryViewModel.DATABASE_WORK;
    private LinearLayout workoutRows;

    // Set up the screen and load the saved records when it opens.
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Load the layout and allow it to extend behind the system bars.
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Keep the content clear of the status and navigation bars.
        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (view, windowInsets) -> {
                    Insets bars = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            bars.left, bars.top, bars.right, bars.bottom
                    );

                    return windowInsets;
                }
        );

        saveStatus = findViewById(R.id.saveStatus);
        historyText = findViewById(R.id.historyText);
        historyRows = findViewById(R.id.historyRows);
        logClimbButton = findViewById(R.id.logClimbButton);


        database = ClimbDatabaseProvider.getDatabase(this);
        repository = new ClimbRepository(database.climbDao());
        findViewById(R.id.weeklySummaryButton)
                .setOnClickListener(this::showWeeklySummary);

        // Open a blank climb form when logging a new entry.
        logClimbButton.setOnClickListener(view ->
                startActivity(new Intent(this, LogClimbActivity.class)));

        logSessionButton = findViewById(R.id.logSessionButton);
        sessionRows = findViewById(R.id.sessionRows);
        sessionHistoryText = findViewById(R.id.sessionHistoryText);
        logSessionButton.setOnClickListener(view ->
                startActivity(new Intent(this, LogSessionActivity.class)));

        logWorkoutButton = findViewById(R.id.logWorkoutButton);
        workoutHistoryText = findViewById(R.id.workoutHistoryText);
        workoutRows = findViewById(R.id.workoutRows);

        logWorkoutButton.setOnClickListener(view ->
                startActivity(new Intent(this, LogWorkoutActivity.class)));

        // Restore the chosen filter and apply it to both lists.
        RadioGroup filters = findViewById(R.id.historyFilters);
        int selected = savedInstanceState == null ? R.id.filterAll
                : savedInstanceState.getInt("historyFilter", R.id.filterAll);
        filters.check(selected);
        setHistoryPeriod(selected);
        filters.setOnCheckedChangeListener((group, checkedId) -> {
            setHistoryPeriod(checkedId);
            refreshFilteredHistory();
        });


    }

    // Preserve the filter when the phone rotates.
    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt("historyFilter",
                ((RadioGroup) findViewById(R.id.historyFilters)).getCheckedRadioButtonId());
        super.onSaveInstanceState(state);
    }

    private void setHistoryPeriod(int checkedId) {
        historyPeriod = checkedId == R.id.filterThisWeek ? HistoryPeriod.THIS_WEEK
                : checkedId == R.id.filterLastWeek ? HistoryPeriod.LAST_WEEK : HistoryPeriod.ALL;
    }

    // Reuse loaded rows without changing the current filter after a save or edit.
    private void refreshFilteredHistory() {
        if (allClimbs != null) renderHistory(allClimbs);
        if (allWorkouts != null) renderWorkoutHistory(allWorkouts);
        if (allSessions != null) renderSessionHistory(allSessions);
    }

    // Refresh both histories when returning from a logging screen.
    @Override
    protected void onResume() {
        super.onResume();
        runDatabaseTask(repository::getAll, "", "Could not load climbs.");
        runWorkoutTask(() -> {}, "Could not load saved exercises.");
        runSessionTask(() -> {});
    }

    // Rebuild the saved-climb list after a database change.
    private void renderHistory(List<ClimbEntity> climbs) {
        allClimbs = climbs;
        // We're rebuilding the list after a load or save.
        // Clear the old buttons so entries don't appear twice.
        historyRows.removeAllViews();

        LocalDate today = LocalDate.now();
        for (ClimbEntity climb : climbs) {
            if (!historyPeriod.includes(climb.loggedDate, today)) continue;
            Button row = new Button(this);
            String attemptLabel = climb.attempts == 1 ? " attempt" : " attempts";

            row.setAllCaps(false);
            row.setText(climb.grade + " · " + climb.attempts + attemptLabel
                    + "\n" + formatLoggedDate(climb.loggedDate));

            // This button opens the row it was created for, even if
            // another climb has the same grade and number of attempts.
            row.setOnClickListener(view -> showClimbDetails(climb));
            historyRows.addView(row);
        }
        historyText.setText(historyPeriod == HistoryPeriod.ALL ? "No climbs saved yet."
                : historyPeriod == HistoryPeriod.THIS_WEEK ? "No climbs this week." : "No climbs last week.");
        historyText.setVisibility(historyRows.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    // Show the selected climb with edit and delete options.
    private void showClimbDetails(ClimbEntity climb) {
        new AlertDialog.Builder(this)
                .setTitle("Climb details")
                .setMessage(formatClimb(climb.grade, climb.attempts, climb.notes)
                        + "\nLogged: " + formatLoggedDate(climb.loggedDate))
                .setPositiveButton("Close", null)
                .setNeutralButton("Edit", (dialog, which) -> editClimb(climb))
                .setNegativeButton("Delete", (dialog, which) -> confirmDeleteClimb(climb))
                .show();
    }

    // Turn climb values into text for the screen.
    private String formatClimb(String grade, int attempts, String notes) {
        // Use the same wording for previews and saved history.
        String displayedNotes =
                notes == null || notes.isEmpty() ? "None" : notes;

        return "Grade: " + grade
                + "\nAttempts: " + attempts
                + "\nNotes: " + displayedNotes;
    }

    // Run a climb database job without freezing the screen.
    private void runDatabaseTask(
            Callable<List<ClimbEntity>> task,
            String successMessage,
            String failureMessage
    ) {
        // Pause climb actions until the history update finishes.
        logClimbButton.setEnabled(false);
        databaseWork.increment();

        databaseExecutor.execute(() -> {
            try {
                // The supplied job may load, save, edit or delete a climb.
                List<ClimbEntity> climbs = task.call();
                finishDatabaseTask(climbs, successMessage);
            } catch (Exception exception) {
                Log.e("ClimbDatabase", "Database operation failed", exception);
                finishDatabaseTask(null, failureMessage);
            }
        });
    }

    // Show the result on the screen after the database job finishes.
    private void finishDatabaseTask(List<ClimbEntity> climbs, String message) {
        // Android screen controls must be updated on the UI thread.
        runOnUiThread(() -> {
            try {
                if (!isFinishing() && !isDestroyed()) {
                    // A failed task returns null, so keep the history already shown.
                    if (climbs != null) {
                        renderHistory(climbs);
                    }

                    saveStatus.setText(message);
                    logClimbButton.setEnabled(true);
                }
            } finally {
                // Always balance the counter, even if the screen has closed.
                databaseWork.decrement();
            }
        });
    }

    // Give UI tests access to the database work counter.
    public CountingIdlingResource getDatabaseWork() {
        // UI tests register this so Espresso waits for database jobs.
        return databaseWork;
    }

    // Clean up the worker when Android destroys this screen.
    @Override
    protected void onDestroy() {
        // Finish queued jobs, then stop this screen's worker thread.
        databaseExecutor.shutdown();

        // The shared database belongs to the app, so leave it open.
        super.onDestroy();
    }

    // Send the selected climb's ID and values to the full-screen form.
    private void editClimb(ClimbEntity climb) {
        if (!logClimbButton.isEnabled()) return;
        Intent intent = new Intent(this, LogClimbActivity.class);
        intent.putExtra(LogEntryActivity.EXTRA_ENTRY_ID, climb.id);
        intent.putExtra(LogEntryActivity.EXTRA_DATE, climb.loggedDate);
        intent.putExtra("grade", climb.grade);
        intent.putExtra("attempts", climb.attempts);
        intent.putExtra("notes", climb.notes);
        startActivity(intent);
    }

    // Ask before deleting the selected climb.
    private void confirmDeleteClimb(ClimbEntity climb) {
        new AlertDialog.Builder(this)
                .setTitle("Delete climb?")
                .setMessage(formatClimb(climb.grade, climb.attempts, climb.notes))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> deleteClimb(climb.id))
                .show();
    }

    // Delete the selected climb and reload the remaining entries.
    private void deleteClimb(long id) {
        // Wait for the current climb task to finish.
        if (!logClimbButton.isEnabled()) {
            return;
        }

        runDatabaseTask(
                () -> database.runInTransaction(() -> {
                    repository.delete(id);
                    // Read the remaining rows so the screen can rebuild the list.
                    return repository.getAll();
                }),
                "Climb deleted.",
                "Could not delete the climb. Please try again."
        );
    }

    // Open the exercise form with the selected record ready to edit.
    private void editWorkout(WorkoutEntity entry) {
        if (!logWorkoutButton.isEnabled()) return;
        Intent intent = new Intent(this, LogWorkoutActivity.class);
        intent.putExtra(LogEntryActivity.EXTRA_ENTRY_ID, entry.id);
        intent.putExtra(LogEntryActivity.EXTRA_DATE, entry.loggedDate);
        intent.putExtra("exercise", entry.exercise);
        intent.putExtra("sets", entry.sets);
        intent.putExtra("reps", entry.reps);
        intent.putExtra("weightKg", entry.weightKg);
        startActivity(intent);
    }

    // Apply an exercise change and reload its history in the background.
    private void runWorkoutTask(Runnable change, String failureMessage) {
        // Prevent another Log exercise tap until the history has refreshed.
        logWorkoutButton.setEnabled(false);
        databaseWork.increment();

        databaseExecutor.execute(() -> {
            try {
                List<WorkoutEntity> entries = database.runInTransaction(() -> {
                    // Apply the change, then read the updated history.
                    change.run();
                    return database.workoutDao().getIndividual();
                });

                finishWorkoutTask(entries, null);
            } catch (Exception exception) {
                Log.e("WorkoutDatabase", "Workout operation failed", exception);
                finishWorkoutTask(null, failureMessage);
            }
        });
    }

    // Update the exercise list or show an error on the screen.
    private void finishWorkoutTask(List<WorkoutEntity> entries, String error) {
        // Android screen controls must be updated on the UI thread.
        runOnUiThread(() -> {
            try {
                // Skip screen updates if this activity has already closed.
                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (error == null) {
                    renderWorkoutHistory(entries);
                } else {
                    // Keep any existing history visible if the request fails.
                    if (workoutRows.getChildCount() == 0) {
                        workoutHistoryText.setText(error);
                    }
                    Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
                }

                logWorkoutButton.setEnabled(true);
            } finally {
                // Espresso can continue once the screen has handled the result.
                databaseWork.decrement();
            }
        });
    }

    // Build a clickable button for each saved exercise.
    private void renderWorkoutHistory(List<WorkoutEntity> entries) {
        allWorkouts = entries;
        // Rebuild the buttons from the latest database rows.
        workoutRows.removeAllViews();

        LocalDate today = LocalDate.now();
        for (WorkoutEntity entry : entries) {
            if (!historyPeriod.includes(entry.loggedDate, today)) continue;
            Button row = new Button(this);
            row.setAllCaps(false);
            row.setText(formatWorkout(entry) + "\n" + formatLoggedDate(entry.loggedDate));
            row.setOnClickListener(view -> showWorkoutDetails(entry));
            workoutRows.addView(row);
        }
        workoutHistoryText.setText(historyPeriod == HistoryPeriod.ALL ? "No exercises saved yet."
                : historyPeriod == HistoryPeriod.THIS_WEEK ? "No exercises this week." : "No exercises last week.");
        workoutHistoryText.setVisibility(workoutRows.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    // Show the exercise name, sets, reps and weight on one line.
    private String formatWorkout(WorkoutEntity entry) {
        return entry.exercise + " · " + entry.sets + " × " + entry.reps
                + " · " + entry.weightKg + " kg";
    }

    // Show the selected exercise with edit and delete options.
    private void showWorkoutDetails(WorkoutEntity entry) {
        // Wait for the history refresh before opening an entry.
        if (!logWorkoutButton.isEnabled()) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Exercise details")
                .setMessage(formatWorkout(entry)
                        + "\nLogged: " + formatLoggedDate(entry.loggedDate))
                .setNeutralButton("Edit", (dialog, which) -> editWorkout(entry))
                .setNegativeButton("Delete", (dialog, which) -> confirmDeleteWorkout(entry))
                .setPositiveButton("Close", null)
                .show();
    }

    // Ask before deleting the selected exercise.
    private void confirmDeleteWorkout(WorkoutEntity entry) {
        new AlertDialog.Builder(this)
                .setTitle("Delete exercise?")
                .setMessage(formatWorkout(entry))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        runWorkoutTask(() -> {
                            if (database.workoutDao().delete(entry) != 1) {
                                throw new IllegalStateException("Exercise no longer exists");
                            }
                        }, "Could not delete the exercise. Please try again."))
                .show();
    }

    // Load or delete a workout without blocking the screen.
    private void runSessionTask(Runnable change) {
        logSessionButton.setEnabled(false);
        databaseWork.increment();
        databaseExecutor.execute(() -> {
            List<WorkoutSessionWithExercises> result = null;
            try {
                result = database.runInTransaction(() -> {
                    change.run();
                    return database.workoutSessionDao().getAll();
                });
            } catch (Exception exception) {
                Log.e("WorkoutSessions", "Workout operation failed", exception);
            }
            List<WorkoutSessionWithExercises> loaded = result;
            runOnUiThread(() -> {
                try {
                    if (isFinishing() || isDestroyed()) return;
                    if (loaded != null) renderSessionHistory(loaded);
                    else {
                        if (allSessions == null) sessionHistoryText.setText("Could not load workouts.");
                        Toast.makeText(this, "Could not load or update workouts. Please try again.",
                                Toast.LENGTH_SHORT).show();
                    }
                    logSessionButton.setEnabled(true);
                } finally { databaseWork.decrement(); }
            });
        });
    }

    // The same date filter applies to whole workouts and individual entries.
    private void renderSessionHistory(List<WorkoutSessionWithExercises> sessions) {
        allSessions = sessions;
        sessionRows.removeAllViews();
        LocalDate today = LocalDate.now();
        for (WorkoutSessionWithExercises workout : sessions) {
            if (!historyPeriod.includes(workout.session.loggedDate, today)) continue;
            Button row = new Button(this);
            row.setAllCaps(false);
            int count = workout.exercises.size();
            row.setText(workout.session.name + " · " + count
                    + (count == 1 ? " exercise" : " exercises")
                    + "\n" + formatLoggedDate(workout.session.loggedDate));
            row.setOnClickListener(view -> showSessionDetails(workout));
            sessionRows.addView(row);
        }
        sessionHistoryText.setText(historyPeriod == HistoryPeriod.ALL ? "No workouts saved yet."
                : historyPeriod == HistoryPeriod.THIS_WEEK ? "No workouts this week." : "No workouts last week.");
        sessionHistoryText.setVisibility(sessionRows.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    // Review the exercises before editing or deleting the entire workout.
    private void showSessionDetails(WorkoutSessionWithExercises workout) {
        if (!logSessionButton.isEnabled()) return;
        workout.exercises.sort(java.util.Comparator.comparingLong(entry -> entry.id));
        StringBuilder details = new StringBuilder(formatLoggedDate(workout.session.loggedDate));
        for (WorkoutEntity entry : workout.exercises) details.append("\n\n").append(formatWorkout(entry));
        new AlertDialog.Builder(this)
                .setTitle(workout.session.name)
                .setMessage(details.toString())
                .setPositiveButton("Close", null)
                .setNeutralButton("Edit", (dialog, which) ->
                        startActivity(LogSessionActivity.forEditing(this, workout)))
                .setNegativeButton("Delete", (dialog, which) -> confirmDeleteSession(workout))
                .show();
    }

    // Make it clear that deleting a workout also removes its exercise entries.
    private void confirmDeleteSession(WorkoutSessionWithExercises workout) {
        new AlertDialog.Builder(this)
                .setTitle("Delete workout?")
                .setMessage("Delete " + workout.session.name + " and all "
                        + workout.exercises.size() + " of its exercise entries?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> runSessionTask(() -> {
                    if (database.workoutSessionDao().delete(workout.session.id) != 1) {
                        throw new IllegalStateException("Workout no longer exists");
                    }
                }))
                .show();
    }

    // Turn a stored date into the phone’s local date format.
    private String formatLoggedDate(String loggedDate) {
        // Older records may have been saved before dates were added.
        if (loggedDate == null) {
            return "Date unknown";
        }

        DateTimeFormatter formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
        return LocalDate.parse(loggedDate).format(formatter);
    }

    // Load this week’s totals and show them in a dialog.
    private void showWeeklySummary(View button) {
        // Avoid opening the summary twice while its totals are loading.
        button.setEnabled(false);
        databaseWork.increment();

        databaseExecutor.execute(() -> {
            String message;

            try {
                message = buildWeeklySummary();
            } catch (Exception exception) {
                Log.e("TrainingSummary", "Could not load weekly totals", exception);
                message = "Could not load this week's totals. Please try again.";
            }

            // Keep a fixed copy for the screen-update callback.
            String dialogMessage = message;

            runOnUiThread(() -> {
                try {
                    // Skip screen updates if this activity has already closed.
                if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    button.setEnabled(true);
                    new AlertDialog.Builder(this)
                            .setTitle("This week")
                            .setMessage(dialogMessage)
                            .setPositiveButton("Close", null)
                            .show();
                } finally {
                    // Let Espresso continue after the dialog has opened.
                    databaseWork.decrement();
                }
            });
        });
    }

    // Count climbs and exercises logged during the current week.
    private String buildWeeklySummary() {
        // Sunday still belongs to the week that started the previous Monday.
        LocalDate monday = LocalDate.now().with(
                TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
        );
        LocalDate nextMonday = monday.plusWeeks(1);

        // Include this Monday and exclude next Monday. Undated rows are not counted.
        int climbCount = database.climbDao().countLoggedBetween(
                monday.toString(), nextMonday.toString()
        );
        // Count exercise entries, not the number of sets or reps.
        int exerciseCount = database.workoutDao().countLoggedBetween(
                monday.toString(), nextMonday.toString()
        );

        // Count sessions separately; the exercise total still includes all entries.
        int sessionCount = database.workoutSessionDao().countLoggedBetween(
                monday.toString(), nextMonday.toString());

        String firstDay = formatLoggedDate(monday.toString());
        String lastDay = formatLoggedDate(nextMonday.minusDays(1).toString());

        return firstDay + " to " + lastDay
                + "\n\nClimbs logged: " + climbCount
                + "\nWorkouts logged: " + sessionCount
                + "\nExercises logged: " + exerciseCount;
    }
}
