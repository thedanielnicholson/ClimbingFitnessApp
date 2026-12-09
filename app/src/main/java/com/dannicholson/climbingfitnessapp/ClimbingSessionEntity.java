package com.dannicholson.climbingfitnessapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

// One named climbing session groups several climbs under one date.
@Entity(tableName = "climbing_sessions")
public class ClimbingSessionEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull public String name;
    @NonNull public String loggedDate;

    public ClimbingSessionEntity(@NonNull String name, @NonNull String loggedDate) {
        this.name = name;
        this.loggedDate = loggedDate;
    }
}
