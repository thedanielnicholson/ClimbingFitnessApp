package com.dannicholson.climbingfitnessapp;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(
        entities = {ClimbEntity.class, WorkoutEntity.class, WorkoutSessionEntity.class, ClimbingSessionEntity.class},
        version = 5,
        exportSchema = false
)
public abstract class ClimbDatabase extends RoomDatabase {

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            // Add the new table alongside the existing climbs.
            database.execSQL(
                    "CREATE TABLE workouts ("
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                            + "exercise TEXT NOT NULL, "
                            + "sets INTEGER NOT NULL, "
                            + "reps INTEGER NOT NULL, "
                            + "weightKg REAL NOT NULL)"
            );
        }
    };

    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            // Existing rows keep all their data and start with an unknown date.
            database.execSQL("ALTER TABLE climbs ADD COLUMN loggedDate TEXT");
            database.execSQL("ALTER TABLE workouts ADD COLUMN loggedDate TEXT");
        }
    };

    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            // Existing exercises stay individual logs; no dates or IDs are changed.
            database.execSQL("CREATE TABLE workout_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, loggedDate TEXT NOT NULL)");
            database.execSQL("CREATE TABLE workouts_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, exercise TEXT NOT NULL, sets INTEGER NOT NULL, reps INTEGER NOT NULL, weightKg REAL NOT NULL, loggedDate TEXT, sessionId INTEGER, FOREIGN KEY(sessionId) REFERENCES workout_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)");
            database.execSQL("INSERT INTO workouts_new (id, exercise, sets, reps, weightKg, loggedDate) SELECT id, exercise, sets, reps, weightKg, loggedDate FROM workouts");
            database.execSQL("DROP TABLE workouts");
            database.execSQL("ALTER TABLE workouts_new RENAME TO workouts");
            database.execSQL("CREATE INDEX index_workouts_sessionId ON workouts(sessionId)");
        }
    };

    public static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            // Preserve every existing climb as an individual entry.
            database.execSQL("CREATE TABLE climbing_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, loggedDate TEXT NOT NULL)");
            database.execSQL("CREATE TABLE climbs_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, grade TEXT, attempts INTEGER NOT NULL, notes TEXT, loggedDate TEXT, sessionId INTEGER, FOREIGN KEY(sessionId) REFERENCES climbing_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)");
            database.execSQL("INSERT INTO climbs_new (id, grade, attempts, notes, loggedDate) SELECT id, grade, attempts, notes, loggedDate FROM climbs");
            database.execSQL("DROP TABLE climbs");
            database.execSQL("ALTER TABLE climbs_new RENAME TO climbs");
            database.execSQL("CREATE INDEX index_climbs_sessionId ON climbs(sessionId)");
        }
    };

    public abstract ClimbingSessionDao climbingSessionDao();

    public abstract WorkoutSessionDao workoutSessionDao();

    public abstract ClimbDao climbDao();
    public abstract WorkoutDao workoutDao();
}