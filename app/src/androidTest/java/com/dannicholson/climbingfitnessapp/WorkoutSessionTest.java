package com.dannicholson.climbingfitnessapp;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class WorkoutSessionTest {
    private ClimbDatabase database;
    private WorkoutSessionRepository repository;

    @Before public void setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),
                ClimbDatabase.class).build();
        repository = new WorkoutSessionRepository(database);
    }
    @After public void tearDown() { database.close(); }

    // Two exercises belong to one workout, with separate summary totals.
    @Test public void savesOneSessionWithTwoExercises() {
        repository.save(0, "Pull day", "2026-11-15", Arrays.asList(
                new WorkoutEntity("Pull-up", 3, 5, 7.5), new WorkoutEntity("Row", 4, 8, 20)));
        List<WorkoutSessionWithExercises> sessions = database.workoutSessionDao().getAll();
        assertEquals(1, sessions.size());
        assertEquals(2, sessions.get(0).exercises.size());
        for (WorkoutEntity entry : sessions.get(0).exercises) {
            assertEquals(Long.valueOf(sessions.get(0).session.id), entry.sessionId);
            assertEquals("2026-11-15", entry.loggedDate);
        }
        assertTrue(database.workoutDao().getIndividual().isEmpty());
        assertEquals(1, database.workoutSessionDao().countLoggedBetween("2026-11-09", "2026-11-16"));
        assertEquals(2, database.workoutDao().countLoggedBetween("2026-11-09", "2026-11-16"));
    }

    // Editing retains existing IDs and moves all exercises to the new date.
    @Test public void editKeepsIdsAndRemovesOnlyOmittedExercises() {
        repository.save(0, "Pull day", "2026-11-15", Arrays.asList(
                new WorkoutEntity("Pull-up", 3, 5, 0), new WorkoutEntity("Row", 3, 8, 20)));
        WorkoutSessionWithExercises original = database.workoutSessionDao().getAll().get(0);
        WorkoutEntity kept = original.exercises.get(0);
        long originalId = kept.id;
        kept.sets = 4;
        repository.save(original.session.id, "Updated workout", "2026-11-08",
                Arrays.asList(kept, new WorkoutEntity("Squat", 3, 5, 40)));
        WorkoutSessionWithExercises edited = database.workoutSessionDao().getAll().get(0);
        assertEquals(original.session.id, edited.session.id);
        assertEquals("Updated workout", edited.session.name);
        assertEquals(2, edited.exercises.size());
        assertTrue(edited.exercises.stream().anyMatch(entry -> entry.id == originalId && entry.sets == 4));
        assertFalse(edited.exercises.stream().anyMatch(entry -> entry.id == original.exercises.get(1).id));
        for (WorkoutEntity entry : edited.exercises) assertEquals("2026-11-08", entry.loggedDate);
        assertEquals(0, database.workoutDao().countLoggedBetween("2026-11-09", "2026-11-16"));
    }

    // A bad child ID must roll back both the workout and its exercises.
    @Test public void failedEditRollsBackEveryChange() {
        repository.save(0, "Original", "2026-11-15",
                Collections.singletonList(new WorkoutEntity("Pull-up", 3, 5, 0)));
        long sessionId = database.workoutSessionDao().getAll().get(0).session.id;
        WorkoutEntity invalid = new WorkoutEntity("Row", 3, 8, 20);
        invalid.id = 99999;
        try {
            repository.save(sessionId, "Wrong name", "2026-11-08", Collections.singletonList(invalid));
            fail("Expected a rejected edit");
        } catch (IllegalStateException expected) { }
        WorkoutSessionWithExercises saved = database.workoutSessionDao().getAll().get(0);
        assertEquals("Original", saved.session.name);
        assertEquals("2026-11-15", saved.session.loggedDate);
        assertEquals("Pull-up", saved.exercises.get(0).exercise);
    }

    // An empty draft must not create an empty workout.
    @Test public void emptyWorkoutIsRejected() {
        try {
            repository.save(0, "Empty", "2026-11-15", Collections.emptyList());
            fail("Expected an empty workout to be rejected");
        } catch (IllegalArgumentException expected) { }
        assertTrue(database.workoutSessionDao().getAll().isEmpty());
    }

    // Cascading deletion must leave individual logs and other workouts untouched.
    @Test public void deleteRemovesOnlyTheSelectedWorkout() {
        long individual = database.workoutDao().insert(new WorkoutEntity("Individual", 1, 1, 0));
        repository.save(0, "First", "2026-11-15",
                Collections.singletonList(new WorkoutEntity("Pull-up", 3, 5, 0)));
        long first = database.workoutSessionDao().getAll().get(0).session.id;
        repository.save(0, "Second", "2026-11-15",
                Collections.singletonList(new WorkoutEntity("Row", 3, 8, 20)));
        database.workoutSessionDao().delete(first);
        assertEquals(1, database.workoutSessionDao().getAll().size());
        assertEquals("Second", database.workoutSessionDao().getAll().get(0).session.name);
        assertEquals(2, database.workoutDao().getAll().size());
        assertEquals(individual, database.workoutDao().getIndividual().get(0).id);
        assertTrue(database.workoutDao().getForSession(first).isEmpty());
    }
}
