package com.dannicholson.climbingfitnessapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "workouts",
        foreignKeys = @ForeignKey(entity = WorkoutSessionEntity.class,
                parentColumns = "id", childColumns = "sessionId", onDelete = ForeignKey.CASCADE),
        indices = @Index("sessionId"))
public class WorkoutEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String exercise;
    public int sets;
    public int reps;
    public double weightKg;
    // ISO date, such as 2026-11-07. Older entries have no recorded date.
    public String loggedDate;
    // Null means an individual exercise rather than part of a workout.
    public Long sessionId;

    public WorkoutEntity(@NonNull String exercise, int sets, int reps,
                         double weightKg) {
        this.exercise = exercise;
        this.sets = sets;
        this.reps = reps;
        this.weightKg = weightKg;
    }
}