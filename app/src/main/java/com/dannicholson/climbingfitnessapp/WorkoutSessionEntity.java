package com.dannicholson.climbingfitnessapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

// One named workout groups several exercise entries under one date.
@Entity(tableName = "workout_sessions")
public class WorkoutSessionEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull public String name;
    @NonNull public String loggedDate;

    public WorkoutSessionEntity(@NonNull String name, @NonNull String loggedDate) {
        this.name = name;
        this.loggedDate = loggedDate;
    }
}
