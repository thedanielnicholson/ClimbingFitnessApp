package com.dannicholson.climbingfitnessapp;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ClimbingSessionMigrationTest {
    // Upgrade an installation that already has workout sessions and old climbs.
    @Test public void upgradeFromVersion4PreservesBothKindsOfTraining() {
        Context context = ApplicationProvider.getApplicationContext();
        String file = "climbing-session-migration.db";
        context.deleteDatabase(file);
        try {
            try (SQLiteDatabase old = context.openOrCreateDatabase(file, Context.MODE_PRIVATE, null)) {
                old.execSQL("CREATE TABLE climbs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, grade TEXT, attempts INTEGER NOT NULL, notes TEXT, loggedDate TEXT)");
                old.execSQL("CREATE TABLE workout_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, loggedDate TEXT NOT NULL)");
                old.execSQL("CREATE TABLE workouts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, exercise TEXT NOT NULL, sets INTEGER NOT NULL, reps INTEGER NOT NULL, weightKg REAL NOT NULL, loggedDate TEXT, sessionId INTEGER, FOREIGN KEY(sessionId) REFERENCES workout_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)");
                old.execSQL("CREATE INDEX index_workouts_sessionId ON workouts(sessionId)");
                old.execSQL("INSERT INTO climbs VALUES (7, 'V3', 4, 'Overhang', '2026-11-10')");
                old.execSQL("INSERT INTO climbs VALUES (8, 'V2', 1, 'Slab', NULL)");
                old.execSQL("INSERT INTO workout_sessions VALUES (3, 'Pull day', '2026-11-10')");
                old.execSQL("INSERT INTO workouts VALUES (11, 'Pull-up', 3, 5, 7.5, '2026-11-10', 3)");
                old.setVersion(4);
            }
            ClimbDatabase upgraded = Room.databaseBuilder(context, ClimbDatabase.class, file)
                    .addMigrations(ClimbDatabase.MIGRATION_4_5).build();
            try {
                assertEquals(2, upgraded.climbDao().getIndividual().size());
                ClimbEntity climb = upgraded.climbDao().getIndividual().get(0);
                assertEquals(7L, climb.id);
                assertEquals("V3", climb.grade);
                assertEquals(4, climb.attempts);
                assertEquals("Overhang", climb.notes);
                assertEquals("2026-11-10", climb.loggedDate);
                assertNull(climb.sessionId);
                assertNull(upgraded.climbDao().getIndividual().get(1).loggedDate);
                assertTrue(upgraded.climbingSessionDao().getAll().isEmpty());
                WorkoutSessionWithExercises workout = upgraded.workoutSessionDao().getAll().get(0);
                assertEquals(3L, workout.session.id);
                assertEquals("Pull day", workout.session.name);
                assertEquals(11L, workout.exercises.get(0).id);
                assertEquals(Long.valueOf(3), workout.exercises.get(0).sessionId);
            } finally { upgraded.close(); }
        } finally { context.deleteDatabase(file); }
    }
}
