package com.dannicholson.climbingfitnessapp;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Build a complete workout draft before saving it to the database.
public class LogSessionActivity extends LogEntryActivity {
    private EditText name;
    private LinearLayout rows;
    private final List<ExerciseRow> drafts = new ArrayList<>();
    private int nextRowNumber;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setUpForm(R.layout.activity_log_session);
        ((TextView) findViewById(R.id.formTitle)).setText(isEditing() ? "Edit workout" : "Log workout");
        ((Button) findViewById(R.id.saveButton)).setText(isEditing() ? "Save changes" : "Save workout");
        name = findViewById(R.id.sessionNameInput);
        rows = findViewById(R.id.sessionExerciseRows);
        if (state == null) name.setText(getIntent().getStringExtra("sessionName"));

        // Restore unsaved rows after rotation; otherwise load the selected workout.
        ArrayList<Bundle> saved = state == null
                ? getIntent().getParcelableArrayListExtra("exerciseDrafts")
                : state.getParcelableArrayList("exerciseDrafts");
        if (saved == null) addRow(null);
        else for (Bundle row : saved) addRow(row);
        findViewById(R.id.addSessionExerciseButton).setOnClickListener(view -> addRow(null));
        findViewById(R.id.saveButton).setOnClickListener(view -> saveWorkout());
    }

    // Transfer the selected session to the same form used for a new workout.
    public static Intent forEditing(Context context, WorkoutSessionWithExercises workout) {
        Intent intent = new Intent(context, LogSessionActivity.class);
        intent.putExtra(EXTRA_ENTRY_ID, workout.session.id);
        intent.putExtra(EXTRA_DATE, workout.session.loggedDate);
        intent.putExtra("sessionName", workout.session.name);
        ArrayList<Bundle> values = new ArrayList<>();
        workout.exercises.sort(Comparator.comparingLong(entry -> entry.id));
        for (WorkoutEntity entry : workout.exercises) {
            Bundle row = new Bundle();
            row.putLong("id", entry.id);
            row.putString("exercise", entry.exercise);
            row.putString("sets", String.valueOf(entry.sets));
            row.putString("reps", String.valueOf(entry.reps));
            row.putString("weight", String.valueOf(entry.weightKg));
            values.add(row);
        }
        intent.putParcelableArrayListExtra("exerciseDrafts", values);
        return intent;
    }

    // Keep raw text, including incomplete numbers, when Android recreates the form.
    @Override protected void onSaveInstanceState(Bundle state) {
        ArrayList<Bundle> values = new ArrayList<>();
        for (ExerciseRow row : drafts) values.add(row.toBundle());
        state.putParcelableArrayList("exerciseDrafts", values);
        super.onSaveInstanceState(state);
    }

    private void addRow(Bundle saved) {
        ExerciseRow row = new ExerciseRow(saved, nextRowNumber++);
        drafts.add(row);
        rows.addView(row.container);
    }

    // Validate every exercise before performing a single database transaction.
    private void saveWorkout() {
        name.setError(null);
        String title = name.getText().toString().trim();
        if (title.isEmpty()) {
            name.setError("Enter a workout name");
            name.requestFocus();
            return;
        }
        if (drafts.isEmpty()) {
            ((TextView) findViewById(R.id.saveStatus)).setText("Add at least one exercise.");
            return;
        }
        List<WorkoutEntity> entries = new ArrayList<>();
        for (ExerciseRow row : drafts) {
            WorkoutEntity entry = row.read();
            if (entry == null) return;
            entries.add(entry);
        }
        WorkoutSessionRepository repository = new WorkoutSessionRepository(
                ClimbDatabaseProvider.getDatabase(this));
        long id = entryId();
        String date = selectedDate();
        saveEntry(() -> repository.save(id, title, date, entries));
    }

    // Each draft row owns its fields and original database ID.
    private class ExerciseRow {
        final LinearLayout container = new LinearLayout(LogSessionActivity.this);
        final EditText exercise, sets, reps, weight;
        final long id;

        ExerciseRow(Bundle saved, int number) {
            id = saved == null ? 0 : saved.getLong("id");
            container.setOrientation(LinearLayout.VERTICAL);
            int gap = Math.round(16 * getResources().getDisplayMetrics().density);
            container.setPadding(0, gap, 0, gap);
            exercise = field("Exercise", "exercise", InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, saved, number);
            sets = field("Sets", "sets", InputType.TYPE_CLASS_NUMBER, saved, number);
            reps = field("Reps per set", "reps", InputType.TYPE_CLASS_NUMBER, saved, number);
            weight = field("Weight (kg; 0 for bodyweight)", "weight", InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL, saved, number);
            Button remove = new Button(LogSessionActivity.this);
            remove.setText("Remove exercise");
            remove.setOnClickListener(view -> {
                drafts.remove(this);
                rows.removeView(container);
            });
            container.addView(remove);
        }

        // Persistent labels explain pre-filled values when editing.
        private EditText field(String labelText, String key, int inputType, Bundle saved, int number) {
            TextView label = new TextView(LogSessionActivity.this);
            label.setText(labelText);
            label.setTextSize(14);
            android.content.res.TypedArray colours = obtainStyledAttributes(
                    new int[] {android.R.attr.textColorSecondary});
            try { label.setTextColor(colours.getColorStateList(0)); }
            finally { colours.recycle(); }
            container.addView(label);
            EditText input = new EditText(LogSessionActivity.this);
            input.setId(View.generateViewId());
            label.setLabelFor(input.getId());
            input.setTag(key + number);
            input.setInputType(inputType);
            input.setSingleLine(true);
            // These dynamic fields are restored from our saved bundles instead.
            input.setSaveEnabled(false);
            if (saved != null) input.setText(saved.getString(key));
            container.addView(input);
            return input;
        }

        Bundle toBundle() {
            Bundle values = new Bundle();
            values.putLong("id", id);
            values.putString("exercise", exercise.getText().toString());
            values.putString("sets", sets.getText().toString());
            values.putString("reps", reps.getText().toString());
            values.putString("weight", weight.getText().toString());
            return values;
        }

        // Keep the form open and highlight the first invalid value.
        WorkoutEntity read() {
            exercise.setError(null); sets.setError(null); reps.setError(null); weight.setError(null);
            String title = exercise.getText().toString().trim();
            if (title.isEmpty()) { error(exercise, "Enter an exercise name"); return null; }
            Integer setCount = positiveCount(sets);
            if (setCount == null) return null;
            Integer repCount = positiveCount(reps);
            if (repCount == null) return null;
            double kg;
            try { kg = Double.parseDouble(weight.getText().toString().trim().replace(',', '.')); }
            catch (NumberFormatException exception) { kg = Double.NaN; }
            if (!Double.isFinite(kg) || kg < 0) {
                error(weight, "Enter a weight of 0 kg or more");
                return null;
            }
            WorkoutEntity entry = new WorkoutEntity(title, setCount, repCount, kg);
            entry.id = id;
            return entry;
        }
    }

    // Sets and reps must be positive whole numbers.
    private Integer positiveCount(EditText field) {
        try {
            int value = Integer.parseInt(field.getText().toString().trim());
            if (value > 0) return value;
        } catch (NumberFormatException ignored) { }
        error(field, "Enter a whole number greater than 0");
        return null;
    }

    private void error(EditText field, String message) {
        field.setError(message);
        field.requestFocus();
    }
}
