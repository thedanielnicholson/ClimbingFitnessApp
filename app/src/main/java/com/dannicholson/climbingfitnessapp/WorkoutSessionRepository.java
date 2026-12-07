package com.dannicholson.climbingfitnessapp;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Save the workout and all its exercises together, or change nothing on failure.
public class WorkoutSessionRepository {
    private final ClimbDatabase database;

    public WorkoutSessionRepository(ClimbDatabase database) { this.database = database; }

    public void save(long id, String name, String date, List<WorkoutEntity> exercises) {
        // Check the whole draft before writing any part of it.
        if (name.trim().isEmpty() || exercises.isEmpty()) {
            throw new IllegalArgumentException("Enter a name and at least one exercise");
        }
        LocalDate.parse(date);
        for (WorkoutEntity entry : exercises) {
            if (entry.exercise.trim().isEmpty() || entry.sets < 1 || entry.reps < 1
                    || !Double.isFinite(entry.weightKg) || entry.weightKg < 0) {
                throw new IllegalArgumentException("Invalid exercise");
            }
        }
        database.runInTransaction(() -> {
            WorkoutSessionEntity session = new WorkoutSessionEntity(name.trim(), date);
            session.id = id > 0 ? id : 0;
            if (id > 0) {
                if (database.workoutSessionDao().update(session) != 1) {
                    throw new IllegalStateException("Workout no longer exists");
                }
            } else {
                session.id = database.workoutSessionDao().insert(session);
            }

            // Keep existing exercise IDs; remove only rows deleted from this draft.
            List<WorkoutEntity> previous = database.workoutDao().getForSession(session.id);
            Set<Long> existing = new HashSet<>();
            for (WorkoutEntity entry : previous) existing.add(entry.id);
            Set<Long> kept = new HashSet<>();
            for (WorkoutEntity entry : exercises) {
                entry.sessionId = session.id;
                entry.loggedDate = date;
                if (entry.id > 0) {
                    if (!existing.contains(entry.id) || !kept.add(entry.id)
                            || database.workoutDao().update(entry) != 1) {
                        throw new IllegalStateException("Exercise no longer belongs to this workout");
                    }
                } else {
                    database.workoutDao().insert(entry);
                }
            }
            for (WorkoutEntity entry : previous) {
                if (!kept.contains(entry.id)) database.workoutDao().delete(entry);
            }
        });
    }
}
